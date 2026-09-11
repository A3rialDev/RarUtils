/**
 * RARSMP staff application review bot (goliath-discord-rarsmpv1)
 *
 * - Receives applications from the apply website over HTTP (POST /apply, shared secret)
 * - Posts an embed with ACCEPT / SEND IN TRIAL / DENY buttons to the configured channel
 * - ACCEPT  : gives the Helper role and DMs the applicant an acceptance embed
 * - TRIAL   : gives the Helper role and DMs a 2-week trial notice
 * - DENY    : DMs a denial embed
 * - If the Discord username from the application can't be found in the guild,
 *   reviewers get a "TYPE IN RIGHT USER" button that opens a modal to correct it
 *   and then performs the same action on the corrected user.
 */

const fs = require('fs');
const path = require('path');
const http = require('http');
const {
  Client, GatewayIntentBits, EmbedBuilder, ActionRowBuilder, ButtonBuilder,
  ButtonStyle, ModalBuilder, TextInputBuilder, TextInputStyle,
  PermissionFlagsBits, ChannelType, AttachmentBuilder, Events, MessageFlags
} = require('discord.js');

const CONFIG = JSON.parse(fs.readFileSync(path.join(__dirname, 'config.json'), 'utf8'));
const ORANGE = 0xff8c1a, GREEN = 0x54d941, RED = 0xff5555, BLUE = 0x3d9df2, GRAY = 0x808080;

const DATA_DIR = path.join(__dirname, 'data');
fs.mkdirSync(DATA_DIR, { recursive: true });
function loadJSON(f, d) { try { return JSON.parse(fs.readFileSync(path.join(DATA_DIR, f), 'utf8')); } catch (e) { return d; } }
function saveJSON(f, o) { fs.writeFileSync(path.join(DATA_DIR, f), JSON.stringify(o, null, 2)); }

let settings = loadJSON('settings.json', { appChannelId: null });
let apps = loadJSON('apps.json', {});

const LOGO_PATH = path.join(__dirname, 'logo.png');
const hasLogo = fs.existsSync(LOGO_PATH);
function logoFiles() { return hasLogo ? [new AttachmentBuilder(LOGO_PATH, { name: 'logo.png' })] : []; }
function logoThumb(embed) { if (hasLogo) embed.setThumbnail('attachment://logo.png'); return embed; }

const client = new Client({ intents: [GatewayIntentBits.Guilds] });

function t(v, n = 1024) {
  v = String(v == null || v === '' ? '—' : v);
  return v.length > n ? v.slice(0, n - 3) + '...' : v;
}

/* ---------------- application embed ---------------- */
function buildAppEmbed(data, status) {
  const a = data.answers || {};
  const e = new EmbedBuilder()
    .setColor(status ? status.color : ORANGE)
    .setTitle('RARSMP STAFF APPLICATION — ' + String(data.role || 'HELPER').toUpperCase())
    .setDescription('A new application has been submitted through the apply website.')
    .addFields(
      { name: 'Minecraft Username', value: t(a.ign, 64), inline: true },
      { name: 'Discord Username', value: t(a.discord, 64), inline: true },
      { name: 'Age', value: t(a.age, 16), inline: true },
      { name: 'Timezone', value: t(a.timezone, 64), inline: true },
      { name: 'Weekly Availability', value: t(a.hours, 64), inline: true },
      { name: 'Scenario Score', value: t(data.scenarioScore, 16), inline: true },
      { name: 'Previous Staff Experience', value: t(a.experience) },
      { name: 'Punishment History', value: t(a.punished) },
      { name: 'Why Them', value: t(a.whyyou) },
    )
    .setFooter({ text: 'Application ID: ' + data.id })
    .setTimestamp(new Date(data.submitted || Date.now()));

  (data.scenarios || []).forEach(s => {
    const mark = typeof s.correct === 'boolean' ? (s.correct ? ' [CORRECT]' : ' [WRONG]') : '';
    e.addFields({ name: t('Scenario ' + s.n + ': ' + s.q, 256), value: t((s.a || '—') + mark) });
  });

  if (status) e.addFields({ name: 'STATUS', value: status.text });
  return logoThumb(e);
}

function buildButtons(id, disabled = false) {
  return new ActionRowBuilder().addComponents(
    new ButtonBuilder().setCustomId('app:accept:' + id).setLabel('ACCEPT').setStyle(ButtonStyle.Success).setDisabled(disabled),
    new ButtonBuilder().setCustomId('app:trial:' + id).setLabel('SEND IN TRIAL').setStyle(ButtonStyle.Primary).setDisabled(disabled),
    new ButtonBuilder().setCustomId('app:deny:' + id).setLabel('DENY').setStyle(ButtonStyle.Danger).setDisabled(disabled),
  );
}

/* ---------------- DM embeds ---------------- */
function dmEmbed(action, data) {
  const ign = (data.answers && data.answers.ign) || 'player';
  if (action === 'accept') {
    return logoThumb(new EmbedBuilder()
      .setColor(GREEN)
      .setTitle('APPLICATION ACCEPTED')
      .setDescription(
        'Congratulations, **' + ign + '**!\n\n' +
        'Your Helper application for **RARSMP** has been **ACCEPTED**. ' +
        'You have been given the **' + CONFIG.helperRoleName + '** role on the Discord server.\n\n' +
        'A senior staff member will contact you soon with your onboarding info. Welcome to the team.')
      .setFooter({ text: 'RARSMP Staff Team • Application ' + data.id }));
  }
  if (action === 'trial') {
    return logoThumb(new EmbedBuilder()
      .setColor(BLUE)
      .setTitle('TRIAL ACCEPTANCE')
      .setDescription(
        'Good news, **' + ign + '**!\n\n' +
        'Your Helper application for **RARSMP** has been accepted **on trial**. ' +
        'You have been given the **' + CONFIG.helperRoleName + '** role, but you are on a **' + (CONFIG.trialDurationText || '2 weeks') + ' trial period**.\n\n' +
        'During the trial you have to **prove to us that you are worthy** of keeping the role: ' +
        'be active, help players, and show good judgment. At the end of the trial the staff team will decide whether you stay.\n\n' +
        'Treat every day of the trial like an interview.')
      .setFooter({ text: 'RARSMP Staff Team • Application ' + data.id }));
  }
  return logoThumb(new EmbedBuilder()
    .setColor(RED)
    .setTitle('APPLICATION DENIED')
    .setDescription(
      'Hello **' + ign + '**,\n\n' +
      'Thank you for applying for Helper on **RARSMP**. Unfortunately your application has been **DENIED**.\n\n' +
      'This is not necessarily the end of the road — you can **reapply in 30 days**. ' +
      'Use that time to stay active on the server and improve the weak points of your application.\n\n' +
      'Please do not ask staff members why you were denied.')
    .setFooter({ text: 'RARSMP Staff Team • Application ' + data.id }));
}

/* ---------------- member lookup ---------------- */
async function findMember(guild, username) {
  const q = String(username || '').trim().replace(/^@/, '').toLowerCase();
  if (!q) return null;
  try {
    const results = await guild.members.search({ query: q, limit: 10 });
    let exact = results.find(m => m.user.username.toLowerCase() === q);
    if (!exact) exact = results.find(m => (m.user.globalName || '').toLowerCase() === q);
    if (!exact) exact = results.first() || null;
    // only accept a loose match if the username actually starts with the query
    if (exact && exact.user.username.toLowerCase() !== q &&
        (exact.user.globalName || '').toLowerCase() !== q &&
        !exact.user.username.toLowerCase().startsWith(q)) exact = null;
    return exact || null;
  } catch (e) { return null; }
}

async function findHelperRole(guild) {
  await guild.roles.fetch();
  const name = String(CONFIG.helperRoleName || 'Helper').toLowerCase();
  return guild.roles.cache.find(r => r.name.toLowerCase() === name) ||
         guild.roles.cache.find(r => r.name.toLowerCase().includes(name)) || null;
}

/* ---------------- perform review action ---------------- */
const ACTION_INFO = {
  accept: { verb: 'ACCEPTED', color: GREEN, needsRole: true },
  trial:  { verb: 'SENT IN TRIAL', color: BLUE, needsRole: true },
  deny:   { verb: 'DENIED', color: RED, needsRole: false },
};

async function performAction(interaction, record, action, member) {
  const info = ACTION_INFO[action];
  const guild = interaction.guild;
  const lines = [];

  // role
  if (info.needsRole) {
    const role = await findHelperRole(guild);
    if (!role) {
      lines.push('WARNING: role "' + CONFIG.helperRoleName + '" was not found in this server — create it or fix helperRoleName in config.json.');
    } else if (!role.editable) {
      lines.push('WARNING: I cannot assign the role "' + role.name + '" — move my bot role above it in Server Settings > Roles.');
    } else {
      try { await member.roles.add(role, 'RARSMP application ' + record.data.id + ' ' + info.verb); lines.push('Role "' + role.name + '" given to ' + member.user.username + '.'); }
      catch (e) { lines.push('WARNING: failed to give role: ' + e.message); }
    }
  }

  // DM
  let dmOk = false;
  try {
    await member.send({ embeds: [dmEmbed(action, record.data)], files: logoFiles() });
    dmOk = true;
    lines.push('DM delivered to ' + member.user.username + '.');
  } catch (e) {
    lines.push('WARNING: could not DM ' + member.user.username + ' (their DMs are closed).');
  }

  // update original application message
  record.status = action;
  record.reviewerId = interaction.user.id;
  record.resolvedUserId = member.id;
  record.resolvedUsername = member.user.username;
  apps[record.data.id] = record;
  saveJSON('apps.json', apps);

  try {
    const ch = await client.channels.fetch(record.channelId);
    const msg = await ch.messages.fetch(record.messageId);
    const statusText = info.verb + ' by ' + interaction.user.username +
      ' | applicant: ' + member.user.username + ' (' + member.id + ')' +
      (dmOk ? ' | DM sent' : ' | DM FAILED (closed DMs)');
    await msg.edit({
      embeds: [buildAppEmbed(record.data, { color: info.color, text: statusText })],
      components: [buildButtons(record.data.id, true)],
    });
  } catch (e) { lines.push('WARNING: could not update the application message: ' + e.message); }

  const result = new EmbedBuilder()
    .setColor(info.color)
    .setTitle('APPLICATION ' + info.verb)
    .setDescription(lines.join('\n'))
    .setFooter({ text: 'Application ID: ' + record.data.id });

  const payload = { embeds: [result], flags: MessageFlags.Ephemeral };
  if (interaction.deferred || interaction.replied) await interaction.followUp(payload);
  else await interaction.reply(payload);
}

/* ---------------- unknown user handling ---------------- */
async function replyUnknownUser(interaction, record, action, username) {
  const e = new EmbedBuilder()
    .setColor(GRAY)
    .setTitle('UNKNOWN USER')
    .setDescription(
      'I could not find **' + t(username, 64) + '** in this server.\n\n' +
      'The applicant may have typed their Discord username wrong, or they are not in the server. ' +
      'You can type the correct username below and I will **' + ACTION_INFO[action].verb + '** them instead.')
    .setFooter({ text: 'Application ID: ' + record.data.id });
  const row = new ActionRowBuilder().addComponents(
    new ButtonBuilder().setCustomId('retype:' + action + ':' + record.data.id)
      .setLabel('TYPE IN RIGHT USER').setStyle(ButtonStyle.Secondary));
  const payload = { embeds: [e], components: [row], flags: MessageFlags.Ephemeral };
  if (interaction.deferred || interaction.replied) await interaction.followUp(payload);
  else await interaction.reply(payload);
}

/* ---------------- interactions ---------------- */
client.on(Events.InteractionCreate, async interaction => {
  try {
    /* /setchannel */
    if (interaction.isChatInputCommand() && interaction.commandName === 'setchannel') {
      const ch = interaction.options.getChannel('channel');
      settings.appChannelId = ch.id;
      saveJSON('settings.json', settings);
      return interaction.reply({
        embeds: [new EmbedBuilder().setColor(ORANGE).setTitle('CHANNEL SET')
          .setDescription('New staff applications will now be posted in ' + ch.toString() + '.')],
        flags: MessageFlags.Ephemeral,
      });
    }

    /* review buttons */
    if (interaction.isButton() && interaction.customId.startsWith('app:')) {
      const [, action, id] = interaction.customId.split(':');
      const record = apps[id];
      if (!record) return interaction.reply({ content: 'This application no longer exists in my storage.', flags: MessageFlags.Ephemeral });
      if (!interaction.member.permissions.has(PermissionFlagsBits.ManageRoles))
        return interaction.reply({ content: 'You need the Manage Roles permission to review applications.', flags: MessageFlags.Ephemeral });
      if (record.status && record.status !== 'pending')
        return interaction.reply({ content: 'This application was already resolved (' + record.status + ').', flags: MessageFlags.Ephemeral });

      await interaction.deferReply({ flags: MessageFlags.Ephemeral });
      const username = record.resolvedUsername || (record.data.answers && record.data.answers.discord);
      const member = await findMember(interaction.guild, username);
      if (!member) return replyUnknownUser(interaction, record, action, username);
      return performAction(interaction, record, action, member);
    }

    /* "TYPE IN RIGHT USER" button -> modal */
    if (interaction.isButton() && interaction.customId.startsWith('retype:')) {
      const [, action, id] = interaction.customId.split(':');
      if (!apps[id]) return interaction.reply({ content: 'This application no longer exists in my storage.', flags: MessageFlags.Ephemeral });
      const modal = new ModalBuilder()
        .setCustomId('um:' + action + ':' + id)
        .setTitle('Correct the Discord username')
        .addComponents(new ActionRowBuilder().addComponents(
          new TextInputBuilder().setCustomId('username')
            .setLabel('Correct Discord username (@username)')
            .setStyle(TextInputStyle.Short)
            .setPlaceholder('e.g. steve_123')
            .setRequired(true).setMaxLength(40)));
      return interaction.showModal(modal);
    }

    /* modal submit -> retry action with corrected user */
    if (interaction.isModalSubmit() && interaction.customId.startsWith('um:')) {
      const [, action, id] = interaction.customId.split(':');
      const record = apps[id];
      if (!record) return interaction.reply({ content: 'This application no longer exists in my storage.', flags: MessageFlags.Ephemeral });
      if (record.status && record.status !== 'pending')
        return interaction.reply({ content: 'This application was already resolved (' + record.status + ').', flags: MessageFlags.Ephemeral });

      await interaction.deferReply({ flags: MessageFlags.Ephemeral });
      const username = interaction.fields.getTextInputValue('username');
      const member = await findMember(interaction.guild, username);
      if (!member) return replyUnknownUser(interaction, record, action, username);
      record.resolvedUsername = member.user.username;
      return performAction(interaction, record, action, member);
    }
  } catch (err) {
    console.error('interaction error:', err);
    try {
      const payload = { content: 'Something went wrong: ' + err.message, flags: MessageFlags.Ephemeral };
      if (interaction.deferred || interaction.replied) await interaction.followUp(payload);
      else await interaction.reply(payload);
    } catch (e) {}
  }
});

/* ---------------- incoming applications over HTTP ---------------- */
async function postApplication(data) {
  if (!settings.appChannelId) throw new Error('No application channel configured. Use /setchannel first.');
  const ch = await client.channels.fetch(settings.appChannelId);
  if (!ch || ch.type !== ChannelType.GuildText) throw new Error('Configured channel is missing or not a text channel.');
  const msg = await ch.send({
    embeds: [buildAppEmbed(data, null)],
    components: [buildButtons(data.id)],
    files: logoFiles(),
  });
  apps[data.id] = { data, channelId: ch.id, messageId: msg.id, status: 'pending' };
  saveJSON('apps.json', apps);
}

http.createServer((req, res) => {
  if (req.method !== 'POST' || req.url !== '/apply') { res.writeHead(404); return res.end('not found'); }
  if ((req.headers['x-auth-token'] || '') !== CONFIG.secret) { res.writeHead(401); return res.end('bad token'); }
  let body = '';
  req.on('data', c => { body += c; if (body.length > 200000) req.destroy(); });
  req.on('end', async () => {
    try {
      const data = JSON.parse(body);
      if (!data || !data.id || !data.answers) throw new Error('bad payload');
      await postApplication(data);
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ ok: true }));
    } catch (e) {
      console.error('apply intake error:', e.message);
      res.writeHead(503, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ ok: false, error: e.message }));
    }
  });
}).listen(CONFIG.port, () => console.log('Application intake listening on port ' + CONFIG.port));

/* ---------------- startup ---------------- */
client.once(Events.ClientReady, async () => {
  console.log('Logged in as ' + client.user.tag);
  try {
    const guild = await client.guilds.fetch(CONFIG.guildId);
    await guild.commands.set([{
      name: 'setchannel',
      description: 'Set the channel where new staff applications are posted',
      default_member_permissions: String(PermissionFlagsBits.ManageGuild),
      options: [{
        name: 'channel', description: 'The applications channel', type: 7, required: true,
        channel_types: [ChannelType.GuildText],
      }],
    }]);
    console.log('Slash commands registered for guild ' + guild.name);
  } catch (e) { console.error('Command registration failed (check guildId):', e.message); }
});

client.login(CONFIG.token);

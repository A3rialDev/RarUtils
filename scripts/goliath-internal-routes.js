
function discordEmoji(name, fallback) {
  const key = 'DISCORD_EMOJI_' + String(name || '').toUpperCase();
  return process.env[key] || fallback;
}

const EMO = {
  player: () => discordEmoji('PLAYER', '👤'),
  staff: () => discordEmoji('STAFF', '🛡️'),
  id: () => discordEmoji('ID', '🆔'),
  reason: () => discordEmoji('REASON', '📋'),
  duration: () => discordEmoji('DURATION', '⏱️'),
  type: () => discordEmoji('TYPE', '📂'),
  word: () => discordEmoji('WORD', '🚫'),
  message: () => discordEmoji('MESSAGE', '💬'),
  alert: () => discordEmoji('ALERT', '🚨')
};

function stripMcText(raw) {
  if (raw == null) return '';
  let s = String(raw);
  s = s.replace(/&#[0-9a-fA-F]{6}/g, '');
  s = s.replace(/§#[0-9a-fA-F]{6}/g, '');
  s = s.replace(/&[0-9a-fk-orx]/gi, '');
  s = s.replace(/§[0-9a-fk-orx]/gi, '');
  s = s.replace(/<\/?[^>]+>/g, '');
  s = s.replace(/\[(?:RARSUS|RARSMP|RARUTILS|ANTICHEAT|SECURITY|VULCAN)\]\s*/gi, '');
  return s.replace(/\s+/g, ' ').trim();
}

function clipText(raw, max) {
  const s = stripMcText(raw);
  if (!s) return '—';
  if (s.length <= max) return s;
  return s.slice(0, Math.max(0, max - 1)) + '…';
}

function mcHead(uuid, name) {
  const id = (uuid && String(uuid).replace(/-/g, '')) || name || 'Steve';
  return 'https://mc-heads.net/avatar/' + id + '/128';
}

function parseIssuedAt(issuedAt) {
  if (!issuedAt) return new Date();
  const n = Number(issuedAt);
  if (!Number.isFinite(n)) return new Date();
  return n > 1e12 ? new Date(n) : new Date(n * 1000);
}

function formatDuration(type, permanent, expiresAtLabel, durationLabel) {
  if (durationLabel) return clipText(durationLabel, 64);
  const t = String(type || '').toUpperCase();
  if (t === 'WARN' || t === 'KICK') return '—';
  if (permanent) return 'Permanent';
  return expiresAtLabel ? clipText(expiresAtLabel, 64) : 'Temporary';
}

const PUNISHMENT_META = {
  BAN: { title: 'Player Banned', label: 'Ban', color: 0xE22F2F, footer: 'RarSMP Security' },
  MUTE: { title: 'Player Muted', label: 'Mute', color: 0xF39C12, footer: 'RarSMP Security' },
  WARN: { title: 'Player Warned', label: 'Warning', color: 0xFF8C42, footer: 'RarSMP Security' },
  KICK: { title: 'Player Kicked', label: 'Kick', color: 0x95A5A6, footer: 'RarSMP Security' },
  BLACKLIST: { title: 'Player Blacklisted', label: 'Blacklist', color: 0x992D22, footer: 'RarSMP Security' }
};

function buildPunishmentEmbed(payload) {
  const punishType = String(payload.type || '').toUpperCase();
  const meta = PUNISHMENT_META[punishType] || {
    title: 'Punishment Logged',
    label: punishType || 'Unknown',
    color: 0x5865F2,
    footer: 'RarSMP Security'
  };
  const player = clipText(payload.playerName, 32);
  const staff = clipText(payload.staffName, 32);
  const reason = clipText(payload.reason, 900);
  const id = clipText(payload.id, 24);
  const duration = formatDuration(
    punishType,
    payload.permanent,
    payload.expiresAtLabel,
    payload.durationLabel
  );
  const head = mcHead(payload.playerUuid, player);
  const footerIcon = process.env.DISCORD_EMBED_FOOTER_ICON || undefined;

  return {
    author: { name: player, icon_url: head },
    title: meta.title,
    description: reason === '—' ? '*No reason provided*' : '> ' + reason,
    color: meta.color,
    fields: [
      { name: EMO.staff() + ' Staff', value: '`' + staff + '`', inline: true },
      { name: EMO.id() + ' Case', value: '`' + id + '`', inline: true },
      { name: EMO.type() + ' Type', value: meta.label, inline: true },
      { name: EMO.duration() + ' Duration', value: '`' + duration + '`', inline: true }
    ],
    footer: footerIcon
      ? { text: meta.footer + ' · ' + id, icon_url: footerIcon }
      : { text: meta.footer + ' · ' + id },
    timestamp: parseIssuedAt(payload.issuedAt).toISOString()
  };
}

function buildChatViolationEmbed(payload) {
  const player = clipText(payload.playerName, 32);
  const word = clipText(payload.word, 64);
  const id = payload.id ? clipText(payload.id, 24) : '—';
  const message = clipText(payload.message, 900);
  const head = mcHead(payload.playerUuid, player);
  const footerIcon = process.env.DISCORD_EMBED_FOOTER_ICON || undefined;

  return {
    author: { name: player, icon_url: head },
    title: 'Chat Filter Violation',
    description: message === '—' ? '*Empty message*' : '> ' + message,
    color: 0xFF0000,
    fields: [
      { name: EMO.word() + ' Blocked', value: '`' + word + '`', inline: true },
      { name: EMO.id() + ' Case', value: '`' + id + '`', inline: true }
    ],
    footer: footerIcon
      ? { text: 'RarSMP Chat Filter · ' + id, icon_url: footerIcon }
      : { text: 'RarSMP Chat Filter · ' + id },
    timestamp: parseIssuedAt(payload.timestamp).toISOString()
  };
}

app.post('/internal/punishment', internalAuth, async (req, res) => {
  const { type, id, playerUuid, playerName, staffName, reason, permanent, expiresAtLabel, durationLabel, issuedAt } = req.body;
  if (!type || !id || !playerName || !reason || !staffName)
    return res.status(400).json({ error: 'Missing required fields' });
  const punishType = String(type).toUpperCase();
  const cleanReason = stripMcText(reason);
  const cleanStaff = stripMcText(staffName);
  const timestamp = parseIssuedAt(issuedAt).toISOString().replace('T', ' ').split('.')[0];
  if (punishType === 'BAN' || punishType === 'BLACKLIST') {
    try {
      const durationDb = formatDuration(punishType, permanent, expiresAtLabel, durationLabel);
      db.prepare('INSERT OR REPLACE INTO bans (ban_id, player_name, player_uuid, reason, moderator, duration, active, timestamp) VALUES (?, ?, ?, ?, ?, ?, ?, ?)')
        .run(id, playerName, playerUuid || null, cleanReason, cleanStaff, durationDb === 'Permanent' ? 'permanent' : durationDb, 1, timestamp);
    } catch (e) { return res.status(500).json({ error: e.message }); }
  }
  await sendDiscordMessage(buildPunishmentEmbed({
    type: punishType,
    id,
    playerUuid,
    playerName,
    staffName,
    reason,
    permanent,
    expiresAtLabel,
    durationLabel,
    issuedAt
  }));
  res.json({ success: true, id, type: punishType });
});

app.post('/internal/chat-violation', internalAuth, async (req, res) => {
  const { id, playerUuid, playerName, word, message, timestamp } = req.body;
  if (!playerName || !word)
    return res.status(400).json({ error: 'Missing required fields' });
  await sendDiscordMessage(buildChatViolationEmbed({ id, playerUuid, playerName, word, message, timestamp }));
  res.json({ success: true, id: id || null });
});

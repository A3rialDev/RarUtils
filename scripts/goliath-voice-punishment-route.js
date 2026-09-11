
app.post('/internal/voice-punishment', express.json({ limit: '2mb' }), internalAuth, async (req, res) => {
  const {
    type, id, playerUuid, playerName, staffName, reason, permanent, expiresAtLabel, durationLabel, issuedAt,
    transcript, matchedWord, audioBase64, audioFormat
  } = req.body;
  if (!type || !id || !playerName || !reason || !staffName)
    return res.status(400).json({ error: 'Missing required fields' });
  const punishType = String(type).toUpperCase();
  const embed = buildPunishmentEmbed({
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
  });
  embed.title = '🎙️ Voice Mute';
  embed.footer = { text: 'RarSMP Voice Moderation · ' + clipText(id, 24) };
  if (matchedWord) {
    embed.fields.push({ name: EMO.word() + ' Matched', value: '`' + clipText(matchedWord, 64) + '`', inline: true });
  }
  if (transcript) {
    embed.fields.push({ name: '📝 Transcript', value: clipText(transcript, 900), inline: false });
  }
  if (audioBase64) {
    embed.fields.push({ name: '🎧 Recording', value: 'Voice clip attached below.', inline: false });
  }
  if (audioBase64) {
    const ext = audioFormat || 'wav';
    const safeName = String(playerName).replace(/[^a-zA-Z0-9_-]/g, '_');
    await sendDiscordMessageWithFile(embed, Buffer.from(audioBase64, 'base64'), safeName + '-voice.' + ext);
  } else {
    await sendDiscordMessage(embed);
  }
  res.json({ success: true, id, type: punishType, voice: true });
});

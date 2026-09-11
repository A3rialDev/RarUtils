#!/usr/bin/env python3
from pathlib import Path

index = Path("/var/lib/pterodactyl/volumes/bf03d262-b2f1-4a12-8b6c-756d9d1bd279/index.js")
patch = Path("/tmp/goliath-voice-punishment-route.js")
text = index.read_text()

if "sendDiscordMessageWithFile" not in text:
    marker = "async function sendDiscordMessage(embed) {"
    if marker not in text:
        raise SystemExit("sendDiscordMessage marker not found")
    helper = """
async function sendDiscordMessageWithFile(embed, fileBuffer, filename) {
  const channelId = getIngameLogsChannelId();
  if (!channelId || !BOT_TOKEN) {
    console.error('Voice punishment log skipped: no ingame logs channel or bot token');
    return;
  }
  const boundary = '----RarUtilsVoice' + Date.now();
  const payload = JSON.stringify({ embeds: [embed] });
  const header = Buffer.from(
    '--' + boundary + '\\r\\n' +
    'Content-Disposition: form-data; name="payload_json"\\r\\n' +
    'Content-Type: application/json\\r\\n\\r\\n' +
    payload + '\\r\\n' +
    '--' + boundary + '\\r\\n' +
    'Content-Disposition: form-data; name="files[0]"; filename="' + filename + '"\\r\\n' +
    'Content-Type: audio/wav\\r\\n\\r\\n',
    'utf8'
  );
  const footer = Buffer.from('\\r\\n--' + boundary + '--\\r\\n', 'utf8');
  const body = Buffer.concat([header, fileBuffer, footer]);
  try {
    const r = await fetch('https://discord.com/api/v10/channels/' + channelId + '/messages', {
      method: 'POST',
      headers: {
        'Authorization': 'Bot ' + BOT_TOKEN,
        'Content-Type': 'multipart/form-data; boundary=' + boundary
      },
      body
    });
    if (!r.ok) console.error('Discord voice file API error:', r.status, await r.text());
  } catch (e) {
    console.error('Discord voice file send error:', e.message);
  }
}

"""
    text = text.replace(marker, helper + marker, 1)
    print("added sendDiscordMessageWithFile")

if "/internal/voice-punishment" not in text:
    route = patch.read_text()
    marker = "// ==================== PUBLIC API ENDPOINTS ===================="
    if marker not in text:
        raise SystemExit("public API marker not found")
    text = text.replace(marker, route + "\n" + marker, 1)
    print("added /internal/voice-punishment route")
else:
    print("voice-punishment route already present")

index.write_text(text)

vm = Path("/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed/plugins/RarUtils/utils/gameplay/voice-moderation.yml")
if vm.exists():
    vt = vm.read_text()
    updates = [
        ("discord:\n  enabled: false", "discord:\n  enabled: true\n  use-goliath: true\n  include-audio: true"),
        ("  enabled: false\n  webhook-url: ''", "  enabled: true\n  use-goliath: true\n  include-audio: true"),
    ]
    for old, new in updates:
        if old in vt:
            vt = vt.replace(old, new, 1)
            break
    if "instant-mute-slurs" not in vt and "insult-filter:" in vt:
        vt = vt.replace(
            "insult-filter:\n  enabled: true\n  use-chat-filter-words: true",
            "insult-filter:\n  enabled: true\n  use-chat-filter-words: true\n  instant-mute-slurs: true\n  slur-words:\n    - nigger\n    - nigga\n    - faggot\n    - fag\n    - kike\n    - retard\n    - paki\n    - dyke\n  slur-mute-reason: Slurs",
            1,
        )
    vm.write_text(vt)
    print("updated live voice-moderation.yml")

vm = Path("/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed/plugins/RarUtils/utils/gameplay/voice-moderation.yml")
if vm.exists():
    vt = vm.read_text()
    vt2 = vt.replace("http://127.0.0.1:8765/analyze", "http://172.18.0.1:8765/analyze")
    if vt2 != vt:
        vm.write_text(vt2)
        print("fixed STT external url for Docker")

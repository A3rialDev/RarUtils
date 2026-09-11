#!/bin/bash
set -e
GOLIATH=/var/lib/pterodactyl/volumes/bf03d262-b2f1-4a12-8b6c-756d9d1bd279/index.js
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
VM=$MAIN/plugins/RarUtils/utils/gameplay/voice-moderation.yml

cp "$GOLIATH" "$GOLIATH.bak-$(date +%Y%m%d-%H%M%S)"

# Raise global JSON limit (default 100kb causes HTTP 413 on voice WAV base64)
sed -i "s/app.use(express.json());/app.use(express.json({ limit: '2mb' }));/" "$GOLIATH"

# Route-level limit as well
sed -i "s|app.post('/internal/voice-punishment', internalAuth,|app.post('/internal/voice-punishment', express.json({ limit: '2mb' }), internalAuth,|" "$GOLIATH"

grep -n 'express.json' "$GOLIATH" | head -5

# Voice moderation live config fixes
if [ -f "$VM" ]; then
  cp "$VM" "$VM.bak-$(date +%Y%m%d-%H%M%S)"
  sed -i 's/apply-punish-mute: false/apply-punish-mute: true/' "$VM"
  if ! grep -q 'max-audio-bytes' "$VM"; then
    sed -i '/include-audio: true/a\  max-audio-bytes: 150000' "$VM"
  fi
  grep -E 'apply-punish|max-audio|external:|url:' "$VM" | head -8
fi

systemctl restart rarsmp-website
echo "Goliath restarted"

# Reload RarUtils configs without full restart
docker exec 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed rcon-cli "rarutils reload" 2>/dev/null || echo "Run /rarutils reload in-game if needed"

echo "done"

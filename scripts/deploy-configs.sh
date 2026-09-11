#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
for V in "$MAIN" "$DEV"; do
  cp /tmp/homes.yml "$V/plugins/RarUtils/utils/gameplay/homes.yml"
  cp /tmp/deathmessages.yml "$V/plugins/RarUtils/utils/player/deathmessages.yml"
  echo "updated configs on $V"
done
cp /tmp/voice-moderation.yml "$MAIN/plugins/RarUtils/utils/gameplay/voice-moderation.yml"
sed -i 's|http://127.0.0.1:8765/analyze|http://172.18.0.1:8765/analyze|' "$MAIN/plugins/RarUtils/utils/gameplay/voice-moderation.yml"
sed -i 's/apply-punish-mute: false/apply-punish-mute: true/' "$MAIN/plugins/RarUtils/utils/gameplay/voice-moderation.yml"
chown -R pterodactyl:pterodactyl "$MAIN/plugins/RarUtils/utils" "$DEV/plugins/RarUtils/utils"
grep -E 'apply-punish|url:|prefixes:' "$MAIN/plugins/RarUtils/utils/gameplay/voice-moderation.yml" "$MAIN/plugins/RarUtils/utils/theme.yml" | head -8
echo "configs-done"

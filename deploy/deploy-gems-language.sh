#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
for V in "$MAIN" "$DEV" "$LOBBY"; do
  rm -f "$V/plugins/RarUtils.jar.bak-"*
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  mkdir -p "$V/plugins/RarUtils/utils/player" "$V/plugins/RarUtils/utils/gameplay" "$V/plugins/RarUtils/utils/commands" "$V/plugins/RarUtils/utils/guis"
  cp /tmp/rarutils-configs/utils/player/language.yml "$V/plugins/RarUtils/utils/player/language.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/player/language.yml"
  for f in shardshop.yml freemoney.yml chatcolors.yml chat.yml stats.yml guard.yml tags.yml achievements.yml rtp.yml spawn.yml homes.yml team.yml tpa.yml portal-zones.yml; do
    cp "/tmp/rarutils-configs/utils/gameplay/$f" "$V/plugins/RarUtils/utils/gameplay/$f"
    chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/gameplay/$f"
  done
  cp /tmp/rarutils-configs/utils/commands/commandblocker.yml "$V/plugins/RarUtils/utils/commands/commandblocker.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/commands/commandblocker.yml"
  cp /tmp/rarutils-configs/utils/guis/rarsmp-menu.yml "$V/plugins/RarUtils/utils/guis/rarsmp-menu.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/guis/rarsmp-menu.yml"
  echo "updated $V"
done
docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'fee65200|52c5e00c|5eabaffd'
ls -la "$MAIN/plugins/RarUtils.jar"
echo deploy done

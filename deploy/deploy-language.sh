#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Deploy RarUtils to main + dev + lobby ==="
for V in "$MAIN" "$DEV" "$LOBBY"; do
  rm -f "$V/plugins/RarUtils.jar.bak-"*
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"

  mkdir -p "$V/plugins/RarUtils/utils/player"
  mkdir -p "$V/plugins/RarUtils/utils/i18n"
  mkdir -p "$V/plugins/RarUtils/utils/commands"
  mkdir -p "$V/plugins/RarUtils/utils/guis"
  mkdir -p "$V/plugins/RarUtils/utils/gameplay"
  mkdir -p "$V/plugins/RarUtils/data"

  for f in language.yml settings.yml; do
    cp "/tmp/rarutils-configs/utils/player/$f" "$V/plugins/RarUtils/utils/player/$f"
    chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/player/$f"
  done

  for f in achievements.yml voice-moderation.yml team.yml tpa.yml spawners.yml shardshop.yml homes.yml warps.yml duel.yml; do
    if [ -f "/tmp/rarutils-configs/utils/gameplay/$f" ]; then
      cp "/tmp/rarutils-configs/utils/gameplay/$f" "$V/plugins/RarUtils/utils/gameplay/$f"
      chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/gameplay/$f"
    fi
  done

  cp /tmp/rarutils-configs/utils/i18n/en.yml "$V/plugins/RarUtils/utils/i18n/en.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/i18n/en.yml"

  cp /tmp/rarutils-configs/utils/commands/commandblocker.yml "$V/plugins/RarUtils/utils/commands/commandblocker.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/commands/commandblocker.yml"
  if [ -f /tmp/rarutils-configs/utils/commands/commandcooldown.yml ]; then
    cp /tmp/rarutils-configs/utils/commands/commandcooldown.yml "$V/plugins/RarUtils/utils/commands/commandcooldown.yml"
    chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/commands/commandcooldown.yml"
  fi

  if [ -f /tmp/rarutils-configs/utils/guis/links.yml ]; then
    cp /tmp/rarutils-configs/utils/guis/links.yml "$V/plugins/RarUtils/utils/guis/links.yml"
    chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/guis/links.yml"
  fi

  cp /tmp/rarutils-configs/config.yml "$V/plugins/RarUtils/config.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/config.yml"

  echo "  updated $V"
done

echo "=== Restart lobby, main, dev ==="
docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'fee65200|52c5e00c|5eabaffd'
ls -la "$MAIN/plugins/RarUtils.jar" "$MAIN/plugins/RarUtils/utils/player/language.yml"
echo "=== deploy done ==="

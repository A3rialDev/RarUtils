#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
STAMP=$(date +%Y%m%d-%H%M%S)

for V in "$MAIN" "$DEV" "$LOBBY"; do
  echo "=== $V ==="
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
    cp /tmp/messages.yml "$V/plugins/RarUtils/messages.yml"
    chown pterodactyl:pterodactyl "$V/plugins/RarUtils/messages.yml"
    mkdir -p "$V/plugins/RarUtils/utils/player"
    dest="$V/plugins/RarUtils/utils/player/settings.yml"
    cp "$dest" "$dest.bak-$STAMP" 2>/dev/null || true
    cp /tmp/settings.yml "$dest"
    chown pterodactyl:pterodactyl "$dest"
done

echo "=== restart ==="
docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'fee65200|52c5e00c|5eabaffd'
echo "=== done ==="

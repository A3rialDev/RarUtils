#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
SRC=/tmp/rarutils-deploy
STAMP=$(date +%Y%m%d-%H%M%S)

for V in "$MAIN" "$DEV"; do
  echo "=== deploying RarUtils to $V ==="
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp "$SRC/RarUtils.jar" "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  mkdir -p "$V/plugins/RarUtils/utils/gameplay"
  for f in rtp.yml vulcan-integration.yml warps.yml homes.yml spawn.yml tpa.yml team.yml portal-zones.yml; do
    dest="$V/plugins/RarUtils/utils/gameplay/$f"
    cp "$dest" "$dest.bak-$STAMP" 2>/dev/null || true
    cp "$SRC/$f" "$dest"
    chown pterodactyl:pterodactyl "$dest"
    echo "  updated $f"
  done
done

echo "=== restarting main + dev ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 8
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd'
echo "=== plugin deploy done ==="

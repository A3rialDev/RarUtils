#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
STAMP=$(date +%Y%m%d-%H%M%S)
for V in "$MAIN" "$DEV"; do
  echo "=== deploying to $V ==="
  rm -f "$V/plugins/RarUtils.jar.bak-"*
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  ls -la "$V/plugins/RarUtils.jar"
  if [ -f /tmp/theme.yml ]; then
    THEME="$V/plugins/RarUtils/utils/theme.yml"
    mkdir -p "$(dirname "$THEME")"
    if [ -f "$THEME" ]; then
      cp "$THEME" "$THEME.bak-$STAMP"
    fi
    cp /tmp/theme.yml "$THEME"
    chown pterodactyl:pterodactyl "$THEME"
    echo "  updated $THEME"
  fi
done
echo "=== restarting servers ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd'
echo "=== done ==="

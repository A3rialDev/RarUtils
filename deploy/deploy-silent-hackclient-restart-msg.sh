#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
STAMP=$(date +%Y%m%d-%H%M%S)
for V in "$MAIN" "$DEV"; do
  echo "=== deploying to $V ==="
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  UTILS="$V/plugins/RarUtils/utils"
  mkdir -p "$UTILS/gameplay"
  if [ -f "$UTILS/gameplay/hackclient.yml" ]; then
    cp "$UTILS/gameplay/hackclient.yml" "$UTILS/gameplay/hackclient.yml.bak-$STAMP"
  fi
  if [ -f "$UTILS/gameplay/crossserver-status.yml" ]; then
    cp "$UTILS/gameplay/crossserver-status.yml" "$UTILS/gameplay/crossserver-status.yml.bak-$STAMP"
  fi
  cp /tmp/hackclient.yml "$UTILS/gameplay/hackclient.yml"
  cp /tmp/crossserver-status.yml "$UTILS/gameplay/crossserver-status.yml"
  chown -R pterodactyl:pterodactyl "$UTILS/gameplay/hackclient.yml" "$UTILS/gameplay/crossserver-status.yml"
  echo "  jar + hackclient.yml + crossserver-status.yml"
done
echo "=== restarting servers ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd'
echo "=== done ==="

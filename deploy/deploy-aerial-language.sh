#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
STAMP=$(date +%Y%m%d-%H%M%S)
for V in "$MAIN" "$DEV" "$LOBBY"; do
  echo "=== deploying RarUtils to $V ==="
  sudo cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  sudo cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  sudo chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  sudo ls -la "$V/plugins/RarUtils.jar"
done
echo "=== restarting main, dev, lobby ==="
sudo docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
sudo docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sudo docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
sleep 12
sudo docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd|fee65200'
echo "=== done ==="

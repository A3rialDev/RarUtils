#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
for V in "$DEV" "$LOBBY"; do
  echo "=== installing voicechat on $V ==="
  sudo cp "$MAIN/plugins/voicechat-bukkit-2.6.20.jar" "$V/plugins/"
  sudo chown pterodactyl:pterodactyl "$V/plugins/voicechat-bukkit-2.6.20.jar"
  sudo ls -la "$V/plugins/voicechat-bukkit-2.6.20.jar"
done
echo "=== restarting dev + lobby ==="
sudo docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sudo docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
sleep 90
echo "=== dev RarUtils ==="
sudo grep -i RarUtils "$DEV/logs/latest.log" | tail -5
echo "=== lobby RarUtils ==="
sudo grep -i RarUtils "$LOBBY/logs/latest.log" | tail -5

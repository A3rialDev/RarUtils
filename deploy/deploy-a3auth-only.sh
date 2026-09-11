#!/bin/bash
set -e
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Deploy A3Auth to lobby, main, dev ==="
for V in "$LOBBY" "$MAIN" "$DEV"; do
  rm -f "$V/plugins/A3Auth.jar.bak-"*
  rm -f "$V/plugins/A3Auth-1.0-SNAPSHOT.jar"*
  cp /tmp/A3Auth-1.0-SNAPSHOT.jar "$V/plugins/A3Auth.jar"
  chown pterodactyl:pterodactyl "$V/plugins/A3Auth.jar"
  mkdir -p "$V/plugins/A3Auth"
  cp /tmp/messages.yml "$V/plugins/A3Auth/messages.yml"
  chown pterodactyl:pterodactyl "$V/plugins/A3Auth/messages.yml"
done

if [ -f /tmp/patch-a3auth-network.sh ]; then
  bash /tmp/patch-a3auth-network.sh
fi

echo "=== Restart lobby, main, dev ==="
docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 10
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'fee65200|52c5e00c|5eabaffd'
head -1 "$LOBBY/plugins/A3Auth/messages.yml"
echo "=== done ==="

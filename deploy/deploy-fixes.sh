#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Deploy RarUtils to main + dev + lobby ==="
for V in "$MAIN" "$DEV" "$LOBBY"; do
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
done

echo "=== Deploy A3Auth to lobby + main + dev ==="
for V in "$LOBBY" "$MAIN" "$DEV"; do
  cp "$V/plugins/A3Auth.jar" "$V/plugins/A3Auth.jar.bak-$STAMP" 2>/dev/null || true
  cp /tmp/A3Auth-1.0-SNAPSHOT.jar "$V/plugins/A3Auth.jar"
  chown pterodactyl:pterodactyl "$V/plugins/A3Auth.jar"
  if [ -f /tmp/messages.yml ]; then
    mkdir -p "$V/plugins/A3Auth"
    cp /tmp/messages.yml "$V/plugins/A3Auth/messages.yml"
    chown pterodactyl:pterodactyl "$V/plugins/A3Auth/messages.yml"
  fi
done

if [ -f /tmp/patch-a3auth-network.sh ]; then
  bash /tmp/patch-a3auth-network.sh
fi

echo "=== Restart lobby, main, dev ==="
docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'fee65200|52c5e00c|5eabaffd'
ls -la "$MAIN/plugins/RarUtils.jar" "$LOBBY/plugins/A3Auth.jar"
echo "=== done ==="

#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Deploy RarGate to proxy ==="
cp "$PROXY/plugins/RarGate.jar" "$PROXY/plugins/RarGate.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/RarGate.jar "$PROXY/plugins/RarGate.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate.jar"
mkdir -p "$PROXY/plugins/RarGate"
cp "$PROXY/plugins/RarGate/config.yml" "$PROXY/plugins/RarGate/config.yml.bak-$STAMP" 2>/dev/null || true
cp /tmp/rargate-config.yml "$PROXY/plugins/RarGate/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate/config.yml"

echo "=== Deploy LimboBar to proxy ==="
cp "$PROXY/plugins/LimboBar.jar" "$PROXY/plugins/LimboBar.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/LimboBar.jar "$PROXY/plugins/LimboBar.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/LimboBar.jar"
mkdir -p "$PROXY/plugins/LimboBar"
cp /tmp/limbobar-config.yml "$PROXY/plugins/LimboBar/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/LimboBar/config.yml"

echo "=== Deploy RarUtils + hackclient.yml to main + dev + lobby ==="
for V in "$MAIN" "$DEV" "$LOBBY"; do
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  mkdir -p "$V/plugins/RarUtils/utils/gameplay"
  cp "$V/plugins/RarUtils/utils/gameplay/hackclient.yml" \
     "$V/plugins/RarUtils/utils/gameplay/hackclient.yml.bak-$STAMP" 2>/dev/null || true
  cp /tmp/hackclient.yml "$V/plugins/RarUtils/utils/gameplay/hackclient.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/gameplay/hackclient.yml"
  cp /tmp/crossserver-status.yml "$V/plugins/RarUtils/utils/gameplay/crossserver-status.yml" 2>/dev/null || true
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/gameplay/crossserver-status.yml" 2>/dev/null || true
done

echo "=== Restart proxy, main, dev, lobby ==="
docker restart -t 60 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'd4bfa898|52c5e00c|5eabaffd|fee65200'
echo "=== done ==="

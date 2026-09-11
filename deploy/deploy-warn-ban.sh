#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Deploy RarGate ==="
cp "$PROXY/plugins/RarGate.jar" "$PROXY/plugins/RarGate.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/RarGate.jar "$PROXY/plugins/RarGate.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate.jar"
mkdir -p "$PROXY/plugins/RarGate"
cp /tmp/rargate-config.yml "$PROXY/plugins/RarGate/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate/config.yml"

echo "=== Deploy RarUtils hackclient.yml ==="
cp "$MAIN/plugins/RarUtils.jar" "$MAIN/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/RarUtils.jar "$MAIN/plugins/RarUtils.jar"
chown pterodactyl:pterodactyl "$MAIN/plugins/RarUtils.jar"
mkdir -p "$MAIN/plugins/RarUtils/utils/gameplay"
cp /tmp/hackclient.yml "$MAIN/plugins/RarUtils/utils/gameplay/hackclient.yml"
chown pterodactyl:pterodactyl "$MAIN/plugins/RarUtils/utils/gameplay/hackclient.yml"

echo "=== Restart proxy + main ==="
docker restart -t 60 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'd4bfa898|52c5e00c'
echo "=== done ==="

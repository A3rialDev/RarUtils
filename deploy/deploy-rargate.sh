#!/bin/bash
set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Remove Rarsus + AntiSpoof ==="
rm -rf "$MAIN/plugins/Rarsus" "$MAIN/plugins/AntiSpoof"
rm -f "$MAIN/plugins/.paper-remapped/Rarsus-"*.jar 2>/dev/null || true

echo "=== Deploy RarGate to Velocity ==="
cp "$PROXY/plugins/RarGate.jar" "$PROXY/plugins/RarGate.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/RarGate.jar "$PROXY/plugins/RarGate.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate.jar"
mkdir -p "$PROXY/plugins/RarGate"
if [ -f /tmp/rargate-config.yml ]; then
  cp "$PROXY/plugins/RarGate/config.yml" "$PROXY/plugins/RarGate/config.yml.bak-$STAMP" 2>/dev/null || true
  cp /tmp/rargate-config.yml "$PROXY/plugins/RarGate/config.yml"
  chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate/config.yml"
fi
ls -la "$PROXY/plugins/RarGate.jar"

echo "=== Deploy RarUtils to main + dev ==="
for V in "$MAIN" "$DEV"; do
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  mkdir -p "$V/plugins/RarUtils/utils/gameplay"
  cp "$V/plugins/RarUtils/utils/gameplay/hackclient.yml" \
     "$V/plugins/RarUtils/utils/gameplay/hackclient.yml.bak-$STAMP" 2>/dev/null || true
  cp /tmp/hackclient.yml "$V/plugins/RarUtils/utils/gameplay/hackclient.yml"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/gameplay/hackclient.yml"
  ls -la "$V/plugins/RarUtils.jar"
done

echo "=== Patch Velocity kick routing ==="
if [ -f /tmp/patch-velocity-kick.sh ]; then
  bash /tmp/patch-velocity-kick.sh
fi

echo "=== Restart all ==="
docker restart -t 60 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 15
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'd4bfa898|52c5e00c|5eabaffd'
echo "=== done ==="

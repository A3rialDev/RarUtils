#!/bin/bash
set -e
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Deploy RarGate + RarPremium to proxy ==="
cp "$PROXY/plugins/RarGate.jar" "$PROXY/plugins/RarGate.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/RarGate.jar "$PROXY/plugins/RarGate.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate.jar"
mkdir -p "$PROXY/plugins/RarGate"
cp "$PROXY/plugins/RarGate/config.yml" "$PROXY/plugins/RarGate/config.yml.bak-$STAMP" 2>/dev/null || true
cp /tmp/rargate-config.yml "$PROXY/plugins/RarGate/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate/config.yml"

if [ -f "$PROXY/plugins/RarPremium.jar" ]; then
  cp "$PROXY/plugins/RarPremium.jar" "$PROXY/plugins/RarPremium.jar.bak-$STAMP"
fi
cp /tmp/RarPremium.jar "$PROXY/plugins/RarPremium.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarPremium.jar"
mkdir -p "$PROXY/plugins/RarPremium"
cp /tmp/rarpremium-config.yml "$PROXY/plugins/RarPremium/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarPremium/config.yml"

echo "=== Deploy A3Auth to lobby, main + dev ==="
for V in "$LOBBY" "$MAIN" "$DEV"; do
  rm -f "$V/plugins/A3Auth.jar.bak-"*
  rm -f "$V/plugins/A3Auth-1.0-SNAPSHOT.jar"*
  cp /tmp/A3Auth-1.0-SNAPSHOT.jar "$V/plugins/A3Auth.jar"
  chown pterodactyl:pterodactyl "$V/plugins/A3Auth.jar"
  mkdir -p "$V/plugins/A3Auth"
  cp "$V/plugins/A3Auth/messages.yml" "$V/plugins/A3Auth/messages.yml.bak-$STAMP" 2>/dev/null || true
  cp /tmp/messages.yml "$V/plugins/A3Auth/messages.yml"
  chown pterodactyl:pterodactyl "$V/plugins/A3Auth/messages.yml"
done

echo "=== Restart proxy, lobby, main, dev ==="
docker restart -t 60 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
docker restart -t 90 fee65200-9be5-49a3-ae0c-40841a9ed2d5
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep -E 'd4bfa898|fee65200|52c5e00c|5eabaffd'
ls -la "$LOBBY/plugins/A3Auth.jar" "$MAIN/plugins/A3Auth.jar"
echo "=== done ==="

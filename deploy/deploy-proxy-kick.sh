#!/bin/bash
set -e
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== Deploy RarGate kick routing ==="
cp "$PROXY/plugins/RarGate.jar" "$PROXY/plugins/RarGate.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/RarGate.jar "$PROXY/plugins/RarGate.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate.jar"
mkdir -p "$PROXY/plugins/RarGate"
cp /tmp/rargate-config.yml "$PROXY/plugins/RarGate/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate/config.yml"

echo "=== Patch velocity.toml ==="
bash /tmp/patch-velocity-kick.sh

echo "=== Restart proxy ==="
docker restart -t 60 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
sleep 12
docker ps --format '{{.Names}} {{.Status}}' | grep d4bfa898
grep -A2 '^try' "$PROXY/velocity.toml"
grep 'failover-on-unexpected-server-disconnect' "$PROXY/velocity.toml"
sudo grep -i rargate "$PROXY/logs/latest.log" | tail -3
echo "=== done ==="

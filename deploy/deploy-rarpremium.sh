#!/bin/bash
set -e
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
STAMP=$(date +%Y%m%d-%H%M%S)
cp "$PROXY/plugins/RarPremium.jar" "$PROXY/plugins/RarPremium.jar.bak-$STAMP" 2>/dev/null || true
cp /tmp/RarPremium.jar "$PROXY/plugins/RarPremium.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarPremium.jar"
mkdir -p "$PROXY/plugins/RarPremium"
cp "$PROXY/plugins/RarPremium/config.yml" "$PROXY/plugins/RarPremium/config.yml.bak-$STAMP" 2>/dev/null || true
cp /tmp/config.yml "$PROXY/plugins/RarPremium/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarPremium/config.yml"
docker restart -t 60 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
sleep 8
docker ps --format '{{.Names}} {{.Status}}' | grep d4bfa898
ls -la "$PROXY/plugins/RarPremium.jar"
echo done

#!/bin/bash
set -euo pipefail

GOLIATH_VOL="bf03d262-b2f1-4a12-8b6c-756d9d1bd279"
MAIN_VOL="52c5e00c-deb8-4b7d-a1d1-214c960fa1ed"
GOLIATH="/var/lib/pterodactyl/volumes/${GOLIATH_VOL}"
MAIN="/var/lib/pterodactyl/volumes/${MAIN_VOL}"

echo "=== Patch Goliath Discord embeds ==="
python3 /tmp/patch-goliath-embeds.py

echo "=== Deploy RarUtils + goliath.yml ==="
cp /tmp/RarUtils.jar "$MAIN/plugins/RarUtils.jar"
mkdir -p "$MAIN/plugins/RarUtils/utils/goliath"
cp /tmp/goliath.yml "$MAIN/plugins/RarUtils/utils/goliath/goliath.yml"

echo "=== Restart Goliath + main SMP ==="
docker restart "$GOLIATH_VOL" "$MAIN_VOL" 2>/dev/null || true
sleep 2
docker ps --filter "name=${GOLIATH_VOL}" --filter "name=${MAIN_VOL}" --format '{{.Names}} {{.Status}}'
echo "=== done ==="

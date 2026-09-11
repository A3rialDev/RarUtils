#!/bin/bash
set -e
SRC="${BRANDING_SRC:-/home/ubuntu/branding-deploy}"
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
STAMP=$(date +%Y%m%d-%H%M%S)

for V in "$MAIN" "$DEV"; do
  echo "=== branding backend $V ==="
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp "$SRC/RarUtils.jar" "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  mkdir -p "$V/plugins/RarUtils/backgrounds"
  cp "$V/plugins/RarUtils/backgrounds/server-background.png" "$V/plugins/RarUtils/backgrounds/server-background.png.bak-$STAMP" 2>/dev/null || true
  cp "$SRC/server-background.png" "$V/plugins/RarUtils/backgrounds/server-background.png"
  cp "$SRC/server-icon.png" "$V/server-icon.png"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/backgrounds/server-background.png" "$V/server-icon.png"
  ls -la "$V/server-icon.png" "$V/plugins/RarUtils/backgrounds/server-background.png"
done

echo "=== branding proxy ==="
cp "$PROXY/plugins/RarGate.jar" "$PROXY/plugins/RarGate.jar.bak-$STAMP" 2>/dev/null || true
cp "$SRC/RarGate.jar" "$PROXY/plugins/RarGate.jar"
mkdir -p "$PROXY/plugins/rargate/backgrounds"
cp "$SRC/server-background.png" "$PROXY/plugins/rargate/backgrounds/server-background.png"
cp "$SRC/server-icon.png" "$PROXY/server-icon.png" 2>/dev/null || true
chown -R pterodactyl:pterodactyl "$PROXY/plugins/rargate" "$PROXY/plugins/RarGate.jar" "$PROXY/server-icon.png" 2>/dev/null || true
ls -la "$PROXY/plugins/rargate/backgrounds/server-background.png" "$PROXY/plugins/RarGate.jar" "$PROXY/server-icon.png" 2>/dev/null || true

# Feather API on proxy when a velocity build is available (optional; backend still serves background).
if [ -f "$SRC/feather-server-api-velocity.jar" ]; then
  cp "$SRC/feather-server-api-velocity.jar" "$PROXY/plugins/feather-server-api-0.0.5-velocity.jar"
  chown pterodactyl:pterodactyl "$PROXY/plugins/feather-server-api-0.0.5-velocity.jar"
  echo "installed Feather API on proxy"
fi

echo "=== restarting ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
docker restart -t 90 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd|d4bfa898'
echo "=== done ==="

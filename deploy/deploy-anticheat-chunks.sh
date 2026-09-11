#!/bin/bash
set -e
SRC="${DEPLOY_SRC:-/home/ubuntu/branding-deploy}"
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
STAMP=$(date +%Y%m%d-%H%M%S)

for V in "$MAIN" "$DEV"; do
  echo "=== RarUtils $V ==="
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp "$SRC/RarUtils.jar" "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  for f in security.yml vulcan-integration.yml hackclient.yml; do
    if [ -f "$SRC/$f" ]; then
      dest="$V/plugins/RarUtils/utils/gameplay/$f"
      cp "$dest" "$dest.bak-$STAMP" 2>/dev/null || true
      mkdir -p "$(dirname "$dest")"
      cp "$SRC/$f" "$dest"
      chown pterodactyl:pterodactyl "$dest"
    fi
  done
done

echo "=== RarGate proxy ==="
cp "$PROXY/plugins/RarGate.jar" "$PROXY/plugins/RarGate.jar.bak-$STAMP" 2>/dev/null || true
cp "$SRC/RarGate.jar" "$PROXY/plugins/RarGate.jar"
chown pterodactyl:pterodactyl "$PROXY/plugins/RarGate.jar"
if [ -f "$SRC/rargate-config.yml" ]; then
  cp "$PROXY/plugins/rargate/config.yml" "$PROXY/plugins/rargate/config.yml.bak-$STAMP" 2>/dev/null || true
  cp "$SRC/rargate-config.yml" "$PROXY/plugins/rargate/config.yml"
  chown pterodactyl:pterodactyl "$PROXY/plugins/rargate/config.yml"
fi

echo "=== Rarsus anticheat commands ==="
RARSUS_CFG="$MAIN/plugins/Rarsus/config.yml"
if [ -f "$RARSUS_CFG" ]; then
  cp "$RARSUS_CFG" "$RARSUS_CFG.bak-$STAMP"
  python3 - <<'PY'
from pathlib import Path
import re
path = Path("/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed/plugins/Rarsus/config.yml")
text = path.read_text(encoding="utf-8")
text = text.replace(
    "command: warn %player% &c[RARSUS] Unusual client behavior detected.",
    "command: tempban %player% 12h &c[RARSUS] Cheating — unusual client behavior."
)
text = text.replace(
    "command: kick %player% &c[RARSUS] Kicked for suspicious client modifications.",
    "command: tempban %player% 1d &c[RARSUS] Cheating — suspicious client modifications."
)
text = text.replace(
    "command: tempban %player% 7d &c[RARSUS] Banned for confirmed cheating.",
    "command: tempban %player% 7d &c[RARSUS] Cheating — confirmed."
)
path.write_text(text, encoding="utf-8")
print("patched Rarsus config")
PY
  chown pterodactyl:pterodactyl "$RARSUS_CFG"
fi

echo "=== restarting ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
docker restart -t 90 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd|d4bfa898'
echo "=== done ==="

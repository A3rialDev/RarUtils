set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
STAMP=$(date +%Y%m%d-%H%M%S)

echo "=== installing python3-pil for image conversion ==="
export DEBIAN_FRONTEND=noninteractive
apt-get install -y -qq python3-pil >/dev/null 2>&1 || apt-get update -qq && apt-get install -y -qq python3-pil >/dev/null

echo "=== converting background to 1009x202 PNG ==="
python3 - <<'PYEOF'
from PIL import Image
img = Image.open('/tmp/wp10997577.webp').convert('RGB')
tw, th = 1009, 202
scale = max(tw / img.width, th / img.height)
nw, nh = round(img.width * scale), round(img.height * scale)
img = img.resize((nw, nh), Image.LANCZOS)
left = (nw - tw) // 2
top = (nh - th) // 2
img = img.crop((left, top, left + tw, top + th))
img.save('/tmp/server-background.png', 'PNG', optimize=True)
import os
print('result:', img.size, os.path.getsize('/tmp/server-background.png'), 'bytes')
PYEOF

for V in "$MAIN" "$DEV"; do
  echo "=== deploying to $V ==="
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  mkdir -p "$V/plugins/RarUtils/backgrounds"
  cp "$V/plugins/RarUtils/backgrounds/server-background.png" "$V/plugins/RarUtils/backgrounds/server-background.png.bak-$STAMP" 2>/dev/null || true
  cp /tmp/server-background.png "$V/plugins/RarUtils/backgrounds/server-background.png"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils/backgrounds/server-background.png"
  ls -la "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils/backgrounds/server-background.png"
done

echo "=== restarting servers (graceful, 90s timeout) ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
echo "=== done ==="
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd'

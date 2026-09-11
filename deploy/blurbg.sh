set -e
test -f /tmp/wp10997577.webp || { echo "source image missing"; exit 1; }
python3 - <<'PYEOF'
from PIL import Image, ImageFilter
img = Image.open('/tmp/wp10997577.webp').convert('RGB')
tw, th = 1009, 202
scale = max(tw / img.width, th / img.height)
nw, nh = round(img.width * scale), round(img.height * scale)
img = img.resize((nw, nh), Image.LANCZOS)
left = (nw - tw) // 2
top = (nh - th) // 2
img = img.crop((left, top, left + tw, top + th))
img = img.filter(ImageFilter.GaussianBlur(radius=6))
img.save('/tmp/server-background.png', 'PNG', optimize=True)
import os
print('result:', img.size, os.path.getsize('/tmp/server-background.png'), 'bytes')
PYEOF
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
for V in "$MAIN" "$DEV"; do
  cp /tmp/server-background.png "$V/plugins/RarUtils/backgrounds/server-background.png"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils/backgrounds/server-background.png"
  ls -la "$V/plugins/RarUtils/backgrounds/server-background.png"
done
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
echo "restarted"

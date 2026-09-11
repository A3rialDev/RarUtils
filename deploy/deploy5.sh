set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
for V in "$MAIN" "$DEV"; do
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  PW="$V/config/paper-world-defaults.yml"
  if [ -f "$PW" ]; then
    python3 - "$PW" <<'PYEOF'
import sys, re
path = sys.argv[1]
with open(path) as f:
    text = f.read()
if 'chunk-loading-basic' in text:
    block = re.search(r'chunk-loading-basic:\n((?:  .+\n)+)', text)
    if block:
        new = re.sub(r'(player-max-chunk-(?:send|load|generate)-rate:) [^\n]+', r'\1 -1.0', block.group(0))
        text = text.replace(block.group(0), new)
else:
    text += ('\nchunk-loading-basic:\n'
             '  player-max-chunk-generate-rate: -1.0\n'
             '  player-max-chunk-load-rate: -1.0\n'
             '  player-max-chunk-send-rate: -1.0\n')
with open(path, 'w') as f:
    f.write(text)
print('chunk rates set in', path)
PYEOF
  fi
done
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
echo restarted

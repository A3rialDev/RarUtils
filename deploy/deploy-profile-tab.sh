#!/bin/bash
set -e
SRC=/home/ubuntu/branding-deploy
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
STAMP=$(date +%Y%m%d-%H%M%S)
for V in "$MAIN" "$DEV"; do
  echo "=== deploying to $V ==="
  cp "$V/plugins/RarUtils.jar" "$V/plugins/RarUtils.jar.bak-$STAMP" 2>/dev/null || true
  cp "$SRC/RarUtils.jar" "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  for f in tab.yml stats.yml commandblocker.yml rarsmp-menu.yml guide.yml; do
    case "$f" in
      tab.yml) DEST="$V/plugins/RarUtils/utils/player/$f" ;;
      stats.yml) DEST="$V/plugins/RarUtils/utils/gameplay/$f" ;;
      commandblocker.yml) DEST="$V/plugins/RarUtils/utils/commands/$f" ;;
      rarsmp-menu.yml|guide.yml) DEST="$V/plugins/RarUtils/utils/guis/$f" ;;
    esac
    if [ -f "$DEST" ]; then
      cp "$DEST" "$DEST.bak-$STAMP"
    fi
    cp "$SRC/$f" "$DEST"
    chown pterodactyl:pterodactyl "$DEST"
    echo "  updated $DEST"
  done
done
echo "=== restarting servers ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd'
echo "=== done ==="

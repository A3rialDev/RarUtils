set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
for V in "$MAIN" "$DEV"; do
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  RTP="$V/plugins/RarUtils/utils/gameplay/rtp.yml"
  if [ -f "$RTP" ]; then
    sed -i '/^  fillers:/,/^    name:/{s/enabled: false/enabled: true/;s/GRAY_STAINED_GLASS_PANE/BLACK_STAINED_GLASS_PANE/}' "$RTP"
    grep -A3 '^  fillers:' "$RTP"
  fi
done
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
echo restarted

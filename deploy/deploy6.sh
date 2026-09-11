set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
for V in "$MAIN" "$DEV"; do
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/RarUtils.jar"
  RTP="$V/plugins/RarUtils/utils/gameplay/rtp.yml"
  sed -i 's/^  countdown: [0-9].*/  countdown: 2/' "$RTP"
  grep -n '^  countdown:' "$RTP"
done
echo "=== velocity compression ==="
sed -i 's/^compression-level = .*/compression-level = 1/' "$PROXY/velocity.toml"
grep compression "$PROXY/velocity.toml"
docker restart -t 60 d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
echo restarted

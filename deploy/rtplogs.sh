MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
for V in "$MAIN" "$DEV"; do
  echo "===== $V ====="
  grep -E "Cross-server RTP|joined the game|logged in with" "$V/logs/latest.log" | tail -25
  echo ""
done

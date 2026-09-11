MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
for V in "$MAIN" "$DEV"; do
  echo "===== $V ====="
  grep -E "Done \(|RarUtils|Feather|ERROR|SEVERE" "$V/logs/latest.log" 2>/dev/null | tail -30
  echo ""
done
docker ps --format '{{.Names}} {{.Status}}' | grep -E '52c5e00c|5eabaffd'

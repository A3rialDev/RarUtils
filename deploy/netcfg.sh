MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
for V in "$MAIN" "$DEV"; do
  echo "===== $V ====="
  grep -E "network-compression-threshold|view-distance|simulation-distance" "$V/server.properties"
  grep -A3 "compression" "$V/config/paper-global.yml" 2>/dev/null | head -10
  grep -E "max-chunk-send-rate|delay-chunk-unloads" "$V/config/paper-world-defaults.yml" 2>/dev/null
  echo ""
done
echo "===== velocity compression ====="
grep -E "compression" "$PROXY/velocity.toml"

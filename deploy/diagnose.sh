MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
echo "===== MAIN recent joins/rtp ====="
grep -E "Cross-server RTP|logged in with|joined the game" "$MAIN/logs/latest.log" | tail -20
echo ""
echo "===== DEV recent joins/rtp ====="
grep -E "Cross-server RTP|logged in with|joined the game" "$DEV/logs/latest.log" | tail -12
echo ""
echo "===== SpawnPlugin files on MAIN ====="
ls -la "$MAIN/plugins/SpawnPlugin" 2>/dev/null
for f in "$MAIN/plugins/SpawnPlugin"/*.yml; do echo "--- $f"; cat "$f"; done 2>/dev/null
echo ""
echo "===== Essentials spawn-on-join MAIN ====="
grep -E "spawn-on-join|spawn-join-listener" "$MAIN/plugins/Essentials/config.yml" 2>/dev/null

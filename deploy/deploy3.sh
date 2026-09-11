set -e
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b

echo "=== disable SpawnPlugin on MAIN ==="
mkdir -p "$MAIN/plugins/_disabled"
if [ -f "$MAIN/plugins/SpawnPlugin-1.0.0.jar" ]; then
  mv "$MAIN/plugins/SpawnPlugin-1.0.0.jar" "$MAIN/plugins/_disabled/SpawnPlugin-1.0.0.jar"
fi
ls "$MAIN/plugins/_disabled"

echo "=== copy PlaceholderAPI to DEV ==="
PAPI=$(ls "$MAIN/plugins" | grep -i '^PlaceholderAPI.*\.jar$' | head -1)
echo "PAPI=$PAPI"
if [ -n "$PAPI" ] && [ ! -f "$DEV/plugins/$PAPI" ]; then
  cp "$MAIN/plugins/$PAPI" "$DEV/plugins/$PAPI"
  chown pterodactyl:pterodactyl "$DEV/plugins/$PAPI"
fi

echo "=== install FreedomChat on both ==="
for V in "$MAIN" "$DEV"; do
  cp /tmp/FreedomChat.jar "$V/plugins/FreedomChat.jar"
  cp /tmp/RarUtils.jar "$V/plugins/RarUtils.jar"
  chown pterodactyl:pterodactyl "$V/plugins/FreedomChat.jar" "$V/plugins/RarUtils.jar"
done

echo "=== restart both ==="
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
docker restart -t 90 5eabaffd-94a2-4cf2-96c5-65ecba392d2b
echo "restarted"

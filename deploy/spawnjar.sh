MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
ls -la "$MAIN/plugins" | grep -i spawn
JAR=$(ls "$MAIN/plugins" | grep -i '^spawn.*\.jar$' | head -1)
echo "JAR=$JAR"
cd /tmp && rm -rf spawnjar && mkdir spawnjar && cd spawnjar
cp "$MAIN/plugins/$JAR" .
unzip -o -q "$JAR" || { echo "unzip missing, trying jar"; }
echo "--- plugin.yml ---"
cat plugin.yml 2>/dev/null
echo "--- classes ---"
find . -name '*.class' | head -20
echo "--- strings mentioning events/teleport ---"
strings $(find . -name '*.class') 2>/dev/null | grep -iE "PlayerJoin|SpawnLocation|teleport|spawn-on|wait-seconds|hold" | sort -u | head -30

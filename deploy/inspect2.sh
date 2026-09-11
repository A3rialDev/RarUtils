MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
echo "===== MAIN rtp.yml regions ====="
sed -n '/regions:/,/nether:/p' $MAIN/plugins/RarUtils/utils/gameplay/rtp.yml | grep -E "^ {10}[a-z]|slot:|target:|proxy:|world:|type:"
echo "===== MAIN feather dir ====="
ls -la $MAIN/plugins/RarUtils/backgrounds 2>/dev/null
echo "===== MAIN jar ====="
ls -la $MAIN/plugins/RarUtils.jar
echo "===== countdown settings both ====="
grep -E "countdown:|preload-radius|prepare-timeout" $MAIN/plugins/RarUtils/utils/gameplay/rtp.yml
echo "===== docker ====="
docker ps --format '{{.Names}}'

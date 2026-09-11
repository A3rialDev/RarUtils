MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
echo "===== secure profile / key auth ====="
grep enforce-secure-profile "$MAIN/server.properties" "$DEV/server.properties"
grep -E "force-key-authentication" "$PROXY/velocity.toml"
echo "===== nametag defaults MAIN config.yml ====="
sed -n '/^defaults:/,/^[a-z-]*:/p' "$MAIN/plugins/RarUtils/config.yml" | head -40
echo "===== nametag defaults DEV config.yml ====="
sed -n '/^defaults:/,/^[a-z-]*:/p' "$DEV/plugins/RarUtils/config.yml" | head -40
echo "===== player_name occurrences in RarUtils configs (DEV) ====="
grep -rn "player_name" "$DEV/plugins/RarUtils" --include=*.yml | head -10
echo "===== player_name occurrences in RarUtils configs (MAIN) ====="
grep -rn "player_name" "$MAIN/plugins/RarUtils" --include=*.yml | head -10

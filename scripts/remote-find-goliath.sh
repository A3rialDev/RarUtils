#!/bin/bash
echo "=== Searching for goliath / rarsmp names ==="
grep -ril "goliath\|rarsmp\|Rarsmp" /var/lib/pterodactyl/volumes/*/server.properties /var/lib/pterodactyl/volumes/*/plugins/RarUtils/config.yml 2>/dev/null | while read -r f; do echo "$f"; done

echo ""
echo "=== Plugin folders with RarUtils ==="
for d in /var/lib/pterodactyl/volumes/*/plugins/RarUtils; do
  if [ -d "$d" ]; then
    id=$(echo "$d" | cut -d/ -f5)
    echo "UUID: $id"
    grep -E "voice-moderation|server-name|goliath" "$d/config.yml" 2>/dev/null | head -5
    ls -la "/var/lib/pterodactyl/volumes/$id/plugins/" | grep -iE "rar|voice"
  fi
done

echo ""
echo "=== Wings DB server names (strings) ==="
strings /var/lib/pterodactyl/wings.db 2>/dev/null | grep -iE "goliath|rarsmp" | sort -u | head -30

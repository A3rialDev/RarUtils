#!/bin/bash
for d in /var/lib/pterodactyl/volumes/*/; do
  if [ -d "$d/plugins" ] || [ -f "$d/server.properties" ]; then
    echo "== $d"
    grep -m1 motd "$d/server.properties" 2>/dev/null
    ls "$d/plugins" 2>/dev/null | grep -i -E 'rarutils|feather'
    if [ -f "$d/plugins/RarUtils/database.yml" ]; then
      grep -E 'server-name' "$d/plugins/RarUtils/database.yml"
    fi
    echo ""
  fi
done
echo "=== velocity/proxy configs ==="
find /var/lib/pterodactyl/volumes -maxdepth 2 -name 'velocity.toml' 2>/dev/null

#!/bin/bash
set -e
LOBBY=/var/lib/pterodactyl/volumes/fee65200-9be5-49a3-ae0c-40841a9ed2d5
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
STAMP=$(date +%Y%m%d-%H%M%S)

NETWORK_HEADER='trusted-ip-hours: 24

storage:
  type: mysql

mysql:
  host: 172.18.0.1
  port: 3306
  database: s2_balls
  username: u2_znRrvr3bTf
  password: '"'"'UUjxa.hwAuEq=WkvZcoa1st4'"'"'
  pool-size: 10
  worker-threads: 4
  table-prefix: a3auth_

redis:
  enabled: true
  host: 172.18.0.1
  port: 6379
  password: '"'"''"'"'
  database: 0
  ssl: false
  pool-size: 8
  worker-threads: 4
  timeout-ms: 3000
  key-prefix: "a3auth:"
  require-same-ip: true

'

for V in "$LOBBY" "$MAIN" "$DEV"; do
  CFG="$V/plugins/A3Auth/config.yml"
  echo "=== Patch $CFG ==="
  cp "$CFG" "$CFG.bak-network-$STAMP"
  if ! grep -q '^storage:' "$CFG"; then
    printf '%s' "$NETWORK_HEADER" | cat - "$CFG" > "$CFG.new"
    mv "$CFG.new" "$CFG"
  else
    sed -i 's/^\([[:space:]]*\)type:[[:space:]]*yaml[[:space:]]*$/\1type: mysql/' "$CFG"
    sed -i 's/^\([[:space:]]*\)host:[[:space:]]*127\.0\.0\.1[[:space:]]*$/\1host: 172.18.0.1/g' "$CFG"
    sed -i 's/^\([[:space:]]*\)database:[[:space:]]*a3auth[[:space:]]*$/\1database: s2_balls/' "$CFG"
    sed -i 's/^\([[:space:]]*\)username:[[:space:]]*root[[:space:]]*$/\1username: u2_znRrvr3bTf/' "$CFG"
    sed -i "s/^\([[:space:]]*\)password:.*$/\1password: 'UUjxa.hwAuEq=WkvZcoa1st4'/" "$CFG"
  fi
  chown pterodactyl:pterodactyl "$CFG"
  if ! grep -q '^network:' "$CFG"; then
    sed -i '/^storage:/i network:\n  server-id: '"'"''"'"'\n  auth-server: lobby\n  auth-servers:\n    - lobby\n' "$CFG"
  fi
  case "$V" in
    "$LOBBY") sed -i 's/^  server-id:.*/  server-id: lobby/' "$CFG" 2>/dev/null || true ;;
    "$MAIN") sed -i 's/^  server-id:.*/  server-id: rarsmp/' "$CFG" 2>/dev/null || true ;;
    "$DEV") sed -i 's/^  server-id:.*/  server-id: dev/' "$CFG" 2>/dev/null || true ;;
  esac
  grep -E 'type:|host:|database:|auth-server:|server-id:' "$CFG" | head -8
done

echo "=== done ==="

#!/bin/bash
set -e
SRC=/home/ubuntu/branding-deploy
MAIN=/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
DEV=/var/lib/pterodactyl/volumes/5eabaffd-94a2-4cf2-96c5-65ecba392d2b
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
for V in "$MAIN" "$DEV"; do
  for f in security.yml vulcan-integration.yml hackclient.yml; do
    cp "$SRC/$f" "$V/plugins/RarUtils/utils/gameplay/$f"
    chown pterodactyl:pterodactyl "$V/plugins/RarUtils/utils/gameplay/$f"
    ls -la "$V/plugins/RarUtils/utils/gameplay/$f"
  done
done
cp "$SRC/rargate-config.yml" "$PROXY/plugins/rargate/config.yml"
chown pterodactyl:pterodactyl "$PROXY/plugins/rargate/config.yml"
docker restart -t 90 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
echo done

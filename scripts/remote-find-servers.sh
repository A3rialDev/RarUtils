#!/bin/bash
for f in /var/lib/pterodactyl/volumes/*/server.properties; do
  dir=$(dirname "$f")
  id=$(basename "$dir")
  motd=$(grep '^motd=' "$f" 2>/dev/null || echo 'motd=?')
  has_rar=$(test -f "$dir/RarUtils.jar" || test -f "$dir/plugins/RarUtils.jar" && echo yes || echo no)
  has_vc=$(ls "$dir"/voicechat*.jar "$dir"/plugins/voicechat*.jar 2>/dev/null | head -1)
  echo "$id | $motd | RarUtils=$has_rar | voicechat=$has_vc"
done

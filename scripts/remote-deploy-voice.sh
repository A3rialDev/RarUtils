#!/bin/bash
set -euo pipefail

GOLIATH="/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed"
RARUTILS="$GOLIATH/plugins/RarUtils"
STT_DIR="/opt/rarutils-voice-stt"
DOCKER_GW="172.18.0.1"

echo "=== RarUtils voice moderation setup (goliath-rarsmp) ==="

# 1) Backup + deploy plugin JAR
if [ -f "$GOLIATH/plugins/RarUtils.jar" ]; then
  cp "$GOLIATH/plugins/RarUtils.jar" "$GOLIATH/plugins/RarUtils.jar.bak-$(date +%Y%m%d-%H%M%S)"
fi
cp /tmp/RarUtils.jar "$GOLIATH/plugins/RarUtils.jar"
chown pterodactyl:pterodactyl "$GOLIATH/plugins/RarUtils.jar"
echo "Deployed RarUtils.jar"

# 2) Enable voice-moderation feature in config.yml
if ! grep -q 'voice-moderation:' "$RARUTILS/config.yml" 2>/dev/null; then
  sed -i '/^  ping: true/a\  voice-moderation: true' "$RARUTILS/config.yml"
  echo "Added voice-moderation: true to config.yml"
else
  sed -i 's/^[[:space:]]*voice-moderation:.*$/  voice-moderation: true/' "$RARUTILS/config.yml"
  echo "Updated voice-moderation in config.yml"
fi

# 3) Deploy voice-moderation.yml (point STT at docker host gateway)
mkdir -p "$RARUTILS/utils/gameplay"
cp /tmp/voice-moderation.yml "$RARUTILS/utils/gameplay/voice-moderation.yml"
sed -i "s|http://127.0.0.1:8765/analyze|http://${DOCKER_GW}:8765/analyze|" "$RARUTILS/utils/gameplay/voice-moderation.yml"
chown -R pterodactyl:pterodactyl "$RARUTILS/utils/gameplay/voice-moderation.yml"
echo "Deployed voice-moderation.yml (STT URL: http://${DOCKER_GW}:8765/analyze)"

# 4) Install local STT server (faster-whisper)
mkdir -p "$STT_DIR"
cp /tmp/voice-stt-server.py "$STT_DIR/voice-stt-server.py"
chmod +x "$STT_DIR/voice-stt-server.py"

if [ ! -d "$STT_DIR/venv" ]; then
  python3 -m venv "$STT_DIR/venv"
fi
"$STT_DIR/venv/bin/pip" install -q --upgrade pip
"$STT_DIR/venv/bin/pip" install -q faster-whisper
echo "Installed faster-whisper in $STT_DIR/venv"

# 5) systemd service
cat > /etc/systemd/system/rarutils-voice-stt.service << EOF
[Unit]
Description=RarUtils Voice STT (faster-whisper) for goliath-rarsmp
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
User=root
WorkingDirectory=${STT_DIR}
Environment=RARUTILS_VOICE_HOST=0.0.0.0
Environment=RARUTILS_VOICE_PORT=8765
Environment=RARUTILS_WHISPER_MODEL=Systran/faster-whisper-small.en
Environment=RARUTILS_WHISPER_DEVICE=cpu
Environment=RARUTILS_WHISPER_COMPUTE=int8
ExecStart=${STT_DIR}/venv/bin/python ${STT_DIR}/voice-stt-server.py
Restart=always
RestartSec=10

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable rarutils-voice-stt
systemctl restart rarutils-voice-stt
sleep 2
systemctl is-active rarutils-voice-stt
curl -sf "http://127.0.0.1:8765/health" && echo " STT health OK" || echo " STT health check failed (may still be loading model)"

# 6) Allow Pterodactyl Docker containers to reach host STT (UFW blocks this by default)
if command -v ufw >/dev/null 2>&1 && ufw status | grep -q "Status: active"; then
  ufw allow from 172.18.0.0/16 to any port 8765 proto tcp comment 'RarUtils voice STT from Pterodactyl' >/dev/null 2>&1 || true
fi
if ip link show pterodactyl0 >/dev/null 2>&1; then
  iptables -C INPUT -i pterodactyl0 -p tcp --dport 8765 -j ACCEPT 2>/dev/null \
    || iptables -I INPUT -i pterodactyl0 -p tcp --dport 8765 -j ACCEPT
fi
docker exec 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed sh -c \
  'curl -sf --connect-timeout 3 http://'"${DOCKER_GW}"':8765/health >/dev/null' \
  && echo "Container -> STT connectivity OK" \
  || echo "WARNING: MC container still cannot reach STT at ${DOCKER_GW}:8765"

echo ""
echo "=== Done. Restarting goliath-rarsmp Minecraft container ==="
docker restart 52c5e00c-deb8-4b7d-a1d1-214c960fa1ed
echo "Container restarted. Voice moderation is ONLY on goliath-rarsmp (52c5e00c / port 25565)."

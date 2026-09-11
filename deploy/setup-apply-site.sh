#!/bin/bash
set -e
APP_DIR=/home/ubuntu/rarsmp-apply
cd "$APP_DIR"

if ! command -v node >/dev/null 2>&1; then
  echo "Node.js not found — installing..."
  curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash -
  sudo apt-get install -y nodejs
fi

if [ ! -f site-config.json ]; then
  echo '{"botUrl":"","secret":""}' > site-config.json
fi

if command -v pm2 >/dev/null 2>&1; then
  pm2 delete rarsmp-apply 2>/dev/null || true
  pm2 start server.js --name rarsmp-apply --cwd "$APP_DIR"
  pm2 save
else
  sudo npm install -g pm2
  pm2 start server.js --name rarsmp-apply --cwd "$APP_DIR"
  pm2 save
fi

pm2 status rarsmp-apply
ss -tlnp | grep ':3000' || true
echo "Apply site running on port 3000"

#!/usr/bin/env bash
# Start the Paper 1.21.11 RarUtils test server.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SERVER_DIR="$ROOT/paper"
VERSION="1.21.11"

if [[ ! -f "$SERVER_DIR/paper.jar" ]]; then
  echo "Paper jar not found. Running setup first..."
  "$ROOT/setup.sh"
fi

# Refresh plugin jar on each start so you always test latest build
PROJECT="$(cd "$ROOT/.." && pwd)"
if [[ -f "$PROJECT/build/libs/RarUtils.jar" ]]; then
  cp "$PROJECT/build/libs/RarUtils.jar" "$SERVER_DIR/plugins/RarUtils.jar"
else
  echo "Building RarUtils..."
  (cd "$PROJECT" && ./gradlew shadowJar -q)
  cp "$PROJECT/build/libs/RarUtils.jar" "$SERVER_DIR/plugins/RarUtils.jar"
fi

cd "$SERVER_DIR"
echo "Starting Paper $VERSION test server..."
echo "  Directory: $SERVER_DIR"
echo "  Connect:   localhost:25565 (online-mode=false)"
echo "  Stop:      type 'stop' in this terminal"
echo ""
exec java -Xms1G -Xmx2G -jar paper.jar --nogui

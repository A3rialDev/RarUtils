#!/usr/bin/env bash
# Send 'stop' to the running Paper server (if started via start.sh in another terminal, use that instead).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SERVER_DIR="$ROOT/paper"

if [[ ! -d "$SERVER_DIR" ]]; then
  echo "No server directory found."
  exit 1
fi

PID=$(pgrep -f "java.*${SERVER_DIR}/paper.jar" || pgrep -f "java.*-jar paper.jar" | head -1 || true)
if [[ -z "$PID" ]]; then
  echo "No running Paper server found for this test setup."
  exit 0
fi

echo "Stopping Paper server (pid $PID)..."
kill -TERM "$PID" 2>/dev/null || true
for i in $(seq 1 30); do
  if ! kill -0 "$PID" 2>/dev/null; then
    echo "Server stopped."
    exit 0
  fi
  sleep 1
done
echo "Server did not stop in time. You may need to kill pid $PID manually."
exit 1

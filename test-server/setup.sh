#!/usr/bin/env bash
# One-time setup: download Paper 1.21.11, build RarUtils, prepare server files.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
PROJECT="$(cd "$ROOT/.." && pwd)"
SERVER_DIR="$ROOT/paper"
VERSION="1.21.11"
BUILD="${PAPER_BUILD:-latest}"

echo "==> RarUtils test server setup (Paper $VERSION)"

mkdir -p "$SERVER_DIR/plugins"

if [[ ! -f "$SERVER_DIR/paper.jar" ]]; then
  echo "==> Downloading Paper $VERSION..."
  MANIFEST=$(curl -fsSL "https://api.papermc.io/v2/projects/paper/versions/$VERSION/builds")
  if [[ "$BUILD" == "latest" ]]; then
    BUILD=$(echo "$MANIFEST" | python -c 'import json,sys; print(json.load(sys.stdin)["builds"][-1]["build"])')
  fi
  META=$(curl -fsSL "https://api.papermc.io/v2/projects/paper/versions/$VERSION/builds/$BUILD")
  JAR_NAME=$(echo "$META" | python -c 'import json,sys; print(json.load(sys.stdin)["downloads"]["application"]["name"])')
  DOWNLOAD="https://api.papermc.io/v2/projects/paper/versions/$VERSION/builds/$BUILD/downloads/$JAR_NAME"
  curl -fsSL "$DOWNLOAD" -o "$SERVER_DIR/paper.jar"
  echo "    Downloaded paper-$VERSION-$BUILD.jar"
else
  echo "==> Paper jar already present, skipping download"
fi

echo "==> Building RarUtils..."
(cd "$PROJECT" && ./gradlew shadowJar -q)
cp "$PROJECT/build/libs/RarUtils.jar" "$SERVER_DIR/plugins/RarUtils.jar"
echo "    Copied RarUtils.jar"

if [[ ! -f "$SERVER_DIR/eula.txt" ]]; then
  echo "eula=true" > "$SERVER_DIR/eula.txt"
  echo "==> Accepted EULA"
fi

if [[ ! -f "$SERVER_DIR/server.properties" ]]; then
  cat > "$SERVER_DIR/server.properties" <<'EOF'
motd=RarUtils Test Server (1.21.11)
gamemode=creative
difficulty=peaceful
max-players=20
online-mode=false
spawn-protection=0
view-distance=10
simulation-distance=10
level-name=world
enable-command-block=true
EOF
  echo "==> Wrote server.properties"
fi

if [[ ! -f "$SERVER_DIR/ops.json" ]]; then
  cat > "$SERVER_DIR/ops.json" <<'EOF'
[
  {
    "uuid": "00000000-0000-0000-0000-000000000001",
    "name": "TestAdmin",
    "level": 4,
    "bypassesPlayerLimit": true
  }
]
EOF
  echo "==> Wrote ops.json (op yourself after first join with /op <name>)"
fi

echo ""
echo "Setup complete."
echo "  Server dir : $SERVER_DIR"
echo "  Paper      : $VERSION (build $BUILD)"
echo "  Plugin     : $SERVER_DIR/plugins/RarUtils.jar"
echo ""
echo "Start with:  ./start.sh"
echo "Or from project root:  test-server/start.sh"

#!/bin/bash
set -e
cd /tmp
rm -rf feather-api-build
git clone --depth 1 --branch v0.0.5 https://github.com/FeatherMC/feather-server-api.git feather-api-build
cd feather-api-build
python3 - <<'PY'
from pathlib import Path
settings = Path("settings.gradle.kts")
text = settings.read_text()
text = text.replace('//"velocity"', '"velocity"')
settings.write_text(text)
vel = Path("velocity/build.gradle.kts")
text = vel.read_text()
text = text.replace("velocity-api:1.1.5", "velocity-api:3.4.0-SNAPSHOT")
text = text.replace(
    "https://repo.velocitypowered.com/snapshots/",
    "https://repo.papermc.io/repository/maven-public/",
)
vel.write_text(text)
PY
./gradlew :velocity:jar --no-daemon
find velocity/build/libs -name '*.jar' -type f

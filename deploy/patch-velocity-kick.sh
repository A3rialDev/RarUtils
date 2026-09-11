#!/bin/bash
set -e
PROXY=/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9
CFG="$PROXY/velocity.toml"
STAMP=$(date +%Y%m%d-%H%M%S)

cp "$CFG" "$CFG.bak-$STAMP"

python3 <<'PY'
from pathlib import Path
import re

cfg = Path("/var/lib/pterodactyl/volumes/d4bfa898-037c-4c2f-9e1c-0fa4e52771c9/velocity.toml")
text = cfg.read_text()

# Login goes to rarsmp only — lobby is NOT a kick/login fallback
text = re.sub(
    r'try = \[\s*"rarsmp",\s*"lobby"\s*\]',
    'try = [\n    "rarsmp"\n]',
    text,
    count=1,
)

text = text.replace(
    "failover-on-unexpected-server-disconnect = true",
    "failover-on-unexpected-server-disconnect = false",
)

cfg.write_text(text)
print("Patched velocity.toml: try=[rarsmp], failover=false")
PY

grep -A3 '^try' "$CFG"
grep 'failover-on-unexpected-server-disconnect' "$CFG"

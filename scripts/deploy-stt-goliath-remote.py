#!/usr/bin/env python3
from pathlib import Path

index = Path("/var/lib/pterodactyl/volumes/bf03d262-b2f1-4a12-8b6c-756d9d1bd279/index.js")
patch = Path("/tmp/goliath-internal-routes.js")
text = index.read_text()
if "/internal/punishment" in text:
    print("punishment route already present")
else:
    marker = "app.post('/internal/replay'"
    if marker not in text:
        raise SystemExit("marker not found")
    insert = patch.read_text()
    text = text.replace(marker, insert + "\n" + marker, 1)
    index.write_text(text)
    print("inserted punishment + chat-violation routes")

vm = Path("/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed/plugins/RarUtils/utils/gameplay/voice-moderation.yml")
gy = Path("/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed/plugins/RarUtils/utils/goliath/goliath.yml")
vt = vm.read_text()
gt = gy.read_text()
vt2 = vt.replace("http://127.0.0.1:8765/analyze", "http://172.18.0.1:8765/analyze")
gt2 = gt.replace("http://127.0.0.1:8001", "http://172.18.0.1:8001")
if vt2 != vt:
    vm.write_text(vt2)
    print("updated voice-moderation external url")
else:
    print("voice-moderation url unchanged")
if gt2 != gt:
    gy.write_text(gt2)
    print("updated goliath webhook base-url")
else:
    print("goliath base-url unchanged")

#!/usr/bin/env python3
from pathlib import Path

vm = Path("/var/lib/pterodactyl/volumes/52c5e00c-deb8-4b7d-a1d1-214c960fa1ed/plugins/RarUtils/utils/gameplay/voice-moderation.yml")
vt = vm.read_text()
vt2 = vt.replace("http://127.0.0.1:8765/analyze", "http://172.18.0.1:8765/analyze")
if vt2 == vt:
    print("STT url already correct")
else:
    vm.write_text(vt2)
    print("fixed STT url to http://172.18.0.1:8765/analyze")

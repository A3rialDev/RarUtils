#!/usr/bin/env python3
from pathlib import Path

p = Path("/var/lib/pterodactyl/volumes/fa04fb1f-ae1f-4b7b-b090-1fd71bca50e5/index.py")
text = p.read_text()
old = (
    '    @bot.hybrid_command(name="setingamelogs", description="Set the in-game-logs channel for ban/replay notifications")\n'
    '    @commands.has_permissions(administrator=True)\n'
    '    async def setingamelogs_cmd'
)
new = (
    '    @bot.hybrid_command(name="setingamelogs", description="Set the in-game-logs channel for ban/replay notifications")\n'
    '    async def setingamelogs_cmd'
)
if old not in text:
    if '@commands.has_permissions(administrator=True)' not in text.split('setingamelogs')[1].split('async def')[0]:
        print("already patched")
    else:
        raise SystemExit("pattern not found")
else:
    p.write_text(text.replace(old, new, 1))
    print("removed administrator permission from setingamelogs")

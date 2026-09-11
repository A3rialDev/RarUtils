#!/usr/bin/env python3
"""Replace Goliath punishment/chat embed routes with clean versions."""
from pathlib import Path

GOLIATH = Path("/var/lib/pterodactyl/volumes/bf03d262-b2f1-4a12-8b6c-756d9d1bd279/index.js")
ROUTES = Path("/tmp/goliath-internal-routes.js")
VOICE = Path("/tmp/goliath-voice-punishment-route.js")

START_MARKERS = [
    "function discordEmoji(name, fallback) {",
    "const PUNISHMENT_META = {",
]
END = "app.post('/internal/replay'"
VOICE_START = "app.post('/internal/voice-punishment'"
VOICE_END = "app.post('/api/generate-token'"


def find_start(text):
    for marker in START_MARKERS:
        i = text.find(marker)
        if i >= 0:
            return i
    return -1


def replace_block(text, end, replacement, label):
    i = find_start(text)
    j = text.find(end)
    if i < 0 or j < 0 or j <= i:
        raise SystemExit(f"Could not locate {label} block (start={i}, end={j})")
    return text[:i] + replacement.strip() + "\n\n" + text[j:]


def replace_voice_block(text, replacement):
    i = text.find(VOICE_START)
    j = text.find(VOICE_END)
    if i < 0:
        print("voice-punishment route not found — skipping voice patch")
        return text
    if j < 0 or j <= i:
        raise SystemExit(f"Could not locate voice block (start={i}, end={j})")
    return text[:i] + replacement.strip() + "\n\n" + text[j:]


def main():
    text = GOLIATH.read_text(encoding="utf-8")
    routes = ROUTES.read_text(encoding="utf-8")
    text = replace_block(text, END, routes, "punishment/chat")
    if VOICE.exists():
        voice = VOICE.read_text(encoding="utf-8")
        text = replace_voice_block(text, voice)
    backup = GOLIATH.with_suffix(".js.bak-embeds")
    backup.write_text(GOLIATH.read_text(encoding="utf-8"), encoding="utf-8")
    GOLIATH.write_text(text, encoding="utf-8")
    print("patched", GOLIATH)
    print("backup", backup)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Recover latest MarsClient source from agent transcript."""
import json
import re
from pathlib import Path

TRANSCRIPT = Path(
    r"C:\Users\Sigma\.cursor\projects\c-Users-Sigma-Downloads-RarUtils-main"
    r"\agent-transcripts\0650f862-7833-42f4-809d-c6328672a6f2"
    r"\0650f862-7833-42f4-809d-c6328672a6f2.jsonl"
)
OUT = Path(r"C:\Users\Sigma\Downloads\CheatCLientrarsmp-MarsClient-MadebyMars-MadeByHim.py")
TARGET = "CheatCLientrarsmp-MarsClient-MadebyMars-MadeByHim.py"

content = None
for line in TRANSCRIPT.read_text(encoding="utf-8", errors="ignore").splitlines():
    try:
        obj = json.loads(line)
    except json.JSONDecodeError:
        continue
    if obj.get("role") != "assistant":
        continue
    msg = obj.get("message", {})
    for part in msg.get("content", []):
        if part.get("type") != "tool_use":
            continue
        name = part.get("name")
        inp = part.get("input", {})
        path = inp.get("path", "")
        if TARGET not in path.replace("/", "\\"):
            continue
        if name == "Write" and inp.get("contents"):
            content = inp["contents"]
        elif name == "StrReplace" and content is not None:
            old = inp.get("old_string")
            new = inp.get("new_string")
            if old and new and old in content:
                content = content.replace(old, new, 1)

if not content:
    raise SystemExit("Could not recover source from transcript")

OUT.write_text(content, encoding="utf-8", newline="\n")
print(f"Recovered {len(content)} chars -> {OUT}")

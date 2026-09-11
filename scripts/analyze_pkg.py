import ast
from os.path import exists, getsize
from pathlib import Path

atoc = Path(r"C:\Users\Sigma\Downloads\RarUtils-main\build\MarsClient-FN\Analysis-00.toc")
sizes = []
for line in atoc.read_text(encoding="utf-8", errors="ignore").splitlines():
    if not line.startswith("("):
        continue
    try:
        t = ast.literal_eval(line.rstrip(","))
    except (SyntaxError, ValueError):
        continue
    if len(t) >= 3 and t[2] in ("BINARY", "DATA", "EXTENSION") and exists(t[1]):
        sizes.append((getsize(t[1]), t[1], t[2]))

for sz, p, kind in sorted(sizes, reverse=True)[:30]:
    print(f"{sz/1024/1024:6.2f} MB  [{kind:9}]  {p}")
print(f"\nTOTAL: {sum(s for s, _, _ in sizes)/1024/1024:.2f} MB")

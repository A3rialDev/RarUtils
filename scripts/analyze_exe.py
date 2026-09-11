import subprocess
import re
from collections import defaultdict

out = subprocess.check_output(
    ["python", "-m", "PyInstaller.utils.cliutils.archive_viewer", r"C:\Users\Sigma\Downloads\MarsClient-FN.exe", "--list"],
    text=True,
    errors="ignore",
)
rows = []
for line in out.splitlines():
    m = re.match(r"\s*(\d+),\s*(\d+),\s*(\d+),\s*\d+,\s*'(\w+)',\s*'(.+)'", line)
    if m:
        pos, clen, ulen, typ, name = m.groups()
        rows.append((int(clen), int(ulen), typ, name))

print(f"Total compressed: {sum(r[0] for r in rows)/1024/1024:.2f} MB")
print(f"Total uncompressed: {sum(r[1] for r in rows)/1024/1024:.2f} MB\n")

groups = defaultdict(lambda: [0, 0])
for clen, ulen, typ, name in rows:
    if "encoding" in name and "_tcl_data" in name:
        key = "tcl encodings"
    elif "tzdata" in name and "_tcl_data" in name:
        key = "tcl tzdata"
    elif name.startswith("_tcl_data"):
        key = "tcl other"
    elif name.startswith("_tk_data"):
        key = "tk data"
    elif name.endswith(".dll") or name.endswith(".pyd"):
        key = "binaries"
    elif typ == "s":
        key = "scripts"
    elif typ == "m":
        key = "modules"
    else:
        key = "other"
    groups[key][0] += clen
    groups[key][1] += ulen

for k, (c, u) in sorted(groups.items(), key=lambda x: -x[1][0]):
    print(f"{c/1024/1024:6.2f} MB compressed / {u/1024/1024:6.2f} MB raw  —  {k}")

enc = [(c, u, n) for c, u, _, n in rows if "encoding" in n and "_tcl_data" in n]
print(f"\nEncoding files: {len(enc)}, compressed {sum(x[0] for x in enc)/1024/1024:.2f} MB")

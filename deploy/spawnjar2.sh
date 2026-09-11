cd /tmp/spawnjar
python3 - <<'PYEOF'
import zipfile, re
z = zipfile.ZipFile('SpawnPlugin-1.0.0.jar')
names = z.namelist()
print('--- entries ---')
for n in names:
    print(n)
py = [n for n in names if n.endswith('plugin.yml')]
if py:
    print('--- plugin.yml ---')
    print(z.read(py[0]).decode('utf-8', 'replace'))
print('--- interesting strings in classes ---')
pat = re.compile(rb'[ -~]{6,}')
seen = set()
for n in names:
    if n.endswith('.class'):
        for m in pat.findall(z.read(n)):
            s = m.decode()
            if re.search(r'(?i)join|spawn|teleport|hold|wait|terrain|location|event', s) and s not in seen:
                seen.add(s)
                print(n + ': ' + s)
PYEOF

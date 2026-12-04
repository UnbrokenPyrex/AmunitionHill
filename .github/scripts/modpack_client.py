"""Installs a .mrpack into a game folder the way a launcher would (client side): downloads every file whose
client env is not 'unsupported', checks SHA-1 and copies overrides/ and client-overrides/.
    python3 modpack_client.py pack.mrpack gamedir
"""
import hashlib
import json
import os
import sys
import urllib.request
import zipfile
from concurrent.futures import ThreadPoolExecutor

pack, game = sys.argv[1], sys.argv[2]
z = zipfile.ZipFile(pack)
index = json.loads(z.read('modrinth.index.json'))


def fetch(f):
    dest = os.path.join(game, f['path'])
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    for _ in range(4):
        try:
            req = urllib.request.Request(f['downloads'][0], headers={'User-Agent': 'AmunitionHill-CI'})
            data = urllib.request.urlopen(req, timeout=120).read()
            if hashlib.sha1(data).hexdigest() == f['hashes']['sha1']:
                open(dest, 'wb').write(data)
                return None
        except Exception as e:  # noqa: BLE001
            last = e
    return f['path']


wanted = [f for f in index['files'] if f.get('env', {}).get('client', 'required') != 'unsupported']
with ThreadPoolExecutor(8) as ex:
    failed = [p for p in ex.map(fetch, wanted) if p]
for name in z.namelist():
    for prefix in ('overrides/', 'client-overrides/'):
        if name.startswith(prefix) and not name.endswith('/'):
            dest = os.path.join(game, name[len(prefix):])
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            open(dest, 'wb').write(z.read(name))
print(f"installed {len(wanted) - len(failed)}/{len(wanted)} files for {index['name']} {index['versionId']}")
if failed:
    sys.exit('failed: ' + ', '.join(failed))

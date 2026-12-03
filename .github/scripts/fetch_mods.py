"""CI helper: download TaCZ, Create and Mekanism (Forge 1.20.1) from Modrinth into a mods folder."""
import json
import os
import sys
import urllib.parse
import urllib.request

HEADERS = {'User-Agent': 'UnbrokenPyrex/amunitionhill-ci (github actions)'}
OUT = sys.argv[1]

MODS = [
    # (label, candidate slugs, search text)
    ('Timeless and Classics Zero', ['timeless-and-classics-zero', 'tacz'], 'timeless and classics zero'),
    ('Create', ['create'], None),
    ('Mekanism', ['mekanism'], None),
    ('Mekanism Generators', ['mekanism-generators'], None),
]


def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as r:
        return json.load(r)


def versions(project):
    q = urllib.parse.urlencode({'loaders': '["forge"]', 'game_versions': '["1.20.1"]'})
    return get(f'https://api.modrinth.com/v2/project/{project}/version?{q}')


def search(text):
    facets = json.dumps([["categories:forge"], ["versions:1.20.1"]])
    q = urllib.parse.urlencode({'query': text, 'facets': facets, 'limit': 5})
    hits = get(f'https://api.modrinth.com/v2/search?{q}')['hits']
    return [h['project_id'] for h in hits]


failed = []
for label, slugs, text in MODS:
    found = []
    for slug in slugs:
        try:
            found = versions(slug)
        except Exception as e:  # noqa: BLE001
            print(f'  {slug}: {e}')
        if found:
            break
    if not found and text:
        for pid in search(text):
            found = versions(pid)
            if found:
                break
    if not found:
        print(f'!! could not find {label} for Forge 1.20.1')
        failed.append(label)
        continue
    releases = [v for v in found if v.get('version_type') == 'release'] or found
    v = releases[0]
    f = next((x for x in v['files'] if x.get('primary')), v['files'][0])
    path = os.path.join(OUT, f['filename'])
    with urllib.request.urlopen(urllib.request.Request(f['url'], headers=HEADERS), timeout=300) as r, open(path, 'wb') as fh:
        fh.write(r.read())
    print(f'{label}: {v["version_number"]} -> {f["filename"]}')

if failed:
    sys.exit(f'missing mods: {failed}')

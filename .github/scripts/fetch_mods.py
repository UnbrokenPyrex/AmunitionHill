"""CI helper: download the mods for the server test (Forge 1.20.1) into a mods folder.

Usage: fetch_mods.py <mods dir>
Env:   TACZ_VERSION = latest (default) | oldest (oldest release >= 1.1.4) | an exact version number
       ONLY = jei  -> just Just Enough Items (client-side extras for the client test)
"""
import json
import os
import re
import sys
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

HEADERS = {'User-Agent': 'UnbrokenPyrex/amunitionhill-ci (github actions)'}
OUT = sys.argv[1]
TACZ_VERSION = os.environ.get('TACZ_VERSION', 'latest')

# (label, candidate slugs, search text, required, maven fallback (metadata url, jar url pattern))
MODS = [
    ('Timeless and Classics Zero', ['timeless-and-classics-zero', 'tacz'], 'timeless and classics zero', True, None),
    ('Create', ['create'], None, True, None),
    ('Mekanism', ['mekanism'], None, True, None),
    ('Mekanism Generators', ['mekanism-generators'], None, True, None),
    # Dusk Legion's gate beasts are animated with GeckoLib (the pack has it for Mowzie's Mobs too)
    ('GeckoLib', ['geckolib'], None, True, None),
    ('Immersive Engineering', ['immersiveengineering', 'immersive-engineering'], None, False,
     ('https://maven.blamejared.com/blusunrize/immersiveengineering/ImmersiveEngineering/maven-metadata.xml',
      'https://maven.blamejared.com/blusunrize/immersiveengineering/ImmersiveEngineering/{v}/ImmersiveEngineering-{v}.jar')),
    ('Mantle', ['mantle'], None, False,
     ('https://dvs1.progwml6.com/files/maven/slimeknights/mantle/Mantle/maven-metadata.xml',
      'https://dvs1.progwml6.com/files/maven/slimeknights/mantle/Mantle/{v}/Mantle-{v}.jar')),
    ("Tinkers' Construct", ['tinkers-construct', 'tconstruct'], None, False,
     ('https://dvs1.progwml6.com/files/maven/slimeknights/tconstruct/TConstruct/maven-metadata.xml',
      'https://dvs1.progwml6.com/files/maven/slimeknights/tconstruct/TConstruct/{v}/TConstruct-{v}.jar')),
]

if os.environ.get('ONLY') == 'jei':
    MODS = [('Just Enough Items', ['jei'], 'just enough items', True, None)]


def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as r:
        return json.load(r)


def download(url, path):
    with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=300) as r, open(path, 'wb') as fh:
        fh.write(r.read())


def versions(project):
    q = urllib.parse.urlencode({'loaders': '["forge"]', 'game_versions': '["1.20.1"]'})
    return get(f'https://api.modrinth.com/v2/project/{project}/version?{q}')


def search(text):
    facets = json.dumps([["categories:forge"], ["versions:1.20.1"]])
    q = urllib.parse.urlencode({'query': text, 'facets': facets, 'limit': 5})
    hits = get(f'https://api.modrinth.com/v2/search?{q}')['hits']
    return [h['project_id'] for h in hits]


def semver(text):
    m = re.search(r'(\d+)\.(\d+)\.(\d+)', text or '')
    return tuple(int(x) for x in m.groups()) if m else (0, 0, 0)


def choose_tacz(found):
    releases = [v for v in found if v.get('version_type') == 'release'] or found
    if TACZ_VERSION == 'latest':
        return releases[0]
    if TACZ_VERSION == 'oldest':
        ok = [v for v in releases if semver(v['version_number']) >= (1, 1, 4)]
        return min(ok, key=lambda v: (semver(v['version_number']), v.get('date_published', '')))
    for v in found:
        if TACZ_VERSION in v['version_number']:
            return v
    sys.exit(f'TaCZ {TACZ_VERSION} not found; have {[v["version_number"] for v in found]}')


def from_maven(label, meta_url, jar_pattern):
    with urllib.request.urlopen(urllib.request.Request(meta_url, headers=HEADERS), timeout=60) as r:
        root = ET.fromstring(r.read())
    vs = [v.text for v in root.iter('version') if v.text and v.text.startswith('1.20.1-')]
    if not vs:
        raise RuntimeError('no 1.20.1 versions')
    v = vs[-1]
    path = os.path.join(OUT, jar_pattern.format(v=v).rsplit('/', 1)[1])
    download(jar_pattern.format(v=v), path)
    print(f'{label}: {v} (maven) -> {os.path.basename(path)}')


FETCHED = set()


def fetch_deps(v):
    """Required Modrinth dependencies of a chosen version (JEI now needs mezz_config, for example)."""
    for dep in v.get('dependencies') or []:
        pid = dep.get('project_id')
        if dep.get('dependency_type') != 'required' or not pid or pid in FETCHED:
            continue
        FETCHED.add(pid)
        try:
            found = versions(pid)
        except Exception as e:  # noqa: BLE001
            print(f'  dependency {pid}: {e}')
            continue
        if not found:
            print(f'  dependency {pid}: no Forge 1.20.1 version')
            continue
        dv = ([x for x in found if x.get('version_type') == 'release'] or found)[0]
        f = next((x for x in dv['files'] if x.get('primary')), dv['files'][0])
        if not os.path.exists(os.path.join(OUT, f['filename'])):
            download(f['url'], os.path.join(OUT, f['filename']))
            print(f'  + dependency {dv["version_number"]} -> {f["filename"]}')
        fetch_deps(dv)


failed = []
for label, slugs, text, required, maven in MODS:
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
    if found:
        if label.startswith('Timeless'):
            v = choose_tacz(found)
        else:
            v = ([x for x in found if x.get('version_type') == 'release'] or found)[0]
        f = next((x for x in v['files'] if x.get('primary')), v['files'][0])
        download(f['url'], os.path.join(OUT, f['filename']))
        print(f'{label}: {v["version_number"]} -> {f["filename"]}')
        fetch_deps(v)
        continue
    if maven:
        try:
            from_maven(label, *maven)
            continue
        except Exception as e:  # noqa: BLE001
            print(f'  maven fallback for {label} failed: {e}')
    print(f'!! could not find {label} for Forge 1.20.1')
    if required:
        failed.append(label)

if failed:
    sys.exit(f'missing mods: {failed}')

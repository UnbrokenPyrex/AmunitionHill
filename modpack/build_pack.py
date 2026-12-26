"""Builds the Ammunition Hill modpack from mods.txt using the Modrinth API.

    python3 modpack/build_pack.py            (needs internet; run in GitHub Actions)

Env: TYCOON_JAR   path(s) of the pack's own jars (TaCZ Tycoon, Dusk Legion) to ship inside it (overrides/mods), ':'-separated
     PACK_VERSION defaults to the contents of modpack/VERSION
Writes modpack/build/: Ammunition-Hill-<v>.mrpack, Ammunition-Hill-Server-<v>.zip, MODLIST.md, client-mods.tsv,
server-mods.tsv, resolved.json. Exits non-zero if a required mod is missing or two chosen mods declare each other
incompatible.
"""
import io
import json
import os
import re
import shutil
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, 'build')
API = 'https://api.modrinth.com/v2'
HEADERS = {'User-Agent': 'UnbrokenPyrex/AmunitionHill-modpack (github actions)'}
MC = '1.20.1'
NAME = 'Ammunition Hill - Last Stand'
SLUG = 'Ammunition-Hill-Last-Stand'
SUMMARY = ('Hard military survival around TaCZ Tycoon: Survival on Hard, Tinkers-only tools, armed undead hordes. Build guns '
           'in Create and Mekanism factories, sell them, and hold your base with turrets, cannons and aircraft.')
_last_call = [0.0]


def api(path, params=None):
    url = API + path + ('?' + urllib.parse.urlencode(params) if params else '')
    for attempt in range(6):
        wait = 0.22 - (time.time() - _last_call[0])
        if wait > 0:
            time.sleep(wait)
        _last_call[0] = time.time()
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            if e.code == 429 or e.code >= 500:
                time.sleep(int(e.headers.get('Retry-After') or 0) or 5 * (attempt + 1))
                continue
            raise
        except urllib.error.URLError:
            time.sleep(5 * (attempt + 1))
    raise SystemExit(f'Modrinth API keeps failing: {url}')


def forge_version():
    try:
        with urllib.request.urlopen(urllib.request.Request(
                'https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json', headers=HEADERS), timeout=60) as r:
            promos = json.load(r)['promos']
        return promos.get(f'{MC}-recommended') or promos.get(f'{MC}-latest') or '47.3.0'
    except Exception as e:  # noqa: BLE001
        print('could not read Forge promotions, using 47.3.0:', e)
        return '47.3.0'


# ------------------------------------------------------------------------------------------------ the list
def read_list():
    entries = []
    category = 'Other'
    with open(os.path.join(HERE, 'mods.txt'), encoding='utf-8') as fh:
        for raw in fh:
            line = raw.strip()
            if line.startswith('## '):
                category = line[3:].strip()
                continue
            if not line or line.startswith('#'):
                continue
            optional = line.startswith('?')
            if optional:
                line = line[1:].strip()
            parts = line.split()
            slug = parts[0]
            pin = None
            if '@' in slug:
                slug, pin = slug.split('@', 1)
            names = slug.split('|')        # "a|b": try a, then b (Modrinth slugs are not always the obvious name)
            flags = {p for p in parts[1:] if p.startswith('!')}
            entries.append({'slug': names[0], 'names': names, 'pin': pin, 'optional': optional, 'category': category,
                            'client_only': '!client' in flags, 'server_only': '!server' in flags})
    return entries


# ------------------------------------------------------------------------------------------------ resolving
def pick_version(project, pin=None):
    ptype = project.get('project_type')
    params = {'game_versions': json.dumps([MC])}
    if ptype == 'mod':
        params['loaders'] = json.dumps(['forge'])
    found = api(f"/project/{project['id']}/version", params) or []
    if ptype == 'shader':
        found = [v for v in found if set(v.get('loaders', [])) & {'iris', 'optifine'}]
    if pin:
        for v in found:
            if v['version_number'] == pin or pin in v['version_number']:
                return v
        return None
    if not found:
        return None
    order = {'release': 0, 'beta': 0, 'alpha': 1}   # many big mods (JEI, Create addons) publish only as beta

    found.sort(key=lambda v: (order.get(v.get('version_type'), 3), -_ts(v.get('date_published', ''))))
    return found[0]


def _ts(date):
    m = re.match(r'(\d+)-(\d+)-(\d+)T(\d+):(\d+):(\d+)', date or '')
    if not m:
        return 0
    y, mo, d, h, mi, s = (int(x) for x in m.groups())
    return ((((y * 12 + mo) * 31 + d) * 24 + h) * 60 + mi) * 60 + s


def env_of(project, entry):
    def norm(v):  # launchers may ask about "optional" files, so anything a side can run is required there
        return 'unsupported' if v == 'unsupported' else 'required'
    # The client gets every mod: singleplayer runs a server inside the game, so world generation and other
    # "server" mods are needed there too (and Modrinth's side info is often wrong for Forge mods).
    client, server = 'required', norm(project.get('server_side'))
    if project.get('project_type') == 'shader':
        client, server = 'required', 'unsupported'
    if entry and entry.get('client_only'):
        client, server = 'required', 'unsupported'
    if entry and entry.get('server_only'):
        client, server = 'unsupported', 'required'
    return {'client': client, 'server': server}


def _norm(text):
    text = re.sub(r'[^a-z0-9]', '', (text or '').lower())
    return re.sub(r'(forge|mod)$', '', text)


def _has_forge_version(project):
    return bool(api(f"/project/{project['id']}/version",
                    {'game_versions': json.dumps([MC]), 'loaders': json.dumps(['forge'])}))


def suggestions(entry):
    facets = json.dumps([['categories:forge'], [f'versions:{MC}']])
    seen, hits = set(), []
    for name in entry['names']:
        res = api('/search', {'query': name.replace('-', ' '), 'facets': facets, 'limit': 5}) or {}
        for h in res.get('hits', []):
            if h['slug'] not in seen:
                seen.add(h['slug'])
                hits.append(h)
    return hits


def find_project(entry):
    """The project for a list entry: by slug (or one of its alternatives) if it has a Forge 1.20.1 build, otherwise the
    search hit whose slug or title is the same name (ignoring spaces, dashes and a trailing "forge")."""
    for name in entry['names']:
        project = api(f'/project/{name}')
        if project and (project.get('project_type') != 'mod' or _has_forge_version(project)):
            return project
    wanted = {_norm(n) for n in entry['names']}
    for hit in suggestions(entry):
        if (_norm(hit['slug']) in wanted or _norm(hit['title']) in wanted) and hit.get('downloads', 0) >= 20000:
            project = api(f"/project/{hit['project_id']}")
            if project:
                print(f"  ({entry['slug']} is {project['slug']} on Modrinth)")
                return project
    return None


CLIENT_ONLY_TESTS = ('IGNORE_ALL_VERSION', 'IGNORE_SERVER_VERSION', 'NONE')


def check_server_side(records):
    """Modrinth's "server: unsupported" is often wrong for Forge mods, and a mod that is missing on the server makes the
    client disconnect ("mismatched mod list"). Such a mod is left off the server only when it is marked !client in
    mods.txt or its own mods.toml says it does not need to be on the server (displayTest IGNORE_*)."""
    for r in records:
        if r['type'] != 'mod' or r['env']['server'] != 'unsupported' or r.get('client_only'):
            continue
        test = None
        try:
            req = urllib.request.Request(r['url'], headers=HEADERS)
            with urllib.request.urlopen(req, timeout=120) as resp:
                data = resp.read()
            with zipfile.ZipFile(io.BytesIO(data)) as jar:
                toml = jar.read('META-INF/mods.toml').decode('utf-8', 'replace')
            m = re.search(r"displayTest\s*=\s*[\"'](\w+)[\"']", toml)
            test = m.group(1) if m else 'MATCH_VERSION'
        except Exception as e:  # noqa: BLE001
            print(f"  could not read {r['file']}: {e}")
        if test in CLIENT_ONLY_TESTS:
            print(f"  client only: {r['slug']} ({test})")
        else:
            r['env']['server'] = 'required'
            print(f"  server too: {r['slug']} (Modrinth says client only, its mods.toml says {test})")


def resolve(entries):
    chosen = {}        # project id -> record
    problems = []
    queue = []
    for e in entries:
        project = find_project(e)
        if not project:
            (problems if not e['optional'] else []).append(f"not on Modrinth for Forge {MC}: {e['slug']}")
            print(('  skip (optional, not found): ' if e['optional'] else '  MISSING: ') + e['slug'])
            for hit in suggestions(e):
                print(f"      did you mean {hit['slug']} ({hit['title']}, {hit['downloads']} downloads)?")
            continue
        queue.append((project, e, None))
    while queue:
        project, entry, wanted_by = queue.pop(0)
        if project['id'] in chosen:
            if wanted_by and wanted_by not in chosen[project['id']]['needed_by_all']:
                chosen[project['id']]['needed_by_all'].append(wanted_by)
            if entry and chosen[project['id']]['dependency']:
                chosen[project['id']].update({'dependency': False, 'category': entry['category']})
            continue
        version = pick_version(project, entry.get('pin') if entry else None)
        if not version:
            msg = f"no Forge {MC} version: {project['slug']}" + (f' (needed by {wanted_by})' if wanted_by else '')
            if entry and entry.get('optional'):
                print('  skip (optional): ' + msg)
            else:
                problems.append(msg)
                print('  MISSING: ' + msg)
            continue
        files = version.get('files') or []
        primary = next((f for f in files if f.get('primary')), files[0] if files else None)
        if not primary:
            problems.append(f"no file: {project['slug']}")
            continue
        rec = {
            'id': project['id'], 'slug': project['slug'], 'title': project['title'], 'type': project.get('project_type'),
            'version': version['version_number'], 'version_id': version['id'], 'file': primary['filename'],
            'url': primary['url'], 'sha1': primary['hashes']['sha1'], 'sha512': primary['hashes']['sha512'],
            'size': primary['size'], 'env': env_of(project, entry), 'dependency': entry is None,
            'category': entry['category'] if entry else 'Libraries', 'needed_by': wanted_by,
            'needed_by_all': [wanted_by] if wanted_by else [],
            'client_only': bool(entry and entry.get('client_only')),
            'incompatible': [], 'license': (project.get('license') or {}).get('id', ''),
        }
        chosen[project['id']] = rec
        print(f"  {rec['slug']} {rec['version']}" + (f'  (for {wanted_by})' if wanted_by else ''))
        for dep in version.get('dependencies') or []:
            pid = dep.get('project_id')
            if not pid and dep.get('version_id'):
                v = api(f"/version/{dep['version_id']}")
                pid = v and v.get('project_id')
            if not pid:
                continue
            kind = dep.get('dependency_type')
            if kind == 'required' and pid in chosen:
                if project['slug'] not in chosen[pid]['needed_by_all']:
                    chosen[pid]['needed_by_all'].append(project['slug'])
            elif kind == 'required':
                dp = api(f'/project/{pid}')
                if dp:
                    queue.append((dp, None, project['slug']))
            elif kind == 'incompatible':
                rec['incompatible'].append(pid)
    check_server_side(chosen.values())
    # a library is needed wherever a mod that needs it runs
    by_slug = {r['slug']: r for r in chosen.values()}
    for _ in range(4):
        for r in chosen.values():
            for parent in r['needed_by_all']:
                env = by_slug[parent]['env'] if parent in by_slug else {}
                for side in ('client', 'server'):
                    if env.get(side) == 'required' and r['env'][side] == 'unsupported':
                        r['env'][side] = 'required'
    for r in chosen.values():
        for pid in r['incompatible']:
            if pid in chosen:
                problems.append(f"{r['slug']} says it is incompatible with {chosen[pid]['slug']}")
    return list(chosen.values()), problems


# ------------------------------------------------------------------------------------------------ writing
def write_tsv(path, records):
    with open(path, 'w', encoding='utf-8', newline='\n') as fh:
        for r in records:
            fh.write(f"{r['file']}\t{r['sha1']}\t{r['url']}\n")


def mrpack(records, forge, version, tycoon):
    files = []
    for r in sorted(records, key=lambda r: r['file'].lower()):
        folder = 'shaderpacks' if r['type'] == 'shader' else 'resourcepacks' if r['type'] == 'resourcepack' else 'mods'
        files.append({'path': f"{folder}/{r['file']}", 'hashes': {'sha1': r['sha1'], 'sha512': r['sha512']},
                      'env': r['env'], 'downloads': [r['url']], 'fileSize': r['size']})
    index = {'formatVersion': 1, 'game': 'minecraft', 'versionId': version, 'name': NAME, 'summary': SUMMARY,
             'files': files, 'dependencies': {'minecraft': MC, 'forge': forge}}
    path = os.path.join(OUT, f'{SLUG}-{version}.mrpack')
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('modrinth.index.json', json.dumps(index, indent=2))
        for jar in tycoon:
            z.write(jar, f'overrides/mods/{os.path.basename(jar)}')
        add_tree(z, os.path.join(HERE, 'overrides'), 'overrides')
    return path


def add_tree(z, root, prefix, skip=()):
    if not os.path.isdir(root):
        return
    for base, dirs, names in os.walk(root):
        dirs[:] = [d for d in dirs if os.path.relpath(os.path.join(base, d), root).replace(os.sep, '/') not in skip]
        for n in names:
            full = os.path.join(base, n)
            z.write(full, prefix + '/' + os.path.relpath(full, root).replace(os.sep, '/'))


def server_pack(records, forge, version, tycoon):
    server = [r for r in records if r['env']['server'] != 'unsupported' and r['type'] == 'mod']
    write_tsv(os.path.join(OUT, 'server-mods.tsv'), server)
    path = os.path.join(OUT, f'{SLUG}-Server-{version}.zip')
    full = f'{MC}-{forge}'
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as z:
        for name in os.listdir(os.path.join(HERE, 'server')):
            src = os.path.join(HERE, 'server', name)
            with open(src, encoding='utf-8') as fh:
                text = fh.read().replace('@FORGE@', full).replace('@PACK@', f'{NAME} {version}').replace('@MODS@', str(len(server) + 1))
            info = zipfile.ZipInfo(name)
            info.external_attr = (0o755 if name.endswith('.sh') else 0o644) << 16
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, text.replace('\r\n', '\n') if not name.endswith(('.bat', '.ps1')) else text.replace('\r\n', '\n').replace('\n', '\r\n'))
        z.write(os.path.join(OUT, 'server-mods.tsv'), 'server-mods.tsv')
        z.writestr('bundled-mods.txt', ''.join(os.path.basename(j) + '\n' for j in tycoon))
        for jar in tycoon:
            z.write(jar, f'mods/{os.path.basename(jar)}')
        for folder in ('config', 'kubejs', 'defaultconfigs'):   # what a server needs from the overrides
            add_tree(z, os.path.join(HERE, 'overrides', folder), folder, skip=('assets', 'client_scripts'))
    return path, len(server)


def modlist(records, forge, version, tycoon):
    cats = {}
    for r in records:
        cats.setdefault(r['category'], []).append(r)
    order = []
    with open(os.path.join(HERE, 'mods.txt'), encoding='utf-8') as fh:
        for line in fh:
            if line.startswith('## '):
                order.append(line[3:].strip())
    order.append('Libraries')
    total = len(records) + len(tycoon)
    lines = [f'# {NAME} {version}', '', SUMMARY, '',
             f'Minecraft {MC}, Forge {forge}. **{total} mods** ({len([r for r in records if not r["dependency"]]) + len(tycoon)} chosen, '
             f'{len([r for r in records if r["dependency"]])} libraries they need).', '',
             'Side: both = client and server, client = your game only (graphics, sound, interface), server = server only.', '']
    if tycoon:
        lines += ['## The heart of it', '', '| Mod | Version | Side |', '|---|---|---|']
        for jar in tycoon:
            base = os.path.basename(jar)[:-4]
            name, _, ver = base.partition('-')
            if name not in ('tacztycoon', 'dusklegion'):
                lines.append(f'| {os.path.basename(jar)} (inside the pack: not on Modrinth, see THIRD-PARTY-MODS.md) | | both |')
                continue
            title = {'tacztycoon': 'TaCZ Tycoon', 'dusklegion': 'Dusk Legion'}.get(name, name)
            lines.append(f'| {title} (built into the pack) | {ver} | both |')
        lines.append('')
    for cat in order:
        rs = cats.get(cat)
        if not rs:
            continue
        lines += [f'## {cat}', '', '| Mod | Version | Side |', '|---|---|---|']
        for r in sorted(rs, key=lambda r: r['title'].lower()):
            side = 'both' if r['env']['client'] != 'unsupported' and r['env']['server'] != 'unsupported' else \
                'client' if r['env']['server'] == 'unsupported' else 'server'
            lines.append(f"| [{r['title']}](https://modrinth.com/project/{r['slug']}) | {r['version']} | {side} |")
        lines.append('')
    with open(os.path.join(OUT, 'MODLIST.md'), 'w', encoding='utf-8') as fh:
        fh.write('\n'.join(lines))


def fetch_external():
    """Mods that are not on Modrinth but may be shipped (external.txt): downloaded now, never kept in the repository."""
    out = []
    listing = os.path.join(HERE, 'external.txt')
    if not os.path.exists(listing):
        return out
    os.makedirs(os.path.join(OUT, 'external'), exist_ok=True)
    with open(listing, encoding='utf-8') as fh:
        rows = [[c.strip() for c in line.split('|')] for line in fh if line.strip() and not line.startswith('#')]
    for title, ver, licence, source, name, *urls in rows:
        dest = os.path.join(OUT, 'external', name)
        err = None
        for url in urls:
            try:
                req = urllib.request.Request(url, headers=HEADERS)
                with urllib.request.urlopen(req, timeout=180) as resp, open(dest, 'wb') as fh:
                    shutil.copyfileobj(resp, fh)
                with zipfile.ZipFile(dest) as z:
                    if 'META-INF/mods.toml' not in z.namelist():
                        raise ValueError('not a Forge mod jar')
                err = None
                break
            except Exception as e:  # noqa: BLE001
                err = f'{url}: {e}'
                print('  could not fetch ' + err)
        if err:
            sys.exit(f'Could not download {title} {ver} ({name})')
        print(f'  {title} {ver} ({os.path.getsize(dest) // 1024} KiB, {licence}) ships inside the pack')
        out.append({'path': dest, 'title': title, 'version': ver, 'licence': licence, 'source': source})
    return out


def main():
    import quests
    print(f'{quests.build()} quests written')
    import industry
    print('%d industry sell prices, %d delivery orders' % industry.build())
    version = os.environ.get('PACK_VERSION') or open(os.path.join(HERE, 'VERSION')).read().strip()
    # one or more of the pack's own jars (TaCZ Tycoon, Dusk Legion), separated by ':'
    tycoon = [j for j in os.environ.get('TYCOON_JAR', '').split(os.pathsep) if j]
    for jar in tycoon:
        if not os.path.exists(jar):
            sys.exit(f'Pack mod jar not found: {jar}')
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    os.makedirs(OUT)
    forge = forge_version()
    print(f'Forge {MC}-{forge}')
    external = fetch_external()
    tycoon = tycoon + [e['path'] for e in external]
    entries = read_list()
    print(f'{len(entries)} mods listed; resolving...')
    records, problems = resolve(entries)
    client = [r for r in records if r['env']['client'] != 'unsupported']
    write_tsv(os.path.join(OUT, 'client-mods.tsv'), [r for r in client if r['type'] == 'mod'])
    with open(os.path.join(OUT, 'resolved.json'), 'w') as fh:
        json.dump({'forge': forge, 'minecraft': MC, 'version': version, 'mods': records}, fh, indent=1)
    pack = mrpack(records, forge, version, tycoon)
    spack, nserver = server_pack(records, forge, version, tycoon)
    modlist(records, forge, version, tycoon)
    with open(os.path.join(OUT, 'forge.txt'), 'w') as fh:
        fh.write(f'{MC}-{forge}\n')
    deps = len([r for r in records if r['dependency']])
    print(f'\n{NAME} {version}: {len(records) + len(tycoon)} mods/files '
          f'({len(records) - deps + len(tycoon)} chosen + {deps} libraries), '
          f'{len(client)} on the client, {nserver + len(tycoon)} on the server')
    print(f'  {os.path.basename(pack)}  {os.path.getsize(pack) // 1024} KB')
    print(f'  {os.path.basename(spack)}  {os.path.getsize(spack) // 1024} KB')
    if problems:
        print('\nPROBLEMS:')
        for p in problems:
            print('  - ' + p)
        sys.exit(1)


if __name__ == '__main__':
    main()

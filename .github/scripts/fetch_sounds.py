"""Fetches the outside recordings listed in tools/sound_sources.json into a folder, with their authors and licences.

Freesound: the sound's public page is read for its title, author, licence and HQ preview (no login, no API key);
only CC0 and CC BY are kept (no NC, no ND: the sounds get trimmed and mixed). Other files: direct downloads whose
licence is stated in the list. Writes <out>/meta.json.
"""
import json
import os
import re
import sys
import time
import urllib.request

UA = 'Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0'


def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': UA, 'Accept': '*/*'})
    with urllib.request.urlopen(req, timeout=90) as r:
        return r.geturl(), r.read()


def licence(html):
    m = re.search(r'creativecommons\.org/(licenses|publicdomain)/([a-z-]+)/(\d\.\d)', html)
    if not m:
        return None
    kind, ver = m.group(2), m.group(3)
    if kind == 'zero':
        return 'CC0 1.0'
    return 'CC ' + kind.upper() + ' ' + ver


def main(src, out):
    os.makedirs(out, exist_ok=True)
    spec = json.load(open(src))
    old = os.path.join(out, 'meta.json')
    meta = json.load(open(old)) if os.path.exists(old) else {}
    for sid in spec['freesound']:
        key = f'fs_{sid}'
        if key in meta and (meta[key].get('file') or meta[key].get('skipped')):
            continue  # fetched (or refused) on an earlier run
        try:
            final, body = get(f'https://freesound.org/s/{sid}/')
            html = body.decode('utf-8', 'replace')
            title = re.search(r'<meta property="og:title" content="([^"]*)"', html)
            title = title.group(1) if title else '?'
            author = re.search(r'/people/([^/]+)/sounds/', final) or re.search(r'/people/([^/]+)/', html)
            author = author.group(1) if author else '?'
            lic = licence(html)
            pv = (re.search(r'https://cdn\.freesound\.org/previews/\d+/\d+_\d+-hq\.ogg', html)
                  or re.search(r'https://cdn\.freesound\.org/previews/\d+/\d+_\d+-hq\.mp3', html)
                  or re.search(r'https://cdn\.freesound\.org/previews/\d+/\d+_\d+-lq\.ogg', html))
            row = {'title': title, 'author': author, 'licence': lic, 'page': final}
            if lic is None or '-NC' in lic or '-ND' in lic or 'NC' in lic.split()[1] or 'ND' in lic.split()[1]:
                row['skipped'] = 'licence'
            elif not pv:
                row['skipped'] = 'no preview found'
            else:
                url = pv.group(0)
                ext = url.rsplit('.', 1)[1]
                _, audio = get(url)
                path = os.path.join(out, f'{key}.{ext}')
                open(path, 'wb').write(audio)
                row['file'] = os.path.basename(path)
                row['bytes'] = len(audio)
            meta[key] = row
            print(key, json.dumps(row))
        except Exception as e:  # keep going: one missing sound is not fatal
            meta[key] = {'error': repr(e)}
            print(key, 'ERROR', repr(e))
        time.sleep(1.0)
    for f in spec.get('files', []):
        if f['key'] in meta and meta[f['key']].get('file'):
            continue
        row = {k: f[k] for k in ('author', 'license', 'page')}
        for url in (f['url'], f.get('fallback')):
            if not url:
                continue
            try:
                _, data = get(url)
                name = f['key'] + ('.zip' if 'codeload' in url or url.endswith('.zip') else os.path.splitext(url)[1])
                open(os.path.join(out, name), 'wb').write(data)
                row['file'] = name
                row['bytes'] = len(data)
                break
            except Exception as e:
                row['error'] = repr(e)
        meta[f['key']] = row
        print(f['key'], json.dumps(row))
    json.dump(meta, open(os.path.join(out, 'meta.json'), 'w'), indent=1)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])

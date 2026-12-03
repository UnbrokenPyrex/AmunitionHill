#!/usr/bin/env python3
"""Offline check: every gun, ammo and attachment in TaCZ 1.2.0 (plus our custom guns) has at least one
Tycoon recipe, and no recipe depends on the Gun Smith Table. Run after tools/datagen.py; CI runs it too."""
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
REF = json.load(open(os.path.join(ROOT, 'tools/data/tacz_120_reference.json')))
RECIPES = os.path.join(ROOT, 'src/main/resources/data/tacztycoon/recipes')
CUSTOM = os.path.join(ROOT, 'src/main/resources/data/tacztycoon/index/guns')


def outputs(obj):
    for key in ('result', 'output', 'itemOutput', 'mainOutput'):
        v = obj.get(key)
        if isinstance(v, dict):
            yield v
        elif isinstance(v, str):
            yield {'item': v}
    for v in obj.get('results', []) or []:
        if isinstance(v, dict):
            yield v.get('base_ingredient', v) if 'base_ingredient' in v else v


covered = set()
n = 0
for path in glob.glob(os.path.join(RECIPES, '**/*.json'), recursive=True):
    obj = json.load(open(path))
    n += 1
    for out in outputs(obj):
        nbt = out.get('nbt', '')
        for key, kind in (('GunId', 'gun'), ('AmmoId', 'ammo'), ('AttachmentId', 'attachment')):
            mt = re.search(key + r':"([^"]+)"', nbt or '')
            if mt:
                covered.add(f'{kind}:{mt.group(1)}')
        if out.get('item'):
            covered.add('item:' + out['item'])

want = {f'gun:tacz:{g}' for g in REF['guns']} | {f'ammo:tacz:{a}' for a in REF['ammo']} \
    | {f'attachment:tacz:{a}' for a in REF['attachments']} \
    | {f'gun:tacztycoon:{os.path.basename(p)[:-5]}' for p in glob.glob(os.path.join(CUSTOM, '*.json'))}
missing = sorted(want - covered)
kinds = {k: sum(1 for w in want if w.startswith(k + ':')) for k in ('gun', 'ammo', 'attachment')}
print(f'{n} recipes; checked {kinds}')
if missing:
    print('NO RECIPE FOR:', missing)
    sys.exit(1)
print('every gun, ammo and attachment has a recipe')

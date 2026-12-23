"""Which free mesh each custom gun is built from (meshforge.py), and how: what its materials become, and a few fits.
Material kinds: metal, dark, steel, furniture (polymer), furniture:grey, accent (the gun's own colours), wood,
wood:dark, gold, bone, ice, glow (the gun's element), glass. Guns not listed keep their part-built model (designs.py)."""

AK = {'Black': 'accent', 'DarkMetal': 'dark', 'Metal': 'metal', 'DarkWood': 'wood:dark', 'Wood': 'wood'}
AR = {'Main': 'accent', 'MainDark': 'dark', 'MainLight': 'furniture'}
PISTOL = {'Black': 'dark', 'Black2': 'dark', 'Metal': 'metal', 'DarkMetal': 'dark', 'LightMetal': 'steel', 'Wood': 'wood',
          'DarkWood': 'wood:dark'}
SMG = {'Grey': 'accent', 'Black': 'furniture', 'Metal': 'metal', 'DarkMetal': 'dark'}
SNIPER = {'Grey': 'metal', 'Black': 'dark', 'DarkMetal': 'dark', 'Metal': 'metal', 'LightMetal': 'steel', 'Green': 'accent',
          'DarkWood': 'wood:dark', 'Glass': 'glass'}
SHOTGUN = {'Black': 'accent', 'DarkMetal': 'dark', 'Metal': 'metal', 'LightMetal': 'steel', 'Wood': 'wood', 'DarkWood': 'wood:dark'}


def m(base, **kw):
    d = dict(base)
    d.update(kw)
    return d


SPECS = {
    # --- pistols (on the Desert Eagle's or the M1911's skeleton)
    'judge': dict(src='q-pistol-6', kind='pistol', mats=m(PISTOL, LightMetal='steel', Black='accent')),
    'soulreaver': dict(src='q-pistol-3', kind='pistol', mats=m(PISTOL, LightMetal='bone', Metal='dark', Wood='glow', DarkWood='glow')),
    'sunforge': dict(src='q-pistol-2', kind='pistol', mats=m(PISTOL, LightMetal='gold', Metal='gold', Wood='wood:dark')),
    'ember': dict(src='q-pistol-1', kind='pistol', mats=m(PISTOL, Black='accent', Black2='dark', DarkWood='glow')),
    'marshal': dict(src='q-pistol-5', kind='pistol', mats=m(PISTOL, LightMetal='steel', Black='accent')),
    # --- submachine guns
    'bulldog': dict(src='q-submachinegun-2', mats=m(SMG)),
    'hornet': dict(src='q-submachinegun-1', mats=m(SMG, Black='accent', Grey='dark')),
    'nightfall': dict(src='q-submachinegun-5', mats=m(SMG, Metal='dark', Black='glow')),
    'stormcaller': dict(anchors={'grip': 0.46}, src='q-submachinegun-3', cut_boxes=[[0.0, 0.36, 0.0, 1.0]], mats=m(SMG, Metal='glow')),
    'wasp': dict(src='q-submachinegun-4', mats=m(SMG)),
    # --- rifles
    'sentinel': dict(src='q-assaultrifle2-1', mats=m(AR)),
    'tempest': dict(anchors={'grip': 0.3, 'mag': 0.5, 'mag_span': [0.45, 0.56]}, src='q-assaultrifle2-2', mats=m(AR, MainLight='glow')),
    'vanguard': dict(src='q-assaultrifle2-3', mats=m(AR)),
    'avalanche': dict(anchors={'grip': 0.33, 'mag': 0.52, 'mag_span': [0.46, 0.58]}, src='q-assaultrifle2-4', mats=m(AR, MainLight='ice')),
    'starfall': dict(anchors={'grip': 0.07, 'mag': 0.38, 'mag_span': [0.32, 0.44]}, src='q-assaultrifle-1', mats=m(AK, DarkWood='glow', Black='accent')),
    'reaper': dict(scale=0.88, anchors={'grip': 0.11, 'mag': 0.37, 'mag_span': [0.28, 0.46]}, src='q-assaultrifle-3', mats=m(AK)),
    'homesteader': dict(src='q-assaultrifle-4', mats=m(AK, Black='wood')),
    'warden': dict(src='q-assaultrifle-2', mats=m(AK)),
    'ironwall': dict(src='q-assaultrifle-5', mats=m(AK)),
    'viper': dict(anchors={'grip': 0.47, 'mag': 0.3, 'mag_span': [0.25, 0.36]}, src='q-bullpup-1', bullpup=True, mats=m(AR)),
    # --- machine guns
    'bastion': dict(src='k-machinegun', cut_boxes=[[0.28, 0.66, 0.74, 1.0]], mats={'dark': 'furniture', 'greyDark': 'accent', 'grey': 'metal', 'metal': 'metal'}),
    'blaze_thrower': dict(anchors={'grip': 0.45}, src='k-flamethrower-long', cut_boxes=[[0.0, 0.24, 0.0, 1.0]], mats={'dark': 'dark', 'greyDark': 'dark', 'grey': 'metal', 'red': 'accent', 'white': 'glow'},
                          barrel=False, make_mag=False),
    # --- shotguns
    'breacher': dict(anchors={'grip': 0.27}, src='q-shotgun-1', mats=m(SHOTGUN)),
    'dragonbreath': dict(anchors={'grip': 0.25}, src='q-shotgun-3', mats=m(SHOTGUN, Black='accent', Metal='glow')),
    'hellhound': dict(anchors={'grip': 0.18}, src='q-shotgun-sawedoff', mats=m(SHOTGUN, DarkWood='accent', Wood='wood:dark')),
    'rustbucket': dict(src='q-shotgun-shortstock', mats=m(SHOTGUN, Black='wood')),
    # --- rifles with long sights (their scopes come off: TaCZ fits its own)
    'glacier': dict(src='q-sniperrifle-1', drop=['Glass'], drop_above=0.72, mats=m(SNIPER, Green='ice')),
    'longbow': dict(src='q-sniperrifle-6', drop=['Glass'], drop_above=0.72, mats=m(SNIPER)),
    'goliath': dict(src='q-sniperrifle-5', drop=['Glass'], drop_above=0.72, drop_boxes=[[0.85, 1.0, 0.0, 0.5]], mats=m(SNIPER, Grey='accent')),
    'harbinger': dict(src='q-sniperrifle-4', drop=['Glass'], drop_above=0.72, bullpup=False, mats=m(SNIPER, Black='accent')),
    'thunderclap': dict(src='q-sniperrifle-3', drop=['Glass'], drop_above=0.72, anchors={'grip': 0.24}, mats=m(SNIPER, Green='accent', Metal='glow')),
    'voidpiercer': dict(src='q-sniperrifle-2', drop=['Glass'], drop_above=0.72, mats=m(SNIPER, Grey='accent', LightMetal='glow')),
}

"""A small glTF 2.0 (.glb) reader for the beast forge: node tree with rest and animated transforms, meshes (positions,
uvs, joints and weights), skins, materials with their colours or textures, and animations sampled at any time."""
import io
import json
import os
import struct

import numpy as np
from PIL import Image

CTYPE = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NCOMP = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}


def quat_mat(q):
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def trs(t, r, s):
    m = np.eye(4)
    m[:3, :3] = quat_mat(r) @ np.diag(s)
    m[:3, 3] = t
    return m


def slerp(a, b, f):
    a = np.asarray(a, float)
    b = np.asarray(b, float)
    d = float(np.dot(a, b))
    if d < 0:
        b, d = -b, -d
    if d > 0.9995:
        q = a + f * (b - a)
        return q / np.linalg.norm(q)
    th = np.arccos(d)
    return (np.sin((1 - f) * th) * a + np.sin(f * th) * b) / np.sin(th)


class Gltf:
    def __init__(self, path):
        self.dir = os.path.dirname(os.path.abspath(path))
        raw = open(path, 'rb').read()
        ln = struct.unpack('<I', raw[12:16])[0]
        self.j = json.loads(raw[20:20 + ln])
        off = 20 + ln
        self.bin = b''
        if off < len(raw):
            bl = struct.unpack('<I', raw[off:off + 4])[0]
            self.bin = raw[off + 8:off + 8 + bl]
        self.nodes = self.j['nodes']
        self.parent = {}
        for i, n in enumerate(self.nodes):
            for c in n.get('children', []):
                self.parent[c] = i
        self.names = [n.get('name', f'node{i}') for i, n in enumerate(self.nodes)]
        self._images = {}

    def acc(self, i):
        a = self.j['accessors'][i]
        bv = self.j['bufferViews'][a['bufferView']]
        dt = CTYPE[a['componentType']]
        n = NCOMP[a['type']]
        start = bv.get('byteOffset', 0) + a.get('byteOffset', 0)
        stride = bv.get('byteStride')
        item = np.dtype(dt).itemsize * n
        if stride and stride != item:
            buf = np.frombuffer(self.bin, np.uint8, count=stride * a['count'], offset=start).reshape(a['count'], stride)
            arr = buf[:, :item].copy().view(dt).reshape(a['count'], n)
        else:
            arr = np.frombuffer(self.bin, dt, count=a['count'] * n, offset=start).reshape(a['count'], n)
        arr = arr.astype(np.float64) if dt == np.float32 else arr
        if a.get('normalized') and dt in (np.uint8, np.uint16):
            arr = arr / float(np.iinfo(dt).max)
        return arr

    def local(self, i, pose=None):
        """The node's local transform; pose maps node -> dict of animated t/r/s overrides."""
        n = self.nodes[i]
        if 'matrix' in n and not (pose and i in pose):
            return np.array(n['matrix'], float).reshape(4, 4).T
        t = n.get('translation', [0, 0, 0])
        r = n.get('rotation', [0, 0, 0, 1])
        s = n.get('scale', [1, 1, 1])
        if pose and i in pose:
            t = pose[i].get('t', t)
            r = pose[i].get('r', r)
            s = pose[i].get('s', s)
        return trs(t, r, s)

    def globals(self, pose=None):
        out = {}

        def g(i):
            if i in out:
                return out[i]
            m = self.local(i, pose)
            if i in self.parent:
                m = g(self.parent[i]) @ m
            out[i] = m
            return m
        for i in range(len(self.nodes)):
            g(i)
        return out

    def image(self, idx):
        if idx not in self._images:
            im = self.j['images'][idx]
            if 'uri' in im:
                img = Image.open(os.path.join(self.dir, im['uri']))
            else:
                bv = self.j['bufferViews'][im['bufferView']]
                data = self.bin[bv.get('byteOffset', 0):bv.get('byteOffset', 0) + bv['byteLength']]
                img = Image.open(io.BytesIO(data))
            self._images[idx] = np.asarray(img.convert('RGBA'), np.float64) / 255.0
        return self._images[idx]

    def material(self, mi):
        """(base colour rgba, texture array or None)"""
        if mi is None:
            return np.array([0.8, 0.8, 0.8, 1.0]), None
        m = self.j['materials'][mi]
        pbr = m.get('pbrMetallicRoughness', {})
        col = np.array(pbr.get('baseColorFactor', [1, 1, 1, 1]), float)
        # factors are linear light; the textures (and our palette) are sRGB
        c3 = col[:3]
        col[:3] = np.where(c3 <= 0.0031308, c3 * 12.92, 1.055 * np.power(np.clip(c3, 0, 1), 1 / 2.4) - 0.055)
        tex = None
        if 'baseColorTexture' in pbr:
            t = self.j['textures'][pbr['baseColorTexture']['index']]
            if 'source' in t:
                tex = self.image(t['source'])
        return col, tex

    def mesh_nodes(self):
        return [i for i, n in enumerate(self.nodes) if 'mesh' in n]

    def primitives(self, node):
        """Every primitive of a mesh node: dict(pos, uv, joints, weights, idx, material)."""
        out = []
        for p in self.j['meshes'][self.nodes[node]['mesh']]['primitives']:
            at = p['attributes']
            d = {'pos': self.acc(at['POSITION'])}
            d['uv'] = self.acc(at['TEXCOORD_0']) if 'TEXCOORD_0' in at else None
            d['col'] = self.acc(at['COLOR_0']) if 'COLOR_0' in at else None
            d['joints'] = self.acc(at['JOINTS_0']).astype(int) if 'JOINTS_0' in at else None
            d['weights'] = self.acc(at['WEIGHTS_0']) if 'WEIGHTS_0' in at else None
            d['idx'] = self.acc(p['indices']).reshape(-1).astype(int) if 'indices' in p else np.arange(len(d['pos']))
            d['material'] = p.get('material')
            out.append(d)
        return out

    def animations(self):
        return [a.get('name', f'anim{i}') for i, a in enumerate(self.j.get('animations', []))]

    def anim_length(self, name):
        a = self.j['animations'][self.animations().index(name)]
        return max(float(self.acc(s['input']).max()) for s in a['samplers'])

    def anim_times(self, name):
        a = self.j['animations'][self.animations().index(name)]
        ts = set()
        for s in a['samplers']:
            ts.update(np.round(self.acc(s['input']).reshape(-1), 4).tolist())
        return sorted(ts)

    def pose(self, name, t):
        """Animated t/r/s of every channel's node at time t (linear / slerp, step held)."""
        a = self.j['animations'][self.animations().index(name)]
        pose = {}
        for ch in a['channels']:
            tgt = ch['target']
            if 'node' not in tgt:
                continue
            s = a['samplers'][ch['sampler']]
            ti = self.acc(s['input']).reshape(-1)
            vo = self.acc(s['output'])
            path = tgt['path']
            if path == 'weights':
                continue
            if s.get('interpolation') == 'CUBICSPLINE':
                vo = vo.reshape(len(ti), 3, -1)[:, 1, :]
            k = int(np.searchsorted(ti, t, side='right')) - 1
            if k < 0:
                v = vo[0]
            elif k >= len(ti) - 1:
                v = vo[-1]
            else:
                f = (t - ti[k]) / max(1e-9, ti[k + 1] - ti[k])
                if s.get('interpolation') == 'STEP':
                    f = 0.0
                v = slerp(vo[k], vo[k + 1], f) if path == 'rotation' else vo[k] * (1 - f) + vo[k + 1] * f
            pose.setdefault(tgt['node'], {})[{'translation': 't', 'rotation': 'r', 'scale': 's'}[path]] = list(v)
        return pose

"""Adapt downloaded CC-licensed car models into Makoos articulated shell zips.

Run with a Python that has trimesh + fast-simplification:
    python3 tools/adapt_downloaded.py DIRECTORY_WITH_SOURCE_GLBS
Source files are named <car_id>.glb. Sources/licenses: app/src/main/assets/CREDITS.txt.
Output: tools/shells/<car_id>.zip with interleaved 11-float vertex bins
(position, normal, uv, colour) in vehicle coordinates: front +Z, metres,
y measured from the clearance line, matching tools/adapt_iran.py.
Painted panels are emitted near-white so the game's paint colour multiplies
through; glass/trim/lights keep baked colours. Game wheels, interior,
steering, plates and spoilers from the procedural rig are reused.
"""
import sys, os, re, struct, zipfile, hashlib
from collections import defaultdict
import numpy as np
import trimesh

# id: (length, width, height, wheelbase, wheelRadius, clearance, axisMap, targetTris)
# axisMap gives (source axis, sign) for car (x=width, y=height, z=length/front+)
SPECS = {
    'nissan_blue': (4.69, 1.72, 1.76, 2.75, 0.36, 0.26, ((0,-1),(1,1),(2,-1)), 9000),
    'tara_v4':     (4.51, 1.75, 1.47, 2.65, 0.32, 0.17, ((0,1),(1,1),(2,1)), 14000),
    'peugeot_207': (3.872,1.669,1.441,2.443,0.294,0.15, ((0,1),(1,1),(2,1)), 14000),
    'quick':       (3.989,1.688,1.524,2.412,0.299,0.19, ((0,1),(1,1),(2,1)), 9000),
    'tiba':        (4.105,1.641,1.484,2.41, 0.285,0.17, ((2,-1),(1,1),(0,1)), 12000),
    'shahin':      (4.446,1.771,1.49, 2.65, 0.308,0.17, ((0,1),(1,1),(2,1)), 16000),
}
DROP = re.compile(r'wheel|tire|tyre|rim|caliper|wing|scool|scoop|interior|salon|seat|'
                  r'dashboard|steering|engine|^dno|polik|zapas|priborka|cylinder|plate|number', re.I)

def face_colors(mesh):
    mat = getattr(mesh.visual, 'material', None)
    uv = getattr(mesh.visual, 'uv', None)
    if mat is not None and getattr(mat, 'baseColorTexture', None) is not None and uv is not None and len(uv) == len(mesh.vertices):
        img = np.asarray(mat.baseColorTexture.convert('RGB')).astype(float) / 255.0
        h, w, _ = img.shape
        cuv = uv[mesh.faces].mean(1)
        x = (cuv[:, 0] % 1 * (w - 1)).astype(int)
        y = ((1 - cuv[:, 1] % 1) * (h - 1)).astype(int)
        return img[y, x]
    if mat is not None and getattr(mat, 'baseColorFactor', None) is not None:
        return np.tile(np.asarray(mat.baseColorFactor[:3], float) / 255.0, (len(mesh.faces), 1))
    vc = getattr(mesh.visual, 'vertex_colors', None)
    if vc is not None and len(vc) == len(mesh.vertices):
        return np.asarray(vc)[mesh.faces].mean(1)[:, :3] / 255.0
    return np.full((len(mesh.faces), 3), 0.5)

def classify(car, node, matname, col, ctr, dims):
    """Return part name or None to drop. ctr/dims in normalised car space:
    x in [-.5,.5] of width, y in [0,1] of height, z in [-.5,.5] of length."""
    n = (node + ' ' + matname).lower()
    r, g, b = col
    x, y, z = ctr
    if car == 'nissan_blue':
        if node.startswith('Cylinder') or 'material_129' in n or node in ('Box03_Material #126_0', 'Box06_Material #126_0'):
            return None
        if node.startswith('Object06'): return 'glass'
        if node.startswith('Object01') or node.startswith('Object_01'): return 'headlights'
        if node.startswith('Object05'): return 'taillights'
        if '07_-_default02' in n or node.startswith(('Object10','Object11','Object12','ChamferBox02','ChamferBox04')):
            return 'trim'
        return 'paint'
    if DROP.search(n):
        return None
    if re.search(r'glass|window|transparent', n):
        if z > 0.40 and y < 0.62: return 'headlights'
        if z < -0.42 and y < 0.62: return 'taillights'
        return 'glass'
    if re.search(r'headlight|far_f|fog', n): return 'headlights'
    if re.search(r'taillight|tail|red1|faras', n): return 'taillights'
    if re.search(r'body|carcolor|kuzov', n): return 'paint'
    if 'chrome' in n or 'metal' in n: return 'trim'
    if re.search(r'plastik|black|rubber|gra1', n):
        return 'glass' if y > 0.58 and abs(z) < 0.34 else 'trim'
    # Colour-driven classification for palette-textured models.
    sat = max(col) - min(col)
    if car == 'peugeot_207':
        if b > 0.5 and r < 0.2: return 'paint'
        if r > 0.6 and g < 0.25 and b < 0.25: return 'taillights' if z < 0 else 'trim'
        if r > 0.85 and g > 0.85 and b > 0.85: return 'headlights' if z > 0.3 else 'trim'
        if y > 0.56 and abs(z) < 0.36 and sat < 0.08: return 'glass'
        return 'trim'
    if car == 'tara_v4':
        if r > 0.5 and g < 0.3 and b < 0.35:
            return 'taillights' if z < -0.455 and 0.40 < y < 0.60 and abs(x) > 0.16 else 'paint'
        if r > 0.6 and sat < 0.08: return 'headlights' if z > 0.36 and 0.32 < y < 0.68 and abs(x) > 0.14 else 'trim'
        if y > 0.56 and abs(z) < 0.34 and r < 0.3: return 'glass'
        return 'trim'
    if car == 'tiba':
        if b > 0.32 and b > r + 0.12: return 'paint'
        if r > 0.85 and z > 0.36: return 'headlights'
        if r > 0.55 and g < 0.25 and z < -0.36: return 'taillights'
        return 'trim'
    if car == 'quick':
        return 'trim'
    return 'trim'

def load_parts(car, path):
    spec = SPECS[car]
    L, W, H, wb, wr, clear, amap, _ = spec
    scene = trimesh.load(path)
    raw = []  # (node, matname, triangles Nx3x3 car-space unscaled, colours)
    for node in scene.graph.nodes_geometry:
        T, geom = scene.graph[node]
        mesh = scene.geometry[geom]
        if not hasattr(mesh,'faces') or len(mesh.faces)==0: continue
        mesh = mesh.copy()
        mesh.apply_transform(T)
        mat = getattr(mesh.visual, 'material', None)
        tris = mesh.triangles.astype(float)
        # remap axes
        out = np.empty_like(tris)
        for car_axis, (src_axis, sign) in enumerate(amap):
            out[:, :, car_axis] = sign * tris[:, :, src_axis]
        raw.append((node, getattr(mat, 'name', '') or '', out, face_colors(mesh)))
    allv = np.concatenate([t.reshape(-1, 3) for _, _, t, _ in raw])
    mn, mx = allv.min(0), allv.max(0)
    # Ground line: lowest point is the tyre contact patch.
    scale = np.array([W, H, L]) / (mx - mn)
    centre = (mn + mx) / 2
    parts = defaultdict(list)   # part -> list of (tris, colours)
    for node, matname, tris, cols in raw:
        t = tris.copy()
        t[:, :, 0] = (t[:, :, 0] - centre[0]) * scale[0]
        t[:, :, 2] = (t[:, :, 2] - centre[2]) * scale[2]
        t[:, :, 1] = (t[:, :, 1] - mn[1]) * scale[1] - clear
        ctr = t.mean(1)
        norm = np.stack([ctr[:, 0] / W, (ctr[:, 1] + clear) / H, ctr[:, 2] / L], 1)
        for i in range(len(t)):
            part = classify(car, node, matname, cols[i], norm[i], spec)
            if part is None:
                continue
            # Drop non-paint geometry inside the game wheel cylinders.
            if part in ('trim', 'glass'):
                cx, cy, cz = ctr[i]
                if abs(abs(cz) - wb / 2) < wr * 1.02 and cy + clear < wr * 1.9 and abs(cx) > W * 0.30:
                    continue
            parts[part].append((t[i], cols[i]))
    return parts

def decimate(tris, target):
    if len(tris) <= target:
        return tris
    verts = tris.reshape(-1, 3)
    mesh = trimesh.Trimesh(vertices=verts, faces=np.arange(len(verts)).reshape(-1, 3), process=True)
    try:
        small = mesh.simplify_quadric_decimation(face_count=target)
        if len(small.faces) >= 50:
            return small.triangles.astype(float)
    except Exception as e:
        print('  decimation failed:', e)
    return tris

def split_paint(tris, spec):
    L, W, H, wb, wr, clear, _, _ = spec
    belt = 0.58 * H - clear
    roof_y = 0.84 * (H - clear)
    hood_z, trunk_z, door_z = 0.235 * L, -0.30 * L, 0.20 * L
    out = defaultdict(list)
    for t in tris:
        x, y, z = t.mean(0)
        if y > roof_y and abs(z) < 0.34 * L:
            part = 'roof'
        elif z > hood_z and abs(x) < W * 0.42 and y > belt - 0.18:
            part = 'hood'
        elif z < trunk_z and abs(x) < W * 0.42 and y > belt - 0.22:
            part = 'trunk'
        elif abs(x) > W * 0.36 and -0.16 * L < z < door_z and 0.10 < y < belt + 0.04:
            part = 'leftDoor' if x > 0 else 'rightDoor'
        else:
            part = 'body'
        out[part].append(t)
    return out

PART_COLOUR = {
    'glass': (0.10, 0.13, 0.17), 'headlights': (0.86, 0.90, 0.94),
    'taillights': (0.88, 0.08, 0.06),
}

def emit(bins, part, tris, colours=None):
    pivots = PIVOTS
    origin = np.array(pivots.get(part, (0, 0, 0)), float)
    for i, t in enumerate(tris):
        n = np.cross(t[1] - t[0], t[2] - t[0])
        ln = np.linalg.norm(n)
        if ln < 1e-12:
            continue
        n = n / ln
        if part in ('body', 'roof', 'hood', 'trunk', 'leftDoor', 'rightDoor'):
            col = (1.0, 1.0, 1.0)
        elif part in PART_COLOUR:
            col = PART_COLOUR[part]
        else:  # trim keeps a clamped baked colour
            c = colours[i] if colours is not None else (0.1, 0.11, 0.13)
            lum = float(np.mean(c))
            col = tuple(float(min(0.72, max(0.035, v))) for v in c) if lum > 0.03 else (0.07, 0.08, 0.10)
        for v in t:
            bins[part + 'Mesh'] += struct.pack('<11f', *(v - origin), *n, 0.0, 0.0, *col)

PIVOTS = {}

def build(car, src_dir, out_dir):
    global PIVOTS
    spec = SPECS[car]
    L, W, H, wb, wr, clear, _, target = spec
    belt = 0.58 * H - clear
    PIVOTS = {
        'hood': (0, belt, 0.235 * L), 'trunk': (0, belt + 0.04, -0.30 * L),
        'leftDoor': (W * 0.47, 0.42, 0.20 * L), 'rightDoor': (-W * 0.47, 0.42, 0.20 * L),
    }
    parts = load_parts(car, os.path.join(src_dir, car + '.glb'))
    total = sum(len(v) for v in parts.values())
    print(car, 'classified', {k: len(v) for k, v in sorted(parts.items())}, 'total', total)
    bins = defaultdict(bytearray)
    # Paint: decimate as one shell, then split into articulated panels.
    paint = np.array([t for t, _ in parts.get('paint', [])])
    paint_target = int(target * 0.62)
    paint = decimate(paint, paint_target)
    for part, tris in split_paint(paint, spec).items():
        emit(bins, part, tris)
    for part in ('glass', 'trim', 'headlights', 'taillights'):
        items = parts.get(part, [])
        if not items:
            print('  WARNING empty', part)
            continue
        tris = np.array([t for t, _ in items])
        cols = [c for _, c in items]
        cap = {'glass': 4200, 'trim': int(target * 0.30), 'headlights': 900, 'taillights': 900}[part]
        if len(tris) > cap:
            small = decimate(tris, cap)
            emit(bins, part, small, [cols[0]] * len(small) if part == 'trim' else None)
        else:
            emit(bins, part, tris, cols)
    if car == 'peugeot_207':
        belt_y = 0.58 * H - clear; top_y = 0.845 * (H - clear)
        for side in (-1, 1):
            x = side * W * 0.405
            quad = [(x, belt_y, -0.285 * L), (x, belt_y, 0.165 * L),
                    (x * 0.92, top_y, 0.03 * L), (x * 0.92, top_y, -0.185 * L)]
            tris = [np.array([quad[0], quad[1], quad[2]]), np.array([quad[0], quad[2], quad[3]])]
            if side < 0: tris = [t[::-1] for t in tris]
            emit(bins, 'glass', tris)
    required = ['body', 'roof', 'hood', 'trunk', 'leftDoor', 'rightDoor', 'glass', 'trim', 'headlights', 'taillights']
    missing = [r for r in required if not bins[r + 'Mesh']]
    print(car, 'bins', {k: len(v) // 132 for k, v in sorted(bins.items())}, 'missing', missing)
    os.makedirs(out_dir, exist_ok=True)
    with zipfile.ZipFile(os.path.join(out_dir, car + '.zip'), 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as f:
        for k, v in bins.items():
            f.writestr(k + '.bin', bytes(v))
        f.writestr('hoodPivotY.txt', str(PIVOTS['hood'][1]))
        f.writestr('hoodPivotZ.txt', str(PIVOTS['hood'][2]))
        f.writestr('trunkPivotY.txt', str(PIVOTS['trunk'][1]))
        f.writestr('trunkPivotZ.txt', str(PIVOTS['trunk'][2]))
        f.writestr('doorPivotX.txt', str(PIVOTS['leftDoor'][0]))
        f.writestr('doorPivotY.txt', str(PIVOTS['leftDoor'][1]))
        f.writestr('doorPivotZ.txt', str(PIVOTS['leftDoor'][2]))

if __name__ == '__main__':
    src = sys.argv[1]
    out = sys.argv[2] if len(sys.argv) > 2 else 'tools/shells'
    for car in SPECS:
        if os.path.exists(os.path.join(src, car + '.glb')):
            build(car, src, out)

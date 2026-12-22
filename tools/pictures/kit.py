"""A small modelling kit on top of Blender's Python module (pip install bpy), used by scenes.py.

Every picture is built from simple shapes on the same stage: a dark, slightly glossy floor that
bends up into a glowing wall, a soft white key light and two colored rim lights.
The x axis goes to the right, y away from the camera and z up. The floor is at z = -1.
"""
import math
import random
from contextlib import contextmanager

import bpy  # first: the others are part of it
import bmesh
from mathutils import Euler, Matrix, Vector

FLOOR = -1.0
_stack = [Matrix.Identity(4)]
_materials = {}


# ---------------------------------------------------------------------------- colors and materials

def lin(color, a=1.0):
    """'#rrggbb' to linear RGBA."""
    h = color.lstrip('#')
    out = []
    for i in (0, 2, 4):
        c = int(h[i:i + 2], 16) / 255
        out.append(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4)
    return (*out, a)


def mix(a, b, t):
    pa, pb = (tuple(int(c.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4)) for c in (a, b))
    return '#%02x%02x%02x' % tuple(round(x + (y - x) * t) for x, y in zip(pa, pb))


def _principled(key, setup):
    if key in _materials:
        return _materials[key]
    m = bpy.data.materials.new(str(key))
    m.use_nodes = True
    nodes, links = m.node_tree.nodes, m.node_tree.links
    b = next(n for n in nodes if n.type == 'BSDF_PRINCIPLED')
    setup(b, nodes, links)
    _materials[key] = m
    return m


def gloss(color, rough=0.2, coat=0.7):
    def setup(b, n, l):
        b.inputs['Base Color'].default_value = lin(color)
        b.inputs['Roughness'].default_value = rough
        b.inputs['Coat Weight'].default_value = coat
        b.inputs['Coat Roughness'].default_value = 0.06
    return _principled(('gloss', color, rough, coat), setup)


def matte(color, rough=0.65):
    return gloss(color, rough, 0.0)


def soft(color):
    """Cloth, fur, snow: a little light passes through."""
    def setup(b, n, l):
        b.inputs['Base Color'].default_value = lin(color)
        b.inputs['Roughness'].default_value = 0.8
        b.inputs['Subsurface Weight'].default_value = 0.35
        b.inputs['Subsurface Radius'].default_value = (0.25, 0.2, 0.2)
        b.inputs['Sheen Weight'].default_value = 0.6
    return _principled(('soft', color), setup)


def metal(color='#c9ccd8', rough=0.22):
    def setup(b, n, l):
        b.inputs['Base Color'].default_value = lin(color)
        b.inputs['Metallic'].default_value = 1
        b.inputs['Roughness'].default_value = rough
    return _principled(('metal', color, rough), setup)


def glass(color='#ffffff', rough=0.03, ior=1.45):
    def setup(b, n, l):
        b.inputs['Base Color'].default_value = lin(color)
        b.inputs['Transmission Weight'].default_value = 1
        b.inputs['Roughness'].default_value = rough
        b.inputs['IOR'].default_value = ior
    return _principled(('glass', color, rough, ior), setup)


def jelly(color, glow_strength=0.15):
    """Half see-through, with some light of its own."""
    def setup(b, n, l):
        b.inputs['Base Color'].default_value = lin(color)
        b.inputs['Transmission Weight'].default_value = 0.75
        b.inputs['Roughness'].default_value = 0.12
        b.inputs['IOR'].default_value = 1.3
        b.inputs['Emission Color'].default_value = lin(color)
        b.inputs['Emission Strength'].default_value = glow_strength
        b.inputs['Coat Weight'].default_value = 1
    return _principled(('jelly', color, glow_strength), setup)


def glow(color, strength=6.0):
    """Shines. Strong light turns white on a picture, so the strength is kept low enough to see its color."""
    strength = strength if strength < 2 else 2 + (strength - 2) * 0.28

    def setup(b, n, l):
        b.inputs['Base Color'].default_value = (0, 0, 0, 1)
        b.inputs['Emission Color'].default_value = lin(color)
        b.inputs['Emission Strength'].default_value = strength
    return _principled(('glow', color, strength), setup)


def wood(color='#a8693a', dark=None, scale=3.0, along='z'):
    dark = dark or mix(color, '#2a1208', 0.55)

    def setup(b, n, l):
        coord = n.new('ShaderNodeTexCoord')
        stretch = n.new('ShaderNodeMapping')
        stretch.inputs['Scale'].default_value = [scale * (0.45 if axis == along else 3.2) for axis in 'xyz']
        noise = n.new('ShaderNodeTexNoise')
        noise.inputs['Scale'].default_value = 1.6
        noise.inputs['Detail'].default_value = 6
        noise.inputs['Distortion'].default_value = 1.4
        ramp = n.new('ShaderNodeValToRGB')
        ramp.color_ramp.elements[0].position = 0.36
        ramp.color_ramp.elements[0].color = lin(dark)
        ramp.color_ramp.elements[1].position = 0.62
        ramp.color_ramp.elements[1].color = lin(color)
        l.new(coord.outputs['Object'], stretch.inputs['Vector'])
        l.new(stretch.outputs['Vector'], noise.inputs['Vector'])
        l.new(noise.outputs['Fac'], ramp.inputs['Fac'])
        l.new(ramp.outputs['Color'], b.inputs['Base Color'])
        b.inputs['Roughness'].default_value = 0.42
        b.inputs['Coat Weight'].default_value = 0.35
        b.inputs['Coat Roughness'].default_value = 0.2
    return _principled(('wood', color, dark, scale, along), setup)


def rock(color='#7d7a86', dark=None, scale=2.5, bump=0.6):
    dark = dark or mix(color, '#121018', 0.55)

    def setup(b, n, l):
        noise = n.new('ShaderNodeTexNoise')
        noise.inputs['Scale'].default_value = scale
        noise.inputs['Detail'].default_value = 8
        ramp = n.new('ShaderNodeValToRGB')
        ramp.color_ramp.elements[0].position = 0.35
        ramp.color_ramp.elements[0].color = lin(dark)
        ramp.color_ramp.elements[1].position = 0.65
        ramp.color_ramp.elements[1].color = lin(color)
        bumps = n.new('ShaderNodeBump')
        bumps.inputs['Strength'].default_value = bump
        coord = n.new('ShaderNodeTexCoord')
        l.new(coord.outputs['Object'], noise.inputs['Vector'])
        l.new(noise.outputs['Fac'], ramp.inputs['Fac'])
        l.new(ramp.outputs['Color'], b.inputs['Base Color'])
        l.new(noise.outputs['Fac'], bumps.inputs['Height'])
        l.new(bumps.outputs['Normal'], b.inputs['Normal'])
        b.inputs['Roughness'].default_value = 0.75
    return _principled(('rock', color, dark, scale, bump), setup)


def fire(hot='#ffe08a', cool='#ff3c14', strength=9.0, scale=1.6):
    """Glowing, with darker veins."""
    def setup(b, n, l):
        noise = n.new('ShaderNodeTexNoise')
        noise.inputs['Scale'].default_value = scale
        noise.inputs['Detail'].default_value = 5
        noise.inputs['Distortion'].default_value = 1.2
        ramp = n.new('ShaderNodeValToRGB')
        e = ramp.color_ramp.elements
        e[0].position, e[0].color = 0.34, lin(mix(cool, '#200404', 0.7))
        e[1].position, e[1].color = 0.68, lin(hot)
        mid = e.new(0.5)
        mid.color = lin(cool)
        coord = n.new('ShaderNodeTexCoord')
        l.new(coord.outputs['Object'], noise.inputs['Vector'])
        l.new(noise.outputs['Fac'], ramp.inputs['Fac'])
        l.new(ramp.outputs['Color'], b.inputs['Emission Color'])
        b.inputs['Emission Strength'].default_value = strength
        b.inputs['Base Color'].default_value = (0, 0, 0, 1)
    return _principled(('fire', hot, cool, strength, scale), setup)


# ---------------------------------------------------------------------------- placing things

def matrix(loc=(0, 0, 0), rot=(0, 0, 0), scale=1.0):
    s = (scale,) * 3 if isinstance(scale, (int, float)) else scale
    return Matrix.LocRotScale(Vector(loc), Euler([math.radians(a) for a in rot]), Vector(s))


@contextmanager
def group(loc=(0, 0, 0), rot=(0, 0, 0), scale=1.0):
    """Everything made inside is moved together."""
    _stack.append(_stack[-1] @ matrix(loc, rot, scale))
    try:
        yield
    finally:
        _stack.pop()


def _place(data, mat, loc, rot, scale):
    o = bpy.data.objects.new('part', data)
    bpy.context.scene.collection.objects.link(o)
    o.matrix_world = _stack[-1] @ matrix(loc, rot, scale)
    if mat is not None:
        data.materials.append(mat)
    return o


def _mesh(bm, mat, loc, rot, scale, bevel=0.0, smooth=True, angle=38, segments=3):
    me = bpy.data.meshes.new('part')
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(me)
    bm.free()
    if smooth:
        me.shade_smooth()
        me.set_sharp_from_angle(angle=math.radians(angle))
    o = _place(me, mat, loc, rot, scale)
    if bevel:
        b = o.modifiers.new('bevel', 'BEVEL')
        b.width, b.segments, b.limit_method = bevel, segments, 'ANGLE'
        b.harden_normals = True
    return o


# ---------------------------------------------------------------------------- shapes

def box(size, mat, loc=(0, 0, 0), rot=(0, 0, 0), bevel=0.05, scale=1.0):
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1)
    bmesh.ops.scale(bm, vec=(size,) * 3 if isinstance(size, (int, float)) else size, verts=bm.verts)
    return _mesh(bm, mat, loc, rot, scale, bevel)


def ball(r, mat, loc=(0, 0, 0), scale=1.0, rot=(0, 0, 0), detail=48):
    bm = bmesh.new()
    bmesh.ops.create_uvsphere(bm, u_segments=detail, v_segments=detail // 2, radius=r)
    return _mesh(bm, mat, loc, rot, scale, angle=180)


def lathe(profile, mat, loc=(0, 0, 0), rot=(0, 0, 0), scale=1.0, steps=72, angle=40, bevel=0.0):
    """Turns a line of (radius, height) points around the z axis."""
    bm = bmesh.new()
    rings = []
    for r, z in profile:
        if r < 1e-5:
            rings.append([bm.verts.new((0, 0, z))])
        else:
            rings.append([bm.verts.new((r * math.cos(a), r * math.sin(a), z)) for a in (2 * math.pi * i / steps for i in range(steps))])
    for a, b in zip(rings, rings[1:]):
        for i in range(steps):
            j = (i + 1) % steps
            if len(a) == 1 and len(b) == 1:
                continue
            if len(a) == 1:
                bm.faces.new((a[0], b[i], b[j]))
            elif len(b) == 1:
                bm.faces.new((a[i], a[j], b[0]))
            else:
                bm.faces.new((a[i], a[j], b[j], b[i]))
    return _mesh(bm, mat, loc, rot, scale, bevel, angle=angle)


def rod(r, h, mat, loc=(0, 0, 0), rot=(0, 0, 0), bevel=0.03, r2=None, scale=1.0, steps=64):
    """A cylinder (or cone) along the z axis, centered."""
    r2 = r if r2 is None else r2
    return lathe([(0, -h / 2), (r, -h / 2), (r2, h / 2), (0, h / 2)], mat, loc, rot, scale, steps, bevel=bevel)


def between(a, b, r, mat, r2=None, bevel=0.02, steps=32):
    """A cylinder from point a to point b."""
    a, b = Vector(a), Vector(b)
    d = b - a
    q = Vector((0, 0, 1)).rotation_difference(d)
    o = rod(r, d.length, mat, bevel=bevel, r2=r2, steps=steps)
    o.matrix_world = _stack[-1] @ Matrix.LocRotScale((a + b) / 2, q, Vector((1, 1, 1)))
    return o


def capsule(a, b, r, mat, r2=None):
    """A sausage from a to b."""
    r2 = r if r2 is None else r2
    a, b = Vector(a), Vector(b)
    d = b - a
    n = 10
    pts = [(r * math.sin(math.pi / 2 * i / n), -r * math.cos(math.pi / 2 * i / n)) for i in range(n + 1)]
    pts += [(r2 * math.cos(math.pi / 2 * i / n), d.length + r2 * math.sin(math.pi / 2 * i / n)) for i in range(n + 1)]
    o = lathe(pts, mat, steps=32, angle=180)
    o.matrix_world = _stack[-1] @ Matrix.LocRotScale(a, Vector((0, 0, 1)).rotation_difference(d), Vector((1, 1, 1)))
    return o


def ring(R, r, mat, loc=(0, 0, 0), rot=(0, 0, 0), scale=1.0, steps=96):
    """A torus around the z axis."""
    n = 20
    bm = bmesh.new()
    rings = []
    for i in range(steps):
        a = 2 * math.pi * i / steps
        rings.append([bm.verts.new(((R + r * math.cos(b)) * math.cos(a), (R + r * math.cos(b)) * math.sin(a), r * math.sin(b))) for b in (2 * math.pi * k / n for k in range(n))])
    for i in range(steps):
        a, b = rings[i], rings[(i + 1) % steps]
        for k in range(n):
            bm.faces.new((a[k], a[(k + 1) % n], b[(k + 1) % n], b[k]))
    return _mesh(bm, mat, loc, rot, scale, angle=180)


def tube(points, r, mat, closed=False, loc=(0, 0, 0), rot=(0, 0, 0), scale=1.0, smooth=True, radii=None):
    """A round tube through the points."""
    c = bpy.data.curves.new('tube', 'CURVE')
    c.dimensions = '3D'
    c.bevel_depth = r
    c.bevel_resolution = 6
    c.resolution_u = 14
    c.use_fill_caps = True
    s = c.splines.new('NURBS' if smooth else 'POLY')
    s.points.add(len(points) - 1)
    for i, p in enumerate(points):
        s.points[i].co = (*p, 1)
        if radii:
            s.points[i].radius = radii[i]
    s.use_cyclic_u = closed
    if smooth:
        s.order_u = min(4, len(points))
        s.use_endpoint_u = True
    return _place(c, mat, loc, rot, scale)


def plate(outline, depth, mat, loc=(0, 0, 0), rot=(90, 0, 0), bevel=0.03, scale=1.0, holes=()):
    """A flat outline (x, z) given a thickness; it faces the camera."""
    c = bpy.data.curves.new('plate', 'CURVE')
    c.dimensions = '2D'
    c.fill_mode = 'BOTH'
    c.extrude = max(0.001, depth / 2 - bevel)
    c.bevel_depth = bevel
    c.bevel_resolution = 3
    c.offset = -bevel
    for pts in (outline, *holes):
        s = c.splines.new('POLY')
        s.points.add(len(pts) - 1)
        for i, p in enumerate(pts):
            s.points[i].co = (p[0], p[1], 0, 1)
        s.use_cyclic_u = True
    return _place(c, mat, loc, rot, scale)


_font = [None]


def letters(text, mat, size=1.0, depth=0.3, loc=(0, 0, 0), rot=(90, 0, 0), bevel=0.03, scale=1.0, spacing=1.0):
    c = bpy.data.curves.new('letters', 'FONT')
    if _font[0]:
        c.font = _font[0]
    c.body = text
    c.size = size
    c.align_x, c.align_y = 'CENTER', 'CENTER'
    c.extrude = depth / 2
    c.bevel_depth = bevel
    c.bevel_resolution = 3
    c.space_character = spacing
    return _place(c, mat, loc, rot, scale)


def stone(r, mat, loc=(0, 0, 0), seed=0, rough=0.28, scale=1.0, rot=(0, 0, 0), detail=3):
    """A lump with flat sides."""
    rnd = random.Random(seed)
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=detail, radius=r)
    planes = [(Vector((rnd.gauss(0, 1), rnd.gauss(0, 1), rnd.gauss(0, 1))).normalized(), r * rnd.uniform(1 - rough * 1.6, 1 - rough * 0.3)) for _ in range(16)]
    for v in bm.verts:
        for n, d in planes:
            over = v.co.dot(n) - d
            if over > 0:
                v.co -= n * over
    return _mesh(bm, mat, loc, rot, scale, angle=24)


def crystal(r, h, mat, loc=(0, 0, 0), rot=(0, 0, 0), sides=6, tip=0.35, seed=0):
    """A pointed prism that stands on z = 0."""
    rnd = random.Random(seed)
    bm = bmesh.new()
    turn = rnd.uniform(0, 6)
    base = [bm.verts.new((r * 0.8 * math.cos(turn + 2 * math.pi * i / sides), r * 0.8 * math.sin(turn + 2 * math.pi * i / sides), 0)) for i in range(sides)]
    top = [bm.verts.new((r * math.cos(turn + 2 * math.pi * i / sides), r * math.sin(turn + 2 * math.pi * i / sides), h * (1 - tip) * rnd.uniform(0.92, 1.05))) for i in range(sides)]
    peak = bm.verts.new((r * 0.15, 0, h))
    bm.faces.new(base[::-1])
    for i in range(sides):
        j = (i + 1) % sides
        bm.faces.new((base[i], base[j], top[j], top[i]))
        bm.faces.new((top[i], top[j], peak))
    return _mesh(bm, mat, loc, rot, 1.0, bevel=0.015, smooth=False)


def blob(points, mat, loc=(0, 0, 0), rot=(0, 0, 0), scale=1.0, resolution=0.05):
    """Balls (x, y, z, r) that melt together."""
    mb = bpy.data.metaballs.new('blob')
    mb.resolution = mb.render_resolution = resolution
    mb.threshold = 0.35
    for x, y, z, r in points:
        e = mb.elements.new()
        e.co = (x, y, z)
        e.radius = r * 1.45
    o = bpy.data.objects.new('blob%d' % len(bpy.data.objects), mb)
    bpy.context.scene.collection.objects.link(o)
    bpy.context.view_layer.update()
    me = bpy.data.meshes.new_from_object(o.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    bpy.data.objects.remove(o)
    me.materials.clear()
    me.shade_smooth()
    return _place(me, mat, loc, rot, scale)


def voxels(rows, colors, size=0.16, depth=None, loc=(0, 0, 0), rot=(0, 0, 0), bevel=0.012, layers=1):
    """A drawing out of letters as little cubes; colors maps a letter to a material."""
    h, w = len(rows), max(map(len, rows))
    for k in range(layers):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in colors:
                    with group(loc, rot):
                        box((size, depth or size, size), colors[ch], ((i - (w - 1) / 2) * size, k * size, ((h - 1) / 2 - j) * size), bevel=bevel)


def puffy(outline, depth, mat, loc=(0, 0, 0), rot=(90, 0, 0), scale=1.0, layers=14):
    """An outline (x, z) blown up like a balloon."""
    bm = bmesh.new()
    n = len(outline)
    rings = []
    for side in (1, -1):
        for i in range(layers):
            a = math.pi / 2 * i / layers
            k, d = math.cos(a) if side > 0 else math.sin(a), side * depth / 2 * (math.sin(a) if side > 0 else math.cos(a))
            if side < 0 and i == 0:
                continue
            rings.append([bm.verts.new((x * (k if side > 0 else k), y * k, d)) for x, y in outline])
    front, back = rings[:layers], rings[layers:]
    order = back + [front[0]] + front[1:]
    for a, b in zip(order, order[1:]):
        for i in range(n):
            bm.faces.new((a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]))
    bm.faces.new(order[0][::-1])
    bm.faces.new(order[-1])
    return _mesh(bm, mat, loc, rot, scale, angle=180)


def smooth_box(size, mat, loc=(0, 0, 0), rot=(0, 0, 0), levels=3, crease=0.0, scale=1.0):
    """A box melted into a cushion."""
    o = box(size, mat, loc, rot, bevel=0, scale=scale)
    m = o.modifiers.new('sub', 'SUBSURF')
    m.levels = m.render_levels = levels
    if crease:
        me = o.data
        attr = me.attributes.new('crease_edge', 'FLOAT', 'EDGE')
        for d in attr.data:
            d.value = crease
    o.data.shade_smooth()
    return o


# ---------------------------------------------------------------------------- outlines (x, z)

def star(points=5, outer=1.0, inner=0.45, turn=90):
    out = []
    for i in range(points * 2):
        r = outer if i % 2 == 0 else inner
        a = math.radians(turn) + math.pi * i / points
        out.append((r * math.cos(a), r * math.sin(a)))
    return out


def burst(points=11, outer=1.0, inner=0.62, seed=1):
    """The jagged star of a comic."""
    rnd = random.Random(seed)
    out = []
    for i in range(points * 2):
        r = outer * rnd.uniform(0.82, 1.08) if i % 2 == 0 else inner * rnd.uniform(0.9, 1.08)
        a = math.pi * (i + rnd.uniform(-0.18, 0.18)) / points
        out.append((r * math.cos(a) * 1.25, r * math.sin(a)))
    return out


def circle(r=1.0, n=64, squeeze=1.0):
    return [(r * math.cos(2 * math.pi * i / n), r * squeeze * math.sin(2 * math.pi * i / n)) for i in range(n)]


def heart(size=1.0, n=80):
    out = []
    for i in range(n):
        t = 2 * math.pi * i / n
        out.append((size * 0.0625 * 16 * math.sin(t) ** 3, size * 0.0625 * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))))
    return out


def rounded(w, h, r, n=8):
    out = []
    for cx, cy, a0 in ((w / 2 - r, h / 2 - r, 0), (-w / 2 + r, h / 2 - r, 90), (-w / 2 + r, -h / 2 + r, 180), (w / 2 - r, -h / 2 + r, 270)):
        for i in range(n + 1):
            a = math.radians(a0 + 90 * i / n)
            out.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return out


BOLT = [(0.12, 1.0), (-0.5, -0.12), (-0.05, -0.12), (-0.22, -1.0), (0.52, 0.2), (0.06, 0.2), (0.42, 1.0)]
ARROW_UP = [(0, 0.8), (0.72, 0.05), (0.3, 0.05), (0.3, -0.75), (-0.3, -0.75), (-0.3, 0.05), (-0.72, 0.05)]


# ---------------------------------------------------------------------------- effects

def sparks(n, mat, center=(0, 0, 0), spread=1.4, size=0.016, seed=0, streak=13.0, up=0.0, inner=0.35):
    """Glowing streaks that fly away from a point."""
    rnd = random.Random(seed)
    c = Vector(center)
    for _ in range(n):
        d = Vector((rnd.gauss(0, 1), rnd.gauss(0, 0.6), rnd.gauss(0, 1) + up)).normalized()
        a = spread * (inner + (1 - inner) * rnd.random())
        s = size * rnd.uniform(0.5, 1.2)
        capsule(c + d * a, c + d * (a + s * streak * rnd.uniform(0.4, 1.4)), s, mat, s * 0.3)


def dust(n, mat, center=(0, 0, 0), spread=(2.2, 1.0, 1.1), size=0.03, seed=0):
    rnd = random.Random(seed)
    for _ in range(n):
        ball(size * rnd.uniform(0.4, 1.3), mat, [center[i] + rnd.uniform(-1, 1) * spread[i] for i in range(3)], detail=12)


def debris(n, mats, center=(0, 0, 0), spread=1.4, size=0.12, seed=0, flat=1.0, up=0.2, inner=0.4):
    rnd = random.Random(seed)
    for i in range(n):
        d = Vector((rnd.gauss(0, 1), rnd.gauss(0, 0.5), rnd.gauss(0, 0.8) + up)).normalized() * spread * (inner + (1 - inner) * rnd.random())
        p = Vector(center) + d
        s = size * rnd.uniform(0.4, 1.3)
        p.z = max(p.z, FLOOR + s * 0.6)
        stone(s, rnd.choice(mats), p, seed=seed * 100 + i, scale=(1, 1, flat), rot=[rnd.uniform(0, 360) for _ in range(3)], detail=2)


def waves(mat, center=(0, 0, 0), radii=(0.9, 1.25, 1.6), r=0.018, rot=(90, 0, 0)):
    """Rings of sound."""
    for i, R in enumerate(radii):
        ring(R, r * (1 - i * 0.18), mat, center, rot)


def arcs(mat, center=(0, 0, 0), radii=(0.5, 0.75, 1.0), half=35, turn=0, r=0.03, y=0.0):
    """Parts of circles, like the sound symbol of a speaker."""
    for R in radii:
        pts = [(center[0] + R * math.cos(math.radians(turn + a)), center[1] + y, center[2] + R * math.sin(math.radians(turn + a))) for a in range(-half, half + 1, max(1, half // 6))]
        tube(pts, r, mat)


# ---------------------------------------------------------------------------- the stage

def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    _materials.clear()
    _stack[:] = [Matrix.Identity(4)]
    _font[0] = None


def use_font(path):
    _font[0] = bpy.data.fonts.load(path)


def _light(loc, target, size, energy, color):
    d = bpy.data.lights.new('light', 'AREA')
    d.shape = 'DISK'
    d.size, d.energy, d.color = size, energy, lin(color)[:3]
    o = bpy.data.objects.new('light', d)
    o.location = loc
    o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.scene.collection.objects.link(o)


def stage(near, far, rim=None, rim2=None, key=1.0, glow_at=(0.0, 0.7), dots=26, seed=3, floor_rough=0.22, wall=1.0):
    """near: color of the glow behind the object, far: color of the dark edges."""
    rim, rim2 = rim or near, rim2 or mix(near, '#b48cff', 0.6)
    s = bpy.context.scene
    w = bpy.data.worlds.new('world')
    s.world = w
    w.use_nodes = True
    bg = next(n for n in w.node_tree.nodes if n.type == 'BACKGROUND')
    bg.inputs['Color'].default_value = lin(mix(far, '#8a6cff', 0.35))
    bg.inputs['Strength'].default_value = 0.6

    # floor and wall in one piece
    bm = bmesh.new()
    line = [(-14, FLOOR), (2.2, FLOOR)] + [(2.2 + 4 * math.sin(math.pi / 2 * i / 24), FLOOR + 4 * (1 - math.cos(math.pi / 2 * i / 24))) for i in range(1, 25)] + [(6.2, 14)]
    rows = [[bm.verts.new((x, y, z)) for x in (-22, 22)] for y, z in line]
    for a, b in zip(rows, rows[1:]):
        bm.faces.new((a[0], a[1], b[1], b[0]))

    def setup(b, n, l):
        coord = n.new('ShaderNodeTexCoord')
        m = n.new('ShaderNodeMapping')
        m.inputs['Location'].default_value = (-glow_at[0] / 4.6, -5.0 / 7.5, -glow_at[1] / 3.4)
        m.inputs['Scale'].default_value = (1 / 4.6, 1 / 7.5, 1 / 3.4)
        g = n.new('ShaderNodeTexGradient')
        g.gradient_type = 'SPHERICAL'
        ramp = n.new('ShaderNodeValToRGB')
        ramp.color_ramp.interpolation = 'EASE'
        e = ramp.color_ramp.elements
        e[0].position, e[0].color = 0.0, lin(mix(far, '#07040d', 0.35))
        e[1].position, e[1].color = 1.0, lin(near)
        mid = e.new(0.42)
        mid.color = lin(mix(far, near, 0.28))
        l.new(coord.outputs['Object'], m.inputs['Vector'])
        l.new(m.outputs['Vector'], g.inputs['Vector'])
        l.new(g.outputs['Fac'], ramp.inputs['Fac'])
        l.new(ramp.outputs['Color'], b.inputs['Emission Color'])
        b.inputs['Emission Strength'].default_value = 0.85 * wall
        b.inputs['Base Color'].default_value = lin(mix(far, '#000000', 0.35))
        b.inputs['Roughness'].default_value = floor_rough
        b.inputs['Specular IOR Level'].default_value = 0.6
    _stack.append(Matrix.Identity(4))
    _mesh(bm, _principled(('stage', near, far, seed), setup), (0, 0, 0), (0, 0, 0), 1.0, angle=60)

    # blurry lights far away
    rnd = random.Random(near + far + str(seed))
    for _ in range(dots):
        ball(rnd.uniform(0.02, 0.06), glow(rnd.choice((near, rim2, '#ffffff')), 5), (rnd.uniform(-4.4, 4.4), rnd.uniform(2.6, 4.2), rnd.uniform(0.1, 3.4)), detail=12)
    _stack.pop()

    _light((-3.6, -4.2, 4.6), (0, 0, 0), 3.2, 420 * key, '#fff4ea')
    _light((4.4, 2.2, 2.2), (0, 0, 0), 1.8, 520, rim)
    _light((-4.6, 2.4, 0.8), (0, 0, 0), 1.8, 380, rim2)
    _light((2.6, -7, 1.4), (0, 0, 0), 5.0, 170 * key, '#d9ccff')
    _light((0, -1, 6), (0, 0, 0), 4.0, 160 * key, '#ffffff')


def camera(target=(0, 0, -0.1), distance=9.0, height=1.5, side=0.0, lens=62, blur=1.6):
    s = bpy.context.scene
    d = bpy.data.cameras.new('camera')
    d.lens = lens
    d.dof.use_dof = True
    d.dof.aperture_fstop = blur
    o = bpy.data.objects.new('camera', d)
    t = Vector(target)
    o.location = (t.x + side, t.y - distance, t.z + height)
    o.rotation_euler = (t - o.location).to_track_quat('-Z', 'Y').to_euler()
    d.dof.focus_distance = (t - o.location).length - 0.4
    s.collection.objects.link(o)
    s.camera = o


def render(path, width=768, height=432, samples=16):
    s = bpy.context.scene
    s.render.engine = 'CYCLES'
    c = s.cycles
    c.device = 'CPU'
    c.samples = samples
    c.use_adaptive_sampling = True
    c.adaptive_threshold = 0.04
    c.use_denoising = True
    c.max_bounces = 7
    c.diffuse_bounces = 2
    c.glossy_bounces = 4
    c.transmission_bounces = 7
    c.caustics_reflective = c.caustics_refractive = False
    c.sample_clamp_indirect = 6
    s.view_settings.view_transform = 'AgX'
    s.view_settings.look = 'AgX - Medium High Contrast'
    s.view_settings.exposure = 0.35
    s.render.resolution_x, s.render.resolution_y = width, height
    s.render.image_settings.file_format = 'PNG'
    s.render.filepath = path
    bpy.ops.render.render(write_still=True)

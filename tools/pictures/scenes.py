"""The places behind the crosshair preview, and the glowing backgrounds of the library cards."""
import math
import random

import bmesh
import bpy
from mathutils import noise

import kit
from kit import *

PLACES, CARDS = {}, {}


def place(f):
    PLACES[f.__name__] = f
    return f


# ---------------------------------------------------------------- tools

def sky(*colors):
    """Colors from below the horizon to the top, evenly spread over the part of the sky that is visible."""
    s = bpy.context.scene
    w = bpy.data.worlds.new('sky')
    s.world = w
    w.use_nodes = True
    n, l = w.node_tree.nodes, w.node_tree.links
    bg = next(x for x in n if x.type == 'BACKGROUND')
    coord, sep, ramp = n.new('ShaderNodeTexCoord'), n.new('ShaderNodeSeparateXYZ'), n.new('ShaderNodeValToRGB')
    l.new(coord.outputs['Generated'], sep.inputs[0])
    l.new(sep.outputs['Z'], ramp.inputs['Fac'])
    l.new(ramp.outputs['Color'], bg.inputs['Color'])
    e = ramp.color_ramp.elements
    e[0].position, e[0].color = 0, lin(colors[0])
    e[1].position, e[1].color = .3, lin(colors[-1])
    for i, c in enumerate(colors[1:-1], 1):
        e.new(.3 * i / (len(colors) - 1)).color = lin(c)


def sun(direction, energy, color, soft=4):
    d = bpy.data.lights.new('sun', 'SUN')
    d.energy, d.color, d.angle = energy, lin(color)[:3], math.radians(soft)
    o = bpy.data.objects.new('sun', d)
    o.rotation_euler = Vector(direction).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.scene.collection.objects.link(o)


def height(x, y, seed, size=6.0, amount=1.0):
    return noise.fractal(Vector((x / size + seed * 7.3, y / size, seed * 3.1)), 1.0, 2.0, 3) * amount


def ground(f, mat, x=(-16, 16), y=(-9, 34), step=.4):
    bm = bmesh.new()
    nx, ny = int((x[1] - x[0]) / step), int((y[1] - y[0]) / step)
    rows = [[bm.verts.new((x[0] + i * step, y[0] + j * step, f(x[0] + i * step, y[0] + j * step))) for i in range(nx + 1)] for j in range(ny + 1)]
    for a, b in zip(rows, rows[1:]):
        for i in range(nx):
            bm.faces.new((a[i], a[i + 1], b[i + 1], b[i]))
    return kit._mesh(bm, mat, (0, 0, 0), (0, 0, 0), 1.0, angle=180)


def cloud(at, size, mat, seed=0):
    r = random.Random(seed)
    for i in range(7):
        t = i / 6 * 2 - 1
        ball(size * (.62 - .34 * abs(t)) * r.uniform(.85, 1.15), mat, (at[0] + t * size * 1.25, at[1] + r.uniform(-.2, .2), at[2] + r.uniform(-.05, .14) * size), detail=24)


def look(target=(0, 6, .55), distance=13.5, up=.95, lens=34, blur=14):
    camera(target, distance, up, 0, lens, blur)


# ---------------------------------------------------------------- places

@place
def plains():
    sky('#ffe6cf', '#cfe4ff', '#8fc0ff', '#5b9cff', '#3d7df0')
    sun((.75, .5, -.62), 4.2, '#ffe9c4')
    hill = lambda x, y: height(x, y, 1, 7, .75) + max(0, y - 8) * .045 - 1 + max(0, abs(x) - 5) * .05
    ground(hill, matte('#6fc244'))
    r = random.Random(5)
    trunk, leaves = matte('#8a5a35'), [soft(c) for c in ('#3f9d3d', '#58b445', '#79c74b')]
    for x, y, s in ((-5.6, 5, 1.25), (-7.6, 9, 1.4), (6.3, 6.5, 1.35), (8.8, 11, 1.6), (4.4, 15, 1.3), (-3.4, 17, 1.4), (-10.5, 16, 1.7), (1.3, 22, 1.4), (12, 18, 1.8)):
        z = hill(x, y)
        rod(.13 * s, 1.1 * s, trunk, (x, y, z + .5 * s), r2=.1 * s)
        for dx, dz, q in ((0, 1.45, .72), (-.42, 1.2, .48), (.42, 1.22, .5), (.08, 1.95, .46)):
            ball(q * s, r.choice(leaves), (x + dx * s, y + r.uniform(-.2, .2), z + dz * s), detail=24)
    for i in range(170):
        x, y = r.uniform(-9, 9), r.uniform(-5.5, 9)
        capsule((x, y, hill(x, y) - .05), (x + r.uniform(-.06, .06), y, hill(x, y) + r.uniform(.1, .24)), .018, leaves[i % 3])
    for i in range(46):
        x, y = r.uniform(-8, 8), r.uniform(-5, 7)
        ball(.055, soft(r.choice(('#ffffff', '#ffd23f', '#ff7ab8', '#b68cff'))), (x, y, hill(x, y) + .13), detail=12)
    white = soft('#ffffff')
    cloud((-6.5, 26, 7.6), 1.9, white, 1)
    cloud((5.6, 28, 9.1), 2.3, white, 2)
    cloud((12.5, 30, 6.4), 1.7, white, 3)
    look()


@place
def cave():
    sky('#0c0a1c', '#15122e', '#0b0918')
    dark, light = rock('#55506e', scale=1.4), rock('#77709a', scale=1.8)
    floor = lambda x, y: height(x, y, 4, 3.4, .5) - 1.1 + (abs(x) / 5.5) ** 3 * .6
    ground(floor, dark, (-12, 12), (-8, 20), .3)
    ground(lambda x, y: 5.2 - (abs(x) / 6.5) ** 2.4 * 1.8 + height(x, y, 9, 3, 1.1) - max(0, y) * .05, dark, (-12, 12), (-8, 20), .3)
    r = random.Random(8)
    for i in range(26):
        s = -1 if i % 2 else 1
        stone(r.uniform(1.1, 2.1), r.choice((dark, light)), (s * r.uniform(5.4, 8.5), r.uniform(-2, 17), r.uniform(-1, 4)), seed=i)
    for i in range(16):
        x, y, q = r.uniform(-5, 5), r.uniform(1, 15), r.uniform(.6, 1.7)
        rod(.02, q, light, (x, y, 4.3 - y * .05 - q / 2 + .5), (180, 0, 0), r2=.24)
    for i, c in enumerate(('#2ee6d6', '#a45cff', '#2ee6d6', '#ff5cc8', '#5c8cff')):
        x, y = ((-3.6, 5), (3.9, 4), (4.6, 10), (-4.6, 11), (.6, 14))[i]
        m = jelly(c, .55)
        for k in range(6):
            a = r.uniform(-32, 32)
            crystal(r.uniform(.12, .24), r.uniform(.7, 1.7), m, (x + r.uniform(-.5, .5), y + r.uniform(-.3, .3), floor(x, y) + .3), (r.uniform(-18, 18), a, 0), seed=k)
        kit._light((x, y - .6, floor(x, y) + 1.4), (x, y + 2, 0), .8, 230, c)
    dust(40, glow('#bff8ff', 4), (0, 5, 1.6), (5, 5, 1.8), .025, 3)
    kit._light((0, -7, 3), (0, 6, .5), 4, 420, '#8f86d8')
    kit._light((0, 17, 3.5), (0, 8, 0), 3, 900, '#4a6cff')
    look()


@place
def snow():
    sky('#f3e6ff', '#e8dcff', '#a9c4ff', '#6f97ee', '#4f78dc')
    sun((-.7, .45, -.5), 3.2, '#ffe6d6')
    hill = lambda x, y: height(x, y, 12, 6, .7) - 1 + max(0, y - 7) * .06 + max(0, abs(x) - 5) * .08
    ground(hill, soft('#f4f7ff'))
    r = random.Random(3)
    trunk, green, white = matte('#6d4a37'), [matte(c) for c in ('#2f7568', '#3b8a72')], soft('#ffffff')
    for x, y, s in ((-5.2, 4, 1.35), (-7.7, 8, 1.7), (5.8, 5, 1.5), (8.6, 9, 1.9), (3.5, 14, 1.5), (-3.2, 15, 1.6), (-11, 15, 2.1), (.9, 21, 1.8), (12.5, 16, 2.2)):
        z = hill(x, y)
        rod(.12 * s, .6 * s, trunk, (x, y, z + .2 * s))
        for k in range(4):
            q = 1 - k * .2
            lathe([(0, .62 * q), (.2 * q, .3 * q), (.78 * q, -.18 * q), (0, -.1 * q)], green[k % 2], (x, y, z + (.75 + k * .47) * s), (0, 0, 0), s, 14)
            lathe([(0, .66 * q), (.22 * q, .33 * q), (.55 * q, .06 * q), (.4 * q, .08 * q), (0, .2 * q)], white, (x, y, z + (.765 + k * .47) * s), (0, 0, 0), s, 14)
    dust(110, glow('#ffffff', 2.5), (0, 3, 2), (7, 6, 2.6), .03, 6)
    for i in range(9):
        ball(r.uniform(.2, .5), white, (r.uniform(-7, 7), r.uniform(-3, 5), -1.05), scale=(1.5, 1.2, .7))
    look()


@place
def nether():
    sky('#ff5a1f', '#a3210f', '#4a0c12', '#240710')
    dark, red = rock('#6b2430', scale=1.5), rock('#8e3036', scale=1.8)
    lake = lambda x, y: math.exp(-((x - math.sin(y * .35) * 1.6) / 2.4) ** 2)
    floor = lambda x, y: height(x, y, 6, 3.6, .6) - .75 - lake(x, y) * 1.0 + (abs(x) / 7) ** 2 * .6
    ground(floor, dark, (-14, 14), (-8, 26), .3)
    ground(lambda x, y: -1.2, fire('#ffc23a', '#ff3a06', 2.6, .8), (-14, 14), (-8, 26), 2)
    r = random.Random(11)
    for i in range(22):
        s = -1 if i % 2 else 1
        stone(r.uniform(.8, 2.4), r.choice((dark, red)), (s * r.uniform(5.2, 10), r.uniform(-1, 22), r.uniform(-1, 2.8)), seed=i + 30)
    ground(lambda x, y: 6.4 - (abs(x) / 8) ** 2 * 1.4 + height(x, y, 2, 3, 1.3), red, (-14, 14), (-4, 26), .4)
    for x, y, q in ((-3.4, 9, 2.2), (3.6, 11, 2.7), (-1.2, 17, 2), (6, 7, 1.8), (-6.2, 6, 1.6)):
        for k in range(5):
            stone(r.uniform(.3, .55), glow('#ff9a2e', 1.9), (x + r.uniform(-.5, .5), y, 5.3 - q * .5 + r.uniform(-.4, .4)), seed=k)
    sparks(70, glow('#ffb347', 6), (0, 5, 1.2), 4.5, .02, 5, 2.2, 1.2)
    kit._light((0, 6, -.4), (0, 6, 5), 5, 1500, '#ff6a1f')
    kit._light((0, -7, 3.4), (0, 6, .5), 4, 380, '#ff9a6a')
    look()


@place
def end():
    sky('#160b2e', '#25104a', '#140a2c', '#0a0618')
    pale, dark = rock('#e6e2a6', scale=1.7, bump=.35), gloss('#2a1c48', .22)
    hill = lambda x, y: height(x, y, 21, 5, .5) - 1
    ground(lambda x, y: hill(x, y) - (max(0, math.hypot(x / 1.35, y - 2) - 7.4) ** 1.7) * 1.4, pale, (-14, 14), (-9, 14), .3)
    r = random.Random(2)
    purple = gloss('#8b4dff', .25)
    for x, y, h in ((-6.4, 5.5, 4.4), (6.7, 6.2, 5.2), (-3.4, 8.2, 3.2)):
        rod(.62, h, dark, (x, y, hill(x, y) + h / 2 - .2), (0, 0, r.uniform(0, 60)), .05, steps=6)
        crystal(.26, .85, glow('#ff6ae8', 1.6), (x, y, hill(x, y) + h - .1), sides=6)
        kit._light((x, y - .9, h - .5), (x, y, h - 1), .5, 130, '#ff8cf0')
    for x, y in ((3.6, 3.2), (-4.4, 2.4), (2.1, 7.6)):
        z = hill(x, y)
        a = (x, y, z)
        for k in range(4):
            b = (a[0] + r.uniform(-.34, .34), a[1], a[2] + r.uniform(.4, .6))
            capsule(a, b, .085, purple)
            c = (b[0] + r.choice((-1, 1)) * r.uniform(.3, .5), b[1], b[2] + r.uniform(.2, .45))
            capsule(b, c, .065, purple)
            ball(.15, soft('#e9c8ff'), c, detail=16)
            a = b
    for x, y, z, q in ((-9, 20, 2.6, 2.3), (8.5, 23, 4.2, 2.8), (.5, 27, 5.4, 2)):
        stone(q, pale, (x, y, z), seed=int(x + 40), scale=(1.4, 1, .42))
        crystal(q * .3, q * 1.1, purple, (x, y, z + q * .4), (0, r.uniform(-8, 8), 0))
    dust(150, glow('#ffffff', 5), (0, 27, 7.5), (22, 1, 7.5), .045, 9)
    dust(34, glow('#d8b3ff', 5), (0, 3, 1), (6, 5, 1.6), .026, 4)
    kit._light((-6, -5, 7), (0, 3, -1), 4, 1500, '#cbb8ff')
    kit._light((7, 9, 6), (0, 3, -1), 4, 1100, '#ff9df2')
    kit._light((0, 14, -1), (0, 24, 4), 6, 2600, '#b9a2ff')
    look()


# ---------------------------------------------------------------- cards: only light

for i, (near, far) in enumerate((('#8f6bff', '#1a0d3c'), ('#ff6bd0', '#2c0d3a'), ('#4fb8ff', '#0b1a48'), ('#2fd9c4', '#07263c'), ('#ff8a5c', '#33101f'),
                                 ('#ffce5c', '#33200f'), ('#7fe06b', '#0d2a26'), ('#ff5c7a', '#300c22'), ('#c9c4ff', '#1b1838'), ('#5c6bff', '#0c0f42'))):
    CARDS[f'card{i}'] = lambda near=near, far=far, i=i: (stage(near, far, seed=i, dots=20, wall=.72), camera())

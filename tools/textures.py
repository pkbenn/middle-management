#!/usr/bin/env python3
"""
Draws every Middle Management texture from code, so the look stays consistent and easy to tweak.

    python3 tools/textures.py          (needs Pillow: pip install pillow)

Everything is shaded the same way: light comes from the top left, so top/left edges get a highlight, bottom/right
edges a shadow, recessed parts (screens, slots) get the opposite, and flat areas get a little noise and a soft
vertical gradient so nothing reads as a flat fill.
"""
import math
import os
import random
import zlib

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets',
                    'middlemanagement', 'textures')

# ------------------------------------------------------------------ palette
BEIGE = (198, 188, 158)
BEIGE_DARK = (150, 140, 112)
STEEL = (152, 158, 166)
DARK_STEEL = (74, 78, 88)
PLASTIC = (56, 60, 68)
COMPANY = (96, 178, 226)      # the company's light blue
COMPANY_DARK = (46, 110, 160)
TEAL = (70, 220, 210)
SCREEN_GREEN = (100, 255, 150)
GOOP = (240, 237, 226)
HAZARD = (236, 190, 40)
BLACK = (20, 20, 24)


def clamp(v):
    return max(0, min(255, int(round(v))))


def lit(c, d):
    """Lighten (d > 0) or darken (d < 0) a color. Hue-shifted like painted pixel art: highlights go a little warm,
    shadows a little cool, so shading reads as light instead of as grey."""
    k = (1.0, 0.97, 0.86) if d >= 0 else (1.08, 1.0, 0.86)
    return tuple(clamp(c[i] + d * k[i]) for i in range(3)) + ((c[3],) if len(c) == 4 else ())


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Tex:
    def __init__(self, w=16, h=16, seed=0):
        self.w, self.h = w, h
        self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        self.px = self.im.load()
        self.rng = random.Random(seed)

    # -- basic access
    def get(self, x, y):
        return self.px[x, y]

    def set(self, x, y, c, a=255):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[x, y] = tuple(c[:3]) + ((c[3],) if len(c) == 4 else (a,))

    def opaque(self, x, y):
        return 0 <= x < self.w and 0 <= y < self.h and self.px[x, y][3] > 0

    def adjust(self, x, y, d):
        if self.opaque(x, y):
            self.px[x, y] = lit(self.px[x, y], d)

    def blend(self, x, y, c, t):
        if 0 <= x < self.w and 0 <= y < self.h:
            p = self.px[x, y]
            if p[3] == 0:
                self.px[x, y] = tuple(c[:3]) + (clamp(255 * t),)
            else:
                self.px[x, y] = mix(p, c, t) + (p[3],)

    # -- areas (all rectangles inclusive)
    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, c)

    def vgrad(self, x0, y0, x1, y1, top, bottom):
        for y in range(y0, y1 + 1):
            t = (y - y0) / max(1, y1 - y0)
            for x in range(x0, x1 + 1):
                self.set(x, y, mix(top, bottom, t))

    def noise(self, x0, y0, x1, y1, amt):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.adjust(x, y, self.rng.randint(-amt, amt))

    def brushed(self, x0, y0, x1, y1, amt=6):
        """Horizontal streaks, like brushed metal."""
        for y in range(y0, y1 + 1):
            row = self.rng.randint(-amt, amt)
            for x in range(x0, x1 + 1):
                self.adjust(x, y, row + self.rng.randint(-2, 2))

    def bevel(self, x0, y0, x1, y1, hi=26, lo=-34, inner=True):
        """Raised edge: highlight on top/left, shadow on bottom/right."""
        for x in range(x0, x1 + 1):
            self.adjust(x, y0, hi)
            self.adjust(x, y1, lo)
        for y in range(y0 + 1, y1):
            self.adjust(x0, y, hi)
            self.adjust(x1, y, lo)
        if inner and x1 - x0 > 3 and y1 - y0 > 3:
            for x in range(x0 + 1, x1):
                self.adjust(x, y0 + 1, hi // 3)
                self.adjust(x, y1 - 1, lo // 3)
            for y in range(y0 + 2, y1 - 1):
                self.adjust(x0 + 1, y, hi // 3)
                self.adjust(x1 - 1, y, lo // 3)

    def inset(self, x0, y0, x1, y1, hi=22, lo=-30):
        """Recessed edge: shadow on top/left, highlight on bottom/right, drawn just outside the area."""
        for x in range(x0 - 1, x1 + 2):
            self.adjust(x, y0 - 1, lo)
            self.adjust(x, y1 + 1, hi)
        for y in range(y0, y1 + 1):
            self.adjust(x0 - 1, y, lo)
            self.adjust(x1 + 1, y, hi)

    def inner_shadow(self, x0, y0, x1, y1, d=-24):
        """Shadow cast into a recess from its top and left edges."""
        for x in range(x0, x1 + 1):
            self.adjust(x, y0, d)
        for y in range(y0 + 1, y1 + 1):
            self.adjust(x0, y, d)

    def glow(self, cx, cy, r, c, strength=0.6):
        """Soft additive-looking glow around a point."""
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                d = math.hypot(x - cx, y - cy)
                if d <= r:
                    self.blend(x, y, c, strength * (1 - d / r) ** 1.5)

    def screw(self, x, y):
        self.set(x, y, lit(self.get(x, y), -40))
        self.adjust(x - 1, y - 1, 22)

    def scanlines(self, x0, y0, x1, y1, d=-7):
        for y in range(y0, y1 + 1, 2):
            for x in range(x0, x1 + 1):
                self.adjust(x, y, d)

    def glare(self, x0, y0, length, d=26):
        for i in range(length):
            self.adjust(x0 + i, y0 + length - 1 - i, d)
            self.adjust(x0 + i + 1, y0 + length - 1 - i, d // 2)

    # -- item helpers
    def outline(self, d=-70, min_alpha=1):
        """Darkens the outermost opaque pixels so the item reads against any background: harder on the bottom and right,
        where the shadow side is, softer on the lit top and left."""
        edge = []
        for y in range(self.h):
            for x in range(self.w):
                if not self.opaque(x, y):
                    continue
                lit_side = not self.opaque(x - 1, y) or not self.opaque(x, y - 1)
                dark_side = not self.opaque(x + 1, y) or not self.opaque(x, y + 1)
                if dark_side:
                    edge.append((x, y, d * 6 // 5))
                elif lit_side:
                    edge.append((x, y, d * 3 // 4))
        for x, y, k in edge:
            self.adjust(x, y, k)

    def light_from_top_left(self, hi=22, lo=-26):
        """Highlights opaque pixels with empty space up/left and shades ones with empty space down/right, then a softer
        second ring one pixel further in, so shapes read as rounded instead of as flat cut-outs with a rim."""
        def empty(x, y):
            return not self.opaque(x, y)
        ring1_hi, ring1_lo, ring2_hi, ring2_lo = [], [], [], []
        for y in range(self.h):
            for x in range(self.w):
                if not self.opaque(x, y):
                    continue
                if empty(x - 1, y) or empty(x, y - 1):
                    ring1_hi.append((x, y))
                elif empty(x + 1, y) or empty(x, y + 1):
                    ring1_lo.append((x, y))
                elif empty(x - 2, y) or empty(x, y - 2) or empty(x - 1, y - 1):
                    ring2_hi.append((x, y))
                elif empty(x + 2, y) or empty(x, y + 2) or empty(x + 1, y + 1):
                    ring2_lo.append((x, y))
        for x, y in ring1_hi:
            self.adjust(x, y, hi)
        for x, y in ring1_lo:
            self.adjust(x, y, lo)
        for x, y in ring2_hi:
            self.adjust(x, y, hi * 2 // 5)
        for x, y in ring2_lo:
            self.adjust(x, y, lo * 2 // 5)

    def save(self, rel):
        path = os.path.join(ROOT, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        self.im.save(path)


def shaded_panel(t, x0, y0, x1, y1, base, noise=5, grad=8, bevel=True, brushed=False):
    """A lit panel: light falls from the top left (mostly from above), the surface is mottled in small clusters like real
    painted metal or plastic rather than per-pixel static, and the far corner sits in a little ambient shadow."""
    w, h = max(1, x1 - x0), max(1, y1 - y0)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            k = 0.3 * (x - x0) / w + 0.7 * (y - y0) / h
            t.set(x, y, lit(base, round(grad - 2 * grad * k)))
    if brushed:
        t.brushed(x0, y0, x1, y1)
    else:
        cells = {}
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                cell = ((x - x0) // 2, (y - y0) // 2)
                if cell not in cells:
                    cells[cell] = t.rng.randint(-noise, noise)
                t.adjust(x, y, cells[cell] * 2 // 3 + t.rng.randint(-(noise // 2), noise // 2))
    if bevel:
        t.bevel(x0, y0, x1, y1)
        t.adjust(x0, y0, 10)
        t.adjust(x1, y1, -10)
        if w > 6 and h > 6:
            for i in range(3):
                t.adjust(x1 - 1 - i, y1 - 1, -4)
                t.adjust(x1 - 1, y1 - 1 - i, -4)


def casing(seed, base=BEIGE, brushed=False):
    t = Tex(seed=seed)
    shaded_panel(t, 0, 0, 15, 15, base, brushed=brushed)
    return t


# ------------------------------------------------------------------ blocks
def terminal_side():
    t = casing(1)
    for y in (5, 7, 9, 11):
        t.rect(4, y, 11, y, lit(BEIGE, -78))
        for x in range(4, 12):
            t.adjust(x, y + 1, 16)
        t.adjust(3, y, -20)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        t.screw(x, y)
    t.save('block/terminal_side.png')


def terminal_top():
    t = casing(2)
    t.rect(3, 3, 12, 12, lit(BEIGE, -6))
    t.noise(3, 3, 12, 12, 4)
    t.inset(3, 3, 12, 12)
    for y in range(5, 11, 2):
        for x in range(5, 11, 2):
            t.set(x, y, lit(BEIGE, -60))
            t.adjust(x + 1, y + 1, 12)
    t.save('block/terminal_top.png')


def crt(t, x0, y0, x1, y1, top, bottom, text, text_lines, cursor=True):
    t.vgrad(x0, y0, x1, y1, top, bottom)
    t.inset(x0, y0, x1, y1, hi=18, lo=-40)
    for i, (y, length) in enumerate(text_lines):
        for x in range(x0 + 1, min(x1, x0 + 1 + length)):
            t.set(x, y, text)
            t.blend(x, y - 1, text, 0.18)
            t.blend(x, y + 1, text, 0.18)
        if cursor and i == len(text_lines) - 1:
            cx = x0 + 2 + length
            if cx < x1:
                t.set(cx, y, lit(text, 40))
                t.set(cx, y - 1, lit(text, 10))
    t.scanlines(x0, y0, x1, y1)
    t.glare(x0, y0, 3)


def desk_computer_front():
    t = casing(3)
    t.rect(2, 2, 13, 10, lit(BEIGE, -26))
    t.bevel(2, 2, 13, 10, hi=-18, lo=20, inner=False)
    crt(t, 3, 3, 12, 9, (14, 52, 26), (6, 26, 14), SCREEN_GREEN, [(4, 6), (6, 8), (8, 4)])
    t.rect(3, 12, 6, 12, COMPANY)
    t.adjust(3, 12, 30)
    t.set(11, 12, (90, 230, 110))
    t.set(12, 12, (240, 90, 70))
    t.glow(11, 12, 1.6, (90, 255, 120), 0.35)
    for x in range(1, 15):
        t.adjust(x, 14, -10)
    t.save('block/desk_computer_front.png')


def hiring_terminal_front():
    t = casing(4)
    t.rect(1, 1, 14, 11, lit(BEIGE, -28))
    t.bevel(1, 1, 14, 11, hi=-18, lo=20, inner=False)
    crt(t, 2, 2, 13, 10, (10, 44, 58), (4, 20, 30), (120, 236, 255), [(3, 9), (5, 6), (7, 8), (9, 2)])
    # Keyboard ledge.
    t.rect(1, 13, 14, 14, lit(BEIGE, -10))
    for x in range(2, 14, 2):
        t.set(x, 13, lit(BEIGE, 24))
        t.set(x, 14, lit(BEIGE, -36))
    t.rect(6, 14, 9, 14, lit(BEIGE, 18))
    t.save('block/hiring_terminal_front.png')


def goop_dispenser_front():
    t = casing(5)
    # Company label band.
    t.rect(1, 1, 14, 3, COMPANY)
    t.bevel(1, 1, 14, 3, hi=30, lo=-30, inner=False)
    for x in (4, 5, 7, 9, 10, 11):
        t.set(x, 2, (240, 248, 255))
    # Window with Goop inside.
    t.vgrad(4, 5, 11, 9, GOOP, (214, 208, 190))
    t.inset(4, 5, 11, 9, hi=20, lo=-44)
    for x in range(4, 12):
        t.adjust(x, 5 + (x % 3 == 0), 10)
    t.glare(5, 5, 3, 30)
    # Nozzle.
    t.rect(7, 10, 8, 11, DARK_STEEL)
    t.adjust(7, 10, 30)
    t.set(7, 12, GOOP)
    # Drip tray.
    t.rect(3, 13, 12, 14, STEEL)
    t.bevel(3, 13, 12, 14, inner=False)
    t.set(12, 11, (100, 240, 120))
    t.glow(12, 11, 1.8, (100, 255, 130), 0.3)
    t.save('block/goop_dispenser_front.png')


def gel_shell(t, oy, base, hi, lo, alpha, rng):
    """
    The see-through outside of a slime-style block (round 15): a milky gel skin, thicker (more opaque) at the rim,
    lit from the top left, a little brighter at the top than the bottom, with a small gloss mark in the top-left
    corner and a couple of suspended bubbles. Drawn at rows oy..oy+15.
    """
    for y in range(16):
        for x in range(16):
            n = rng.choice((0, 0, 0, -5, -5, -10, 4)) + int(6 - y * 0.8)
            t.set(x, oy + y, lit(base, n), alpha + rng.randint(-6, 6))
    # Rim: the gel is thickest at the edge, so the border is denser; light top/left, shadow bottom/right.
    for i in range(16):
        t.set(i, oy, lit(hi, rng.choice((0, -4))), 236)
        t.set(0, oy + i, lit(hi, rng.choice((0, -4))), 236)
        t.set(i, oy + 15, lit(lo, rng.choice((0, 4))), 240)
        t.set(15, oy + i, lit(lo, rng.choice((0, 4))), 240)
    t.set(15, oy, mix(hi, lo, 0.5), 238)
    t.set(0, oy + 15, mix(hi, lo, 0.5), 238)
    # Inner bevel one pixel in: the far side of the rim catching the light the other way round.
    for i in range(1, 15):
        t.set(i, oy + 1, mix(base, hi, 0.45), alpha + 22)
        t.set(1, oy + i, mix(base, hi, 0.45), alpha + 22)
        t.set(i, oy + 14, mix(base, lo, 0.40), alpha + 26)
        t.set(14, oy + i, mix(base, lo, 0.40), alpha + 26)
    t.set(14, oy + 1, mix(base, mix(hi, lo, 0.5), 0.5), alpha + 22)
    t.set(1, oy + 14, mix(base, mix(hi, lo, 0.5), 0.5), alpha + 22)
    # Gloss: a small bright corner mark, like light on jelly.
    for x, y in ((2, 2), (3, 2), (2, 3)):
        t.set(x, oy + y, (255, 255, 255), 250)
    # Suspended bubbles.
    for bx, by in ((10, 5), (6, 10)):
        t.set(bx, oy + by, mix(hi, (255, 255, 255), 0.6), 215)


def gel_core(t, base, deep, rng, lumps=12):
    """The denser goop inside a slime-style block, seen through the shell. Only pixels 3..12 show (inner cube UV)."""
    for y in range(16):
        for x in range(16):
            t.set(x, y, lit(base, rng.choice((0, 0, -5, -10, 4))), 240)
    # Puffy lumps: light tops, soft shadows underneath.
    for _ in range(lumps):
        cx, cy, r = rng.uniform(3, 13), rng.uniform(3, 13), rng.uniform(1.6, 3.0)
        for y in range(int(cy - r - 2), int(cy + r + 3)):
            for x in range(int(cx - r - 2), int(cx + r + 3)):
                if not (0 <= x < 16 and 0 <= y < 16):
                    continue
                d = math.hypot(x - cx, y - cy)
                if d < r:
                    t.adjust(x, y, int(10 * (1 - d / r) - 4 * (y - cy) / r))
                elif d < r + 1.2 and y > cy:
                    t.blend(x, y, deep, 0.35)
    # The core's own edges, so it reads as a lump floating in the middle: light top/left, dark bottom/right.
    for i in range(3, 13):
        t.adjust(i, 3, 16)
        t.adjust(3, i, 12)
        t.blend(i, 12, deep, 0.6)
        t.blend(12, i, deep, 0.5)


def gel_model(name, particle=None):
    """A slime-style block model: a see-through shell around a smaller core, rendered translucent."""
    faces = lambda uv, tex, cull: {f: dict({'uv': uv, 'texture': tex}, **({'cullface': f} if cull else {}))
                                   for f in ('down', 'up', 'north', 'south', 'west', 'east')}
    model = {
        'parent': 'minecraft:block/block',
        'render_type': 'minecraft:translucent',
        'textures': {'particle': 'middlemanagement:block/%s_core' % name,
                     'shell': 'middlemanagement:block/%s' % name,
                     'core': 'middlemanagement:block/%s_core' % name},
        'elements': [
            {'from': [3, 3, 3], 'to': [13, 13, 13], 'faces': faces([3, 3, 13, 13], '#core', False)},
            {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces([0, 0, 16, 16], '#shell', True)},
        ],
    }
    import json
    path = os.path.join(ROOT, '..', 'models', 'block', '%s.json' % name)
    with open(path, 'w') as out:
        json.dump(model, out, indent=2)
        out.write('\n')


def goop_block():
    """Round 15: a white slime block. A milky gel shell with a denser lump of goop floating inside."""
    rng = random.Random(66)
    shell = Tex(seed=6)
    gel_shell(shell, 0, (250, 249, 245), (255, 255, 255), (200, 198, 192), 212, rng)
    shell.save('block/goop_block.png')
    core = Tex(seed=7)
    gel_core(core, (250, 248, 242), (176, 172, 162), rng)
    core.save('block/goop_block_core.png')
    gel_model('goop_block')


def filing_cabinet_front():
    t = casing(7, STEEL, brushed=True)
    for y0 in (1, 6, 11):
        y1 = y0 + 3
        t.bevel(1, y0, 14, y1, hi=28, lo=-36, inner=False)
        t.rect(6, y0 + 1, 9, y0 + 1, (232, 230, 220))
        t.adjust(6, y0 + 1, -18)
        t.rect(6, y0 + 2, 9, y0 + 2, (58, 62, 70))
        t.adjust(6, y0 + 2, 30)
        t.adjust(7, y0 + 2, 18)
        for x in range(6, 10):
            t.adjust(x, y0 + 3, -16)
    for y in (5, 10, 15):
        t.rect(1, y, 14, y, (78, 82, 92))
    t.save('block/filing_cabinet_front.png')


def filing_cabinet_side():
    t = casing(8, STEEL, brushed=True)
    for y in range(2, 14):
        t.adjust(7, y, -26)
        t.adjust(8, y, 18)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        t.screw(x, y)
    t.save('block/filing_cabinet_side.png')


def filing_cabinet_top():
    t = casing(9, lit(STEEL, 8), brushed=True)
    t.rect(3, 3, 12, 12, lit(STEEL, 2))
    t.brushed(3, 3, 12, 12)
    t.inset(3, 3, 12, 12, hi=14, lo=-18)
    t.save('block/filing_cabinet_top.png')


def hazard_ring(t, x0, y0, x1, y1):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if x in (x0, x1) or y in (y0, y1):
                c = HAZARD if ((x + y) // 2) % 2 == 0 else (34, 34, 38)
                t.set(x, y, c)


def elevator_top():
    t = Tex(seed=10)
    t.rect(0, 0, 15, 15, (138, 144, 152))
    t.noise(0, 0, 15, 15, 4)
    # Diamond tread.
    for y in range(1, 15):
        for x in range(1, 15):
            if (x + 2 * y) % 6 == 0 and y % 3 == 1:
                t.adjust(x, y, 34)
                t.adjust(x + 1, y + 1, -30)
    hazard_ring(t, 0, 0, 15, 15)
    # Up and down arrows.
    up = [(7, 3), (8, 3), (6, 4), (7, 4), (8, 4), (9, 4), (5, 5), (6, 5), (9, 5), (10, 5)]
    for x, y in up:
        t.set(x, y, (232, 244, 255))
        t.set(x, 15 - y, (232, 244, 255))
    for x, y in up:
        t.adjust(x + 1, y + 1, -40) if (x + 1, y + 1) not in up else None
        t.adjust(x + 1, 16 - y, -40) if (x + 1, 16 - y) not in [(a, 15 - b) for a, b in up] else None
    t.rect(7, 7, 8, 8, COMPANY)
    t.glow(7.5, 7.5, 2.5, COMPANY, 0.4)
    t.bevel(1, 1, 14, 14, hi=12, lo=-16, inner=False)
    t.save('block/elevator_top.png')


def elevator_side():
    t = casing(11, DARK_STEEL, brushed=True)
    for y in range(0, 3):
        for x in range(16):
            t.set(x, y, HAZARD if ((x + y) // 2) % 2 == 0 else (34, 34, 38))
    t.bevel(0, 0, 15, 15, inner=False)
    for x in (5, 10):
        for y in range(4, 15):
            t.adjust(x, y, -18)
            t.adjust(x + 1, y, 12)
    t.save('block/elevator_side.png')


def keycard_reader(on):
    t = casing(12, PLASTIC)
    t.rect(4, 1, 11, 3, lit(PLASTIC, -12))
    t.inset(5, 2, 10, 2, hi=14, lo=-20)
    led = (80, 255, 130) if on else (110, 26, 26)
    t.rect(5, 2, 10, 2, led)
    t.adjust(5, 2, 40)
    if on:
        t.glow(7.5, 2, 4, (90, 255, 140), 0.35)
    # Card slot.
    t.rect(7, 5, 8, 11, BLACK)
    t.inset(7, 5, 8, 11, hi=30, lo=-10)
    t.adjust(8, 11, 10)
    # Keypad.
    for x in (5, 7, 9, 11):
        for y in (13,):
            t.set(x - 1, y, lit(PLASTIC, 40))
            t.adjust(x - 1, y + 1, -20)
    status = (80, 255, 130) if on else (60, 64, 72)
    t.set(12, 13, status)
    t.save('block/keycard_reader_front_on.png' if on else 'block/keycard_reader_front.png')


def inbox_chute_front():
    t = casing(13, STEEL, brushed=True)
    t.rect(4, 1, 11, 3, COMPANY)
    t.bevel(4, 1, 11, 3, hi=30, lo=-30, inner=False)
    for x in (6, 8, 9):
        t.set(x, 2, (240, 248, 255))
    t.rect(2, 5, 13, 7, BLACK)
    t.inset(2, 5, 13, 7, hi=34, lo=-14)
    for x in range(2, 14):
        t.adjust(x, 8, 20)
    t.rect(4, 10, 11, 13, lit(STEEL, -40))
    t.inset(4, 10, 11, 13)
    t.rect(5, 12, 10, 13, (238, 236, 226))
    t.rect(5, 11, 9, 11, (226, 224, 214))
    t.adjust(10, 12, -20)
    t.save('block/inbox_chute_front.png')


def reclamation_unit_front():
    t = casing(14, DARK_STEEL, brushed=True)
    t.rect(3, 2, 12, 8, BLACK)
    t.inset(3, 2, 12, 8, hi=30, lo=-10)
    for y in (3, 5, 7):
        for x in range(3, 13):
            t.set(x, y, lit(DARK_STEEL, 20))
            t.adjust(x, y + 1, -8) if y + 1 <= 8 else None
        t.adjust(3, y, 24)
    # Goop gauge.
    t.rect(3, 10, 12, 11, BLACK)
    t.inset(3, 10, 12, 11, hi=24, lo=-10)
    t.rect(3, 10, 9, 11, GOOP)
    t.adjust(3, 10, 10)
    for x in range(3, 10):
        t.adjust(x, 11, -16)
    for x in range(16):
        for y in (13, 14):
            t.set(x, y, HAZARD if ((x + y) // 2) % 2 == 0 else (34, 34, 38))
    t.bevel(0, 0, 15, 15, inner=False)
    t.save('block/reclamation_unit_front.png')


def reclamation_unit_top():
    t = casing(15, DARK_STEEL, brushed=True)
    for r in range(6, 0, -1):
        c = lit(DARK_STEEL, -12 * (7 - r))
        t.rect(8 - r, 8 - r, 7 + r, 7 + r, c)
        t.adjust(8 - r, 8 - r, 10)
    for x in range(2, 14):
        t.set(x, 7, lit(STEEL, -10))
        t.adjust(x, 8, -10)
    for y in range(2, 14):
        t.set(7, y, lit(STEEL, -10))
        t.adjust(8, y, -10)
    t.inset(2, 2, 13, 13, hi=26, lo=-20)
    t.save('block/reclamation_unit_top.png')


def synthesizer_front():
    t = casing(16, DARK_STEEL, brushed=True)
    cx, cy = 7.5, 7.0
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 4.2 <= d < 5.6:
                t.set(x, y, lit(STEEL, int(20 * ((cy - y) / 5.6))))
            elif d < 4.2:
                t.set(x, y, mix((240, 255, 255), (10, 70, 80), (d / 4.2) ** 0.8))
    t.glow(cx, cy, 6.5, TEAL, 0.25)
    for x in (3, 5, 7, 9, 11):
        t.set(x + 1, 14, BLACK)
        t.adjust(x + 1, 13, -10)
    t.save('block/synthesizer_front.png')


def synthesizer_front_on():
    """The front while it processes goop: goop swirls around the porthole, 8 frames for a half turn."""
    frames = 8
    t = Tex(16, 16 * frames, seed=905)
    cx, cy = 7.5, 7.0
    for f in range(frames):
        still = casing(16, DARK_STEEL, brushed=True)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - cx, y - cy)
                if 4.2 <= d < 5.6:
                    c = lit(STEEL, int(20 * ((cy - y) / 5.6)))
                elif d < 4.2:
                    # Two arms, so half a turn loops cleanly.
                    arm = math.cos(2 * (math.atan2(y - cy, x - cx) - math.pi * f / frames) + d * 1.1)
                    c = mix((10, 70, 80), GOOP, clamp(int(255 * (0.55 + 0.45 * arm))) / 255.0)
                else:
                    c = still.get(x, y)[:3]
                t.set(x, 16 * f + y, c)
        for i, x in enumerate((4, 6, 8, 10, 12)):
            t.set(x, 16 * f + 14, TEAL if (f // 2) % 5 == i else BLACK)
    t.save('block/synthesizer_front_on.png')
    with open(os.path.join(ROOT, 'block', 'synthesizer_front_on.png.mcmeta'), 'w') as out:
        out.write('{\n  "animation": {\n    "frametime": 2\n  }\n}\n')


def pad_top(name, ring, icon):
    t = casing(18 if name == 'transit_pad_top' else 19, STEEL, brushed=True)
    cx = cy = 7.5
    for y in range(1, 15):
        for x in range(1, 15):
            d = math.hypot(x - cx, y - cy)
            if d < 6.6:
                base = mix(lit(ring, 50), lit(ring, -70), min(1, abs(d - 4.8) / 1.8))
                t.set(x, y, base if d > 3.2 else lit(PLASTIC, -10))
    t.glow(cx, cy, 7.5, ring, 0.25)
    icon(t)
    t.bevel(0, 0, 15, 15, inner=False)
    t.save('block/' + name + '.png')


def transit_icon(t):
    t.rect(6, 6, 9, 9, (240, 255, 255))
    t.glow(7.5, 7.5, 3, TEAL, 0.5)


def desk_icon(t):
    white = (244, 250, 255)
    t.rect(5, 5, 10, 8, white)          # monitor
    t.rect(6, 6, 9, 7, COMPANY_DARK)    # its screen
    t.set(7, 9, white)
    t.set(8, 9, white)
    t.rect(5, 10, 10, 10, white)        # desk
    t.adjust(10, 8, -30)
    t.adjust(10, 10, -30)


def company_scanner_front():
    t = casing(20, DARK_STEEL, brushed=True)
    t.vgrad(3, 2, 12, 9, (26, 52, 60), (12, 26, 32))
    t.inset(3, 2, 12, 9, hi=26, lo=-14)
    for x in range(3, 13, 3):
        for y in range(2, 10):
            t.adjust(x, y, 14)
    for y in range(2, 10, 3):
        for x in range(3, 13):
            t.adjust(x, y, 14)
    for x in range(3, 13):
        t.set(x, 6, (255, 70, 60))
        t.blend(x, 5, (255, 80, 60), 0.35)
        t.blend(x, 7, (255, 80, 60), 0.35)
    t.glare(4, 2, 3, 30)
    t.rect(4, 12, 11, 12, BLACK)
    t.inset(4, 12, 11, 12, hi=24, lo=-10)
    t.set(13, 12, (255, 190, 60))
    t.glow(13, 12, 1.5, (255, 190, 60), 0.4)
    t.save('block/company_scanner_front.png')


def company_scanner_top():
    t = casing(21, DARK_STEEL, brushed=True)
    t.vgrad(2, 2, 13, 13, (30, 60, 70), (14, 30, 38))
    t.inset(2, 2, 13, 13, hi=26, lo=-14)
    for i in range(2, 14, 3):
        for j in range(2, 14):
            t.adjust(i, j, 12)
            t.adjust(j, i, 12)
    for x in range(2, 14):
        t.set(x, 8, (255, 70, 60))
        t.blend(x, 7, (255, 80, 60), 0.3)
        t.blend(x, 9, (255, 80, 60), 0.3)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        t.set(x, y, COMPANY)
    t.glare(3, 3, 4, 26)
    t.save('block/company_scanner_top.png')


# ------------------------------------------------------------------ items
def company_pager():
    t = Tex(seed=32)
    t.rect(3, 2, 12, 13, BEIGE)
    t.set(3, 2, (0, 0, 0, 0)); t.set(12, 2, (0, 0, 0, 0)); t.set(3, 13, (0, 0, 0, 0)); t.set(12, 13, (0, 0, 0, 0))
    t.noise(3, 2, 12, 13, 4)
    t.vgrad(5, 4, 10, 7, (20, 64, 30), (8, 30, 16))
    t.inset(5, 4, 10, 7, hi=16, lo=-40)
    for x in range(6, 9):
        t.set(x, 5, SCREEN_GREEN)
    t.set(6, 6, SCREEN_GREEN)
    for x in (5, 7, 9):
        t.rect(x, 10, x + 1, 10, lit(BEIGE, 30))
        t.rect(x, 11, x + 1, 11, lit(BEIGE, -40))
    t.set(11, 12, (240, 80, 60))
    t.light_from_top_left()
    t.outline(-90)
    t.save('item/company_pager.png')


def guard_bolt():
    t = Tex(seed=34)
    for i in range(10):
        x, y = 3 + i, 12 - i
        fade = i / 9
        core = mix((255, 80, 0), (255, 236, 110), fade)
        t.set(x, y, core, clamp(140 + 115 * min(1, fade * 2)))
        if i > 2:
            t.blend(x + 1, y, (255, 150, 40), 0.5 * fade)
            t.blend(x, y - 1, (255, 150, 40), 0.5 * fade)
    t.set(12, 3, (255, 250, 220))
    t.set(13, 2, (255, 255, 255))
    t.glow(12.5, 3.5, 2.6, (255, 190, 70), 0.55)
    t.save('item/guard_bolt.png')


def speeder_item():
    t = Tex(seed=35)
    hull = (232, 236, 242)
    t.rect(2, 8, 13, 10, hull)
    t.rect(4, 7, 12, 7, hull)
    t.rect(14, 9, 14, 10, lit(hull, -20))
    t.rect(4, 6, 7, 6, (52, 56, 64))            # seat
    t.rect(10, 5, 11, 6, (120, 190, 230))       # windshield
    t.set(9, 6, (120, 190, 230))
    t.rect(2, 5, 3, 7, COMPANY_DARK)            # tail fin
    t.rect(2, 9, 13, 9, COMPANY)                # stripe
    t.set(14, 9, (255, 230, 140))               # headlight
    t.light_from_top_left(20, -30)
    t.outline(-80)
    t.rect(1, 8, 1, 10, (110, 250, 240))        # thruster
    for x in range(3, 13):
        t.set(x, 11, (90, 240, 235), 200)
        t.set(x, 12, (90, 240, 235), 80)
    t.save('item/speeder.png')


JAM = (255, 60, 110)      # jammer pink-red


def signal_jammer_side(on):
    t = casing(22, DARK_STEEL, brushed=True)
    # Hazard band along the bottom.
    for x in range(1, 15):
        for y in (13, 14):
            t.set(x, y, HAZARD if (x + y) // 2 % 2 == 0 else BLACK)
    t.inset(1, 13, 14, 14, hi=20, lo=-20)
    # Display window with a waveform.
    t.vgrad(2, 2, 13, 9, (22, 16, 26), (10, 8, 14))
    t.inset(2, 2, 13, 9, hi=26, lo=-14)
    wave = [5, 4, 3, 4, 6, 7, 8, 7, 5, 3, 4, 6]
    for i, y in enumerate(wave):
        x = 2 + i
        if on:
            t.set(x, y, JAM)
            t.blend(x, y - 1, JAM, 0.35)
            t.blend(x, y + 1, JAM, 0.35)
        else:
            t.set(x, y, (70, 50, 70))
    if on:
        t.glow(7.5, 5.5, 6, JAM, 0.18)
    t.glare(3, 2, 3, 26)
    # Status LEDs.
    for i, x in enumerate((3, 6, 9, 12)):
        c = ((90, 255, 120) if i < 3 else JAM) if on else (40, 44, 50)
        t.set(x, 11, c)
        if on:
            t.glow(x, 11, 1.4, c, 0.35)
    t.save('block/signal_jammer_side' + ('_on' if on else '') + '.png')


def signal_jammer_top(on):
    t = casing(23, DARK_STEEL, brushed=True)
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 5.2 <= d < 6.4:
                c = JAM if on else (90, 60, 80)
                t.set(x, y, lit(c, int(16 * (cy - y) / 6)))
            elif 2.0 <= d < 4.2:
                t.set(x, y, lit(STEEL, int(28 * (cy - y) / 4) - 10))
            elif d < 2.0:
                t.set(x, y, (250, 230, 240) if on else lit(PLASTIC, -10))
    t.inset(5, 5, 10, 10, hi=-14, lo=14)
    if on:
        t.glow(cx, cy, 7.8, JAM, 0.28)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.screw(x, y)
    t.save('block/signal_jammer_top' + ('_on' if on else '') + '.png')


def signal_jammer_bottom():
    t = casing(24, DARK_STEEL, brushed=True)
    t.rect(4, 4, 11, 11, lit(DARK_STEEL, -18))
    t.inset(4, 4, 11, 11)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        t.screw(x, y)
    t.save('block/signal_jammer_bottom.png')


def detector_module():
    t = Tex(seed=38)
    board = (40, 110, 70)
    t.rect(3, 4, 12, 12, board)                     # circuit board
    t.noise(3, 4, 12, 12, 5)
    for x in range(4, 12, 2):                         # copper pins along the bottom
        t.set(x, 13, (200, 130, 80))
    t.rect(5, 6, 10, 10, (52, 56, 64))               # sensor housing
    t.rect(6, 7, 9, 9, (24, 26, 30))
    t.set(7, 8, (255, 70, 70))                        # the red observer eye
    t.set(8, 8, (190, 40, 40))
    t.glow(7.5, 8, 2.2, (255, 80, 80), 0.3)
    for x, y in ((4, 5), (11, 5), (4, 11), (11, 11)):
        t.set(x, y, (210, 190, 120))                  # solder points
    t.rect(3, 3, 6, 3, COMPANY)                       # company label tab
    t.light_from_top_left(24, -30)
    t.outline(-80)
    t.save('item/detector_module.png')


CAMERA_WHITE = (226, 228, 232)


def company_camera_front():
    t = Tex(seed=40)
    shaded_panel(t, 0, 0, 15, 15, CAMERA_WHITE, noise=3, grad=6)
    t.rect(0, 4, 15, 4, COMPANY)                      # company stripe across the top of the body
    # The lens (uv area x 4..12, y 4..9 on the body; 5..11, 4..8 on the hood).
    cx, cy = 8.0, 6.0
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < 1.3:
                t.set(x, y, (30, 60, 90))
            elif d < 2.1:
                t.set(x, y, (16, 18, 24))
            elif d < 2.6:
                t.set(x, y, lit(STEEL, int(20 * (cy - y) / 2)))
    t.set(7, 5, (180, 220, 255))
    t.set(11, 5, (255, 50, 50))                        # recording light
    t.glow(11, 5, 1.6, (255, 60, 60), 0.4)
    t.save('block/company_camera_front.png')


def company_camera_side():
    t = Tex(seed=41)
    shaded_panel(t, 0, 0, 15, 9, CAMERA_WHITE, noise=3, grad=6, bevel=False)
    t.rect(0, 3, 15, 3, COMPANY)
    for x in range(5, 12, 2):                          # vent slots
        t.set(x, 6, lit(CAMERA_WHITE, -40))
    # Rows 10..15: the mounting pole and base plate, in dark steel.
    shaded_panel(t, 0, 10, 15, 15, DARK_STEEL, noise=4, grad=6, bevel=False, brushed=True)
    t.save('block/company_camera_side.png')


def company_camera_top():
    t = Tex(seed=42)
    shaded_panel(t, 0, 0, 15, 15, CAMERA_WHITE, noise=3, grad=5)
    t.rect(7, 3, 8, 13, COMPANY)
    for x, y in ((5, 4), (10, 4), (5, 12), (10, 12)):
        t.screw(x, y)
    t.save('block/company_camera_top.png')


def company_bookshelf():
    t = Tex(seed=43)
    frame = (208, 200, 178)                           # light laminate
    shaded_panel(t, 0, 0, 15, 15, frame, noise=3, grad=5, bevel=False)
    binders = [COMPANY, (240, 240, 236), COMPANY_DARK, (190, 196, 204), COMPANY, (236, 214, 120), (240, 240, 236)]
    for shelf_y in (1, 9):
        t.rect(1, shelf_y, 14, shelf_y + 5, (60, 56, 50))   # shadowed back of the shelf
        x = 1
        i = shelf_y
        while x <= 14:
            w = 2 if (x + i) % 3 else 1
            c = binders[(x * 3 + i) % len(binders)]
            top = shelf_y + (1 if (x + i) % 4 == 0 else 0)
            t.rect(x, top, min(14, x + w - 1), shelf_y + 5, c)
            t.adjust(x, top, 24)                              # top edge highlight
            if w == 2:
                t.set(x + 1 if x + 1 <= 14 else x, shelf_y + 3, lit(c, -50))  # spine label
            x += w
        t.rect(0, shelf_y + 6, 15, shelf_y + 6, lit(frame, -30))         # shelf board
    t.rect(0, 0, 15, 0, lit(frame, 20))
    t.rect(0, 15, 15, 15, lit(frame, -30))
    t.noise(0, 0, 15, 15, 3)
    t.save('block/company_bookshelf.png')


def company_bookshelf_top():
    t = Tex(seed=44)
    frame = (208, 200, 178)
    shaded_panel(t, 0, 0, 15, 15, frame, noise=3, grad=4)
    for y in (4, 8, 12):
        t.rect(1, y, 14, y, lit(frame, -14))             # laminate seams
    t.save('block/company_bookshelf_top.png')


ENRICH = (150, 230, 255)


def goop_enricher_front(on):
    t = casing(45, STEEL, brushed=True)
    # Glass vat with Goop in it; the top part glows blue while it's pressing.
    t.rect(3, 2, 12, 11, (30, 40, 48))
    t.inset(3, 2, 12, 11, hi=24, lo=-20)
    level = 6
    for y in range(2 + level, 12):
        for x in range(3, 13):
            t.set(x, y, lit(GOOP, -int(14 * (y - 8) / 4)))
    for x in range(3, 13):
        t.set(x, 2 + level, lit(GOOP, 18))
    if on:
        for y in range(3, 2 + level):
            for x in range(4, 12):
                if (x + y) % 3 == 0:
                    t.set(x, y, ENRICH)
        t.glow(7.5, 5, 5, ENRICH, 0.35)
        for x, y in ((5, 9), (9, 10), (7, 8)):
            t.set(x, y, lit(ENRICH, 30))           # bubbles
    t.glare(4, 3, 3, 30)
    # Press plate and status light.
    t.rect(2, 13, 13, 14, DARK_STEEL)
    t.bevel(2, 13, 13, 14, 18, -18, inner=False)
    t.set(12, 13, (90, 255, 120) if on else (60, 30, 30))
    if on:
        t.glow(12, 13, 1.5, (90, 255, 120), 0.4)
    t.save('block/goop_enricher_front' + ('_on' if on else '') + '.png')


def goop_enricher_side():
    t = casing(46, STEEL, brushed=True)
    t.rect(2, 3, 13, 4, COMPANY)
    for y in (7, 9, 11):
        t.rect(3, y, 12, y, lit(STEEL, -38))       # cooling fins
        t.rect(3, y + 1, 12, y + 1, lit(STEEL, 14))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.screw(x, y)
    t.save('block/goop_enricher_side.png')


def goop_enricher_top():
    t = casing(47, STEEL, brushed=True)
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d < 3.4:
                t.set(x, y, lit(GOOP, int(10 * (cy - y) / 3)))
            elif d < 4.6:
                t.set(x, y, lit(DARK_STEEL, int(16 * (cy - y) / 4)))
    t.rect(1, 7, 3, 8, (200, 130, 80))              # power port
    t.save('block/goop_enricher_top.png')


def vending_machine_front():
    t = casing(53, (60, 130, 190))
    t.rect(2, 1, 10, 13, (24, 30, 40))                # glass front
    t.inset(2, 1, 10, 13, hi=20, lo=-30)
    snack_colors = [(230, 80, 70), (240, 200, 70), (90, 200, 110), (240, 240, 236), (180, 110, 70), (120, 160, 240)]
    for row, y in enumerate((2, 5, 8, 11)):
        for i, x in enumerate((3, 5, 7, 9)):
            c = snack_colors[(row * 4 + i) % len(snack_colors)]
            t.set(x, y, c)
            t.set(x, y + 1, lit(c, -40))
        t.rect(3, y + 2, 9, y + 2, (90, 96, 110))   # spiral rails
    t.glare(3, 1, 4, 22)
    t.rect(12, 2, 13, 5, (30, 34, 40))                # keypad
    for y in (3, 4):
        t.set(12, y, (120, 255, 150)); t.set(13, y, (200, 200, 210))
    t.rect(12, 8, 13, 9, (20, 20, 24))                # coin slot
    t.rect(3, 14, 9, 14, (16, 16, 20))                # pickup flap
    t.save('block/vending_machine_front.png')


def vending_machine_side():
    t = casing(54, (60, 130, 190))
    t.rect(0, 6, 15, 8, (240, 240, 236))
    t.rect(0, 7, 15, 7, COMPANY_DARK)
    t.save('block/vending_machine_side.png')


def field_drone_parts():
    t = Tex(seed=66)
    shaded_panel(t, 0, 0, 5, 5, CAMERA_WHITE, noise=3, grad=5, bevel=False)
    t.rect(0, 1, 5, 1, COMPANY)                       # stripe (body sides use rows 0-2)
    shaded_panel(t, 6, 0, 11, 5, (190, 194, 200), noise=3, grad=4, bevel=False)
    t.rect(0, 6, 15, 7, DARK_STEEL)                   # arms
    t.noise(0, 6, 15, 7, 6)
    for y in range(10, 14):
        for x in range(0, 4):
            t.set(x, y, (60, 64, 72, 150) if (x + y) % 2 else (90, 94, 104, 170))   # rotor blur
    t.rect(0, 14, 3, 14, (50, 54, 60))
    t.rect(12, 12, 13, 13, (40, 44, 50))
    t.rect(12, 14, 13, 15, (30, 80, 140))             # lens
    t.set(12, 14, (170, 220, 255))
    t.save('item/field_drone_parts.png')


# ------------------------------------------------------------------ entities
def box(t, u, v, w, h, d, face):
    """Paints a model cube's six faces. face(name, x0, y0, fw, fh) does the drawing for each."""
    face('top', u + d, v, w, d)
    face('bottom', u + d + w, v, w, d)
    face('right', u, v + d, d, h)
    face('front', u + d, v + d, w, h)
    face('left', u + d + w, v + d, d, h)
    face('back', u + d + w + d, v + d, w, h)


def hull_plating(t, x, y, w, h, pw=9, ph=7, grime=True):
    """Breaks a big flat hull face into riveted plates: staggered seams with a lit lip under each, every plate a touch
    lighter or darker than its neighbours, rivets along the seams and a few grime streaks running down from them."""
    if w < 6 or h < 4:
        return
    rows = list(range(y, y + h, ph))
    for r, y0 in enumerate(rows):
        y1 = min(y + h - 1, y0 + ph - 1)
        stagger = (pw // 2) if r % 2 else 0
        xs = [x] + [xx for xx in range(x + pw - stagger, x + w - 1, pw) if xx > x + 1]
        for k, x0 in enumerate(xs):
            x1 = (xs[k + 1] - 1) if k + 1 < len(xs) else x + w - 1
            tone = t.rng.choice((-6, -3, 0, 0, 3, 5))
            for yy in range(y0, y1 + 1):
                for xx in range(x0, x1 + 1):
                    t.adjust(xx, yy, tone)
            if x0 > x:
                for yy in range(y0 + 1, y1):
                    t.adjust(x0, yy, -14)
                    t.adjust(x0 + 1, yy, 6)
                    if (yy - y0) % 3 == 1:
                        t.adjust(x0 - 1, yy, 14)                                   # rivet
        if y0 > y:
            for xx in range(x + 1, x + w - 1):
                t.adjust(xx, y0, -16)
                t.adjust(xx, y0 + 1, 7)
                if (xx - x) % 3 == 1:
                    t.adjust(xx, y0 - 1, 12)
            if grime:
                for _ in range(max(1, w // 12)):
                    gx = t.rng.randint(x + 1, x + w - 2)
                    for yy in range(y0 + 2, min(y + h - 1, y0 + 2 + t.rng.randint(1, 4))):
                        t.adjust(gx, yy, -7)


def speeder_entity():
    t = Tex(128, 64, seed=40)
    hull, stripe, dark = (232, 236, 242), COMPANY, (52, 56, 64)

    def body(name, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, hull if name != 'bottom' else lit(hull, -60), noise=4)
        hull_plating(t, x, y, w, h, pw=6, ph=9)
        if name in ('right', 'left'):
            t.rect(x, y + h // 2, x + w - 1, y + h // 2, stripe)
        if name == 'front':
            t.rect(x + 2, y + 1, x + 3, y + 2, (255, 230, 140))
            t.rect(x + w - 4, y + 1, x + w - 3, y + 2, (255, 230, 140))
        if name == 'back':
            t.rect(x + 2, y + 1, x + w - 3, y + 2, (255, 70, 60))
    box(t, 0, 0, 12, 4, 24, body)

    def seat(name, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, dark, noise=5)
        if name == 'top':
            for yy in range(y + 1, y + h - 1, 2):
                for xx in range(x + 1, x + w - 1):
                    t.adjust(xx, yy, 10)
    box(t, 0, 28, 8, 3, 8, seat)

    def nose(name, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, lit(hull, -16), noise=4)
        if name == 'top':
            t.vgrad(x + 1, y + 1, x + w - 2, y + h - 2, (60, 110, 150), (20, 40, 60))
            t.glare(x + 1, y + 1, 2, 40)
    box(t, 32, 28, 8, 3, 6, nose)

    def fin(name, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, COMPANY_DARK, noise=5)
        if name == 'top':
            t.rect(x, y + h - 2, x + w - 1, y + h - 1, stripe)
    box(t, 0, 40, 6, 2, 14, fin)

    def glow_part(name, x, y, w, h):
        t.rect(x, y, x + w - 1, y + h - 1, (90, 250, 240))
        t.noise(x, y, x + w - 1, y + h - 1, 10)
    box(t, 40, 40, 10, 1, 20, glow_part)
    # Round 22: handlebars, stem, windscreen, tail thruster and nozzle.
    box(t, 72, 0, 12, 1, 1, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, dark, noise=3, bevel=False))
    box(t, 100, 0, 2, 3, 2, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, lit(dark, 20), noise=3, bevel=False))
    box(t, 72, 20, 8, 4, 1, lambda n, x, y, w, h: windshield_box(t, n, x, y, w, h))
    box(t, 72, 4, 6, 4, 4, lambda n, x, y, w, h: thruster_box(t, n, x, y, w, h, hull))
    box(t, 72, 14, 4, 2, 1, lambda n, x, y, w, h: nozzle_box(t, n, x, y, w, h))
    t.save('entity/speeder.png')


def cargo_ship_entity():
    t = Tex(256, 256, seed=41)
    hull, hull_dark = (210, 214, 220), (120, 126, 136)

    def hull_face(name, x, y, w, h):
        base = lit(hull, -70) if name == 'bottom' else hull
        shaded_panel(t, x, y, x + w - 1, y + h - 1, base, noise=4, grad=10)
        hull_plating(t, x, y, w, h, pw=14, ph=19)
        if name in ('left', 'right'):
            # Company stripe, hull plates, portholes.
            t.rect(x, y + 2, x + w - 1, y + 3, COMPANY)
            t.rect(x, y + 4, x + w - 1, y + 4, COMPANY_DARK)
            for px in range(x + 4, x + w - 2, 8):
                for py in range(y, y + h):
                    t.adjust(px, py, -16)
                t.set(px + 3, y + 6, (40, 60, 80))
                t.adjust(px + 3, y + 5, -20)
            for px in range(x, x + w):
                t.adjust(px, y + h - 1, -30)
        if name == 'top':
            for py in range(y + 2, y + h - 2, 7):
                for px in range(x + 1, x + w - 1):
                    t.adjust(px, py, -14)
            # Walkway edges in hazard yellow.
            t.rect(x, y, x, y + h - 1, HAZARD)
            t.rect(x + w - 1, y, x + w - 1, y + h - 1, HAZARD)
        if name == 'front':
            t.rect(x + 2, y + 2, x + 5, y + 4, (255, 236, 160))
            t.rect(x + w - 6, y + 2, x + w - 3, y + 4, (255, 236, 160))
        if name == 'back':
            t.rect(x + 3, y + 2, x + w - 4, y + 5, hull_dark)
            t.inset(x + 3, y + 2, x + w - 4, y + 5)
    box(t, 0, 0, 28, 8, 56, hull_face)

    colors = [(196, 92, 60), (70, 130, 170), (226, 176, 60)]

    def container(name, x, y, w, h):
        c = colors[0]
        shaded_panel(t, x, y, x + w - 1, y + h - 1, c, noise=5)
        if name in ('left', 'right', 'front', 'back'):
            for px in range(x + 1, x + w - 1, 2):
                for py in range(y + 1, y + h - 1):
                    t.adjust(px, py, -18)
        if name == 'top':
            for px in range(x + 1, x + w - 1, 3):
                for py in range(y + 1, y + h - 1):
                    t.adjust(px, py, -10)
    box(t, 0, 64, 24, 8, 14, container)

    def bridge(name, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, hull, noise=4)
        if name in ('front', 'left', 'right'):
            t.vgrad(x + 1, y + 2, x + w - 2, y + 4, (80, 150, 200), (30, 60, 90))
            t.glare(x + 1, y + 2, 3, 40)
            t.rect(x, y + h - 2, x + w - 1, y + h - 2, COMPANY)
        if name == 'top':
            t.rect(x + w // 2 - 1, y + h // 2 - 1, x + w // 2, y + h // 2, (255, 70, 60))
    box(t, 80, 64, 20, 10, 10, bridge)

    def nose(name, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, lit(hull, -10), noise=4)
        if name == 'front':
            t.rect(x, y + 1, x + w - 1, y + 2, COMPANY)
    box(t, 160, 64, 20, 6, 8, nose)

    def engine(name, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, (90, 96, 108), noise=5)
        if name == 'back':
            t.rect(x + 1, y + 1, x + w - 2, y + h - 2, (120, 250, 245))
            t.rect(x + 2, y + 2, x + w - 3, y + h - 3, (230, 255, 255))
        if name in ('left', 'right'):
            t.rect(x, y + h // 2, x + w - 1, y + h // 2, HAZARD)
    box(t, 80, 90, 6, 6, 12, engine)

    def glow_part(name, x, y, w, h):
        t.rect(x, y, x + w - 1, y + h - 1, (100, 250, 240))
        t.noise(x, y, x + w - 1, y + h - 1, 12)
    box(t, 0, 110, 24, 1, 50, glow_part)
    t.save('entity/cargo_ship.png')


PRIVATE_BLUE = (110, 150, 255)


def private_icon(t):
    """A small padlock in the middle of the pad."""
    white = (240, 246, 255)
    t.rect(6, 7, 9, 9, white)              # lock body
    t.set(6, 6, white)
    t.set(9, 6, white)
    t.set(7, 5, white)
    t.set(8, 5, white)                     # shackle
    t.set(7, 8, lit(PRIVATE_BLUE, -60))
    t.set(8, 8, lit(PRIVATE_BLUE, -60))    # keyhole
    t.glow(7.5, 7.5, 3, PRIVATE_BLUE, 0.45)


def goop_canister_side(fill):
    """Steel tank with a glass window; the Goop line rises with fill 0..4."""
    t = casing(70, STEEL, brushed=True)
    t.rect(2, 0, 13, 1, DARK_STEEL)                 # rim (the model is 12 wide, 15 tall)
    t.bevel(2, 0, 13, 1, 18, -18, inner=False)
    t.rect(5, 3, 10, 13, (30, 40, 48))              # window
    t.inset(5, 3, 10, 13, hi=24, lo=-20)
    height = {0: 0, 1: 3, 2: 5, 3: 8, 4: 11}[fill]
    for y in range(14 - height, 14):
        for x in range(5, 11):
            t.set(x, y, lit(GOOP, -int(16 * (y - (14 - height)) / max(1, height))))
    if height:
        for x in range(5, 11):
            t.set(x, 14 - height, lit(GOOP, 20))
        t.glow(7.5, 13 - height / 2, 3.5, (200, 230, 255), 0.15)
    for y in (5, 8, 11):                             # gauge ticks
        t.set(11, y, lit(HAZARD, -10))
    t.glare(6, 4, 3, 30)
    t.rect(2, 14, 13, 15, DARK_STEEL)                # base band
    t.rect(3, 14, 4, 14, COMPANY)
    t.save('block/goop_canister_side_' + str(fill) + '.png')


def goop_canister_top():
    t = casing(71, STEEL, brushed=True)
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d < 2.6:
                t.set(x, y, lit(HAZARD, int(14 * (cy - y) / 3)))      # filler cap
            elif d < 3.6:
                t.set(x, y, lit(DARK_STEEL, int(16 * (cy - y) / 4)))
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        t.screw(x, y)
    t.save('block/goop_canister_top.png')


def privacy_module():
    t = Tex(seed=72)
    board = (40, 60, 120)
    t.rect(3, 3, 12, 13, board)
    t.noise(3, 3, 12, 13, 5)
    for x in range(4, 12, 2):
        t.set(x, 14, (200, 130, 80))                  # pins
    t.rect(4, 4, 11, 6, (24, 26, 30))                 # little code display
    for x in (5, 7, 9):
        t.set(x, 5, (110, 150, 255))
    for row in range(3):                              # keypad
        for col in range(3):
            t.set(5 + col * 2, 8 + row * 2, (220, 224, 232))
    t.glow(9, 5, 2, (110, 150, 255), 0.3)
    t.rect(3, 2, 6, 2, COMPANY)
    t.light_from_top_left(24, -30)
    t.outline(-80)
    t.save('item/privacy_module.png')


def temporal_reassembler():
    """Handheld unit: brushed casing, a glowing cell-chamber, and a dial."""
    t = Tex(seed=73)
    core = (180, 120, 255)
    for y in range(2, 15):
        for x in range(4, 12):
            t.set(x, y, lit(STEEL, int(20 * (8 - y) / 8) - (8 if x > 9 else 0)))
    t.noise(4, 2, 11, 14, 4)
    t.rect(5, 3, 10, 8, (20, 16, 32))                 # chamber window
    cx, cy = 7.5, 5.5
    for y in range(3, 9):
        for x in range(5, 11):
            d = math.hypot(x - cx, (y - cy) * 1.2)
            if d < 2.6:
                t.set(x, y, mix((255, 255, 255), core, min(1, d / 2.6)))
    t.glow(cx, cy, 4, core, 0.35)
    t.set(6, 11, HAZARD)                              # dial and buttons
    t.set(7, 11, lit(HAZARD, -30))
    t.set(9, 11, (90, 255, 120))
    t.set(9, 13, (255, 80, 80))
    t.rect(4, 14, 11, 14, COMPANY_DARK)               # grip band
    t.rect(7, 0, 8, 1, DARK_STEEL)                    # antenna
    t.set(7, 0, core)
    t.light_from_top_left(22, -30)
    t.outline(-80)
    t.save('item/temporal_reassembler.png')


# ------------------------------------------------------------------ round 8
def access_terminal_front():
    """A slim kiosk screen: village outline with a blue company pin and a radius ring."""
    t = casing(60, base=lit(BEIGE, 6))
    t.rect(1, 1, 14, 11, lit(BEIGE, -28))
    t.bevel(1, 1, 14, 11, hi=-18, lo=20, inner=False)
    t.vgrad(2, 2, 13, 10, (10, 40, 22), (4, 20, 10))
    t.inset(2, 2, 13, 10, hi=18, lo=-40)
    green = (60, 220, 110)
    # Houses: little roofs around the square.
    for hx, hy in ((3, 7), (10, 7), (4, 3), (10, 3)):
        t.set(hx, hy, green); t.set(hx + 1, hy, green)
        t.set(hx, hy - 1, lit(green, -60)); t.set(hx + 1, hy - 1, lit(green, -60))
    # Claim ring, dotted.
    for a in range(0, 360, 30):
        x = 7.5 + 4.6 * math.cos(math.radians(a))
        y = 6 + 3.6 * math.sin(math.radians(a))
        t.blend(int(round(x)), int(round(y)), (120, 255, 170), 0.55)
    t.set(7, 6, COMPANY); t.set(8, 6, COMPANY); t.set(7, 5, lit(COMPANY, 50))
    t.glow(7, 6, 1.5, COMPANY, 0.4)
    t.scanlines(2, 2, 13, 10)
    t.glare(2, 2, 3)
    t.rect(1, 13, 14, 14, lit(BEIGE, -10))
    t.rect(2, 13, 9, 13, COMPANY)
    t.set(12, 13, (90, 255, 120))
    t.save('block/access_terminal_front.png')


def access_terminal_side():
    t = casing(61, base=lit(BEIGE, 6))
    t.rect(0, 6, 15, 8, COMPANY)
    t.rect(0, 8, 15, 8, COMPANY_DARK)
    for x in range(16):
        t.adjust(x, 5, -14)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        t.screw(x, y)
    t.save('block/access_terminal_side.png')


def vehicle_hull(t, name, x, y, w, h, hull, lights=True):
    shaded_panel(t, x, y, x + w - 1, y + h - 1, hull if name != 'bottom' else lit(hull, -60), noise=4)
    hull_plating(t, x, y, w, h, pw=12, ph=17)
    if name in ('right', 'left') and h >= 4:
        t.rect(x, y + h // 2, x + w - 1, y + h // 2, COMPANY)
        t.rect(x, y + h // 2 + 1, x + w - 1, y + h // 2 + 1, COMPANY_DARK)
    if name == 'top':
        for yy in range(y + 3, y + h - 2, 6):
            for xx in range(x + 1, x + w - 1):
                t.adjust(xx, yy, -12)
    if lights and name == 'back':
        t.rect(x + 2, y + 1, x + 5, y + 2, (255, 70, 60))
        t.rect(x + w - 6, y + 1, x + w - 3, y + 2, (255, 70, 60))


def glow_box(t, name, x, y, w, h):
    t.rect(x, y, x + w - 1, y + h - 1, (90, 250, 240))
    t.noise(x, y, x + w - 1, y + h - 1, 10)


def bench_box(t, name, x, y, w, h):
    dark = (52, 56, 64)
    shaded_panel(t, x, y, x + w - 1, y + h - 1, dark, noise=5)
    if name == 'top':
        for xx in range(x + 2, x + w - 2, 7):
            for yy in range(y, y + h):
                t.adjust(xx, yy, -14)


def windshield_box(t, name, x, y, w, h):
    t.vgrad(x, y, x + w - 1, y + h - 1, (130, 190, 225), (60, 110, 150))
    t.glare(x + 1, y + 1, min(6, w - 2), 40)
    t.rect(x, y, x + w - 1, y, lit(COMPANY_DARK, -10))


def nose_box(t, name, x, y, w, h):
    hull = (220, 226, 234)
    shaded_panel(t, x, y, x + w - 1, y + h - 1, lit(hull, -14), noise=4)
    hull_plating(t, x, y, w, h, pw=8, ph=6, grime=False)
    if name == 'front':
        t.rect(x + 2, y + 1, x + 5, y + 2, (255, 230, 140))
        t.rect(x + w - 6, y + 1, x + w - 3, y + 2, (255, 230, 140))
        t.glow(x + 3, y + 1, 1.5, (255, 230, 140), 0.3)
        t.glow(x + w - 4, y + 1, 1.5, (255, 230, 140), 0.3)


def carrier_entity():
    t = Tex(256, 256, seed=62)
    hull = (226, 232, 240)
    box(t, 0, 0, 36, 6, 76, lambda n, x, y, w, h: vehicle_hull(t, n, x, y, w, h, hull))
    box(t, 0, 84, 2, 8, 76, lambda n, x, y, w, h: vehicle_hull(t, n, x, y, w, h, lit(hull, -8), lights=False))
    box(t, 160, 84, 28, 3, 8, lambda n, x, y, w, h: bench_box(t, n, x, y, w, h))
    box(t, 160, 96, 28, 6, 2, lambda n, x, y, w, h: bench_box(t, n, x, y, w, h))
    box(t, 160, 106, 32, 8, 1, lambda n, x, y, w, h: windshield_box(t, n, x, y, w, h))
    box(t, 160, 116, 32, 5, 6, lambda n, x, y, w, h: nose_box(t, n, x, y, w, h))
    box(t, 0, 170, 30, 1, 70, lambda n, x, y, w, h: glow_box(t, n, x, y, w, h))
    vehicle_thrusters(t, hull, 200, 172)
    t.save('entity/carrier.png')


def freighter_entity():
    t = Tex(256, 192, seed=63)
    hull = (214, 220, 228)
    box(t, 0, 0, 36, 6, 56, lambda n, x, y, w, h: vehicle_hull(t, n, x, y, w, h, hull))

    def container(name, x, y, w, h):
        base = (150, 156, 166) if name != 'top' else (170, 176, 186)
        shaded_panel(t, x, y, x + w - 1, y + h - 1, base, noise=4, grad=6)
        if name in ('left', 'right', 'back', 'front'):
            for xx in range(x + 2, x + w - 1, 3):          # corrugated ribs
                for yy in range(y + 1, y + h - 1):
                    t.adjust(xx, yy, 16)
                    t.adjust(xx + 1, yy, -10)
        if name in ('left', 'right'):
            t.rect(x + 3, y + 3, x + 12, y + 7, COMPANY)    # company plate
            t.rect(x + 4, y + 4, x + 11, y + 4, lit(COMPANY, 50))
            t.rect(x, y + h - 2, x + w - 1, y + h - 1, HAZARD)
            for xx in range(x, x + w, 4):
                t.rect(xx, y + h - 2, xx + 1, y + h - 1, (40, 40, 44))
        if name == 'back':
            t.rect(x + w // 2, y + 1, x + w // 2, y + h - 2, (70, 74, 82))   # door seam
            t.rect(x + w // 2 - 3, y + h // 2, x + w // 2 - 2, y + h // 2 + 1, HAZARD)
            t.rect(x + w // 2 + 2, y + h // 2, x + w // 2 + 3, y + h // 2 + 1, HAZARD)
    box(t, 0, 64, 34, 18, 30, container)
    box(t, 130, 64, 28, 3, 8, lambda n, x, y, w, h: bench_box(t, n, x, y, w, h))
    box(t, 130, 78, 32, 8, 1, lambda n, x, y, w, h: windshield_box(t, n, x, y, w, h))
    box(t, 130, 90, 32, 5, 6, lambda n, x, y, w, h: nose_box(t, n, x, y, w, h))
    box(t, 0, 114, 30, 1, 50, lambda n, x, y, w, h: glow_box(t, n, x, y, w, h))
    vehicle_thrusters(t, hull)
    t.save('entity/freighter.png')


def carrier_item():
    t = Tex(seed=64)
    hull = (232, 236, 242)
    t.rect(1, 8, 14, 11, hull)
    t.rect(1, 10, 14, 10, COMPANY)
    t.rect(2, 6, 13, 7, lit(hull, -10))                # side wall
    for x in (4, 8, 12):                               # three rows of seats
        t.rect(x - 1, 4, x, 6, (52, 56, 64))
    t.rect(14, 6, 14, 8, (120, 190, 230))              # windshield
    t.set(14, 11, (255, 230, 140))
    t.rect(2, 12, 13, 12, (90, 250, 240))              # hover glow
    t.light_from_top_left(20, -30)
    t.outline(-80)
    t.save('item/carrier.png')


def freighter_item():
    t = Tex(seed=65)
    hull = (220, 226, 234)
    t.rect(1, 9, 14, 11, hull)
    t.rect(1, 10, 14, 10, COMPANY)
    t.rect(1, 3, 9, 8, (150, 156, 166))                # cargo box
    for x in range(2, 9, 2):
        t.rect(x, 4, x, 7, (176, 182, 192))
    t.rect(2, 5, 4, 6, COMPANY)
    t.rect(10, 6, 13, 8, lit(hull, -10))               # cab
    t.rect(12, 6, 13, 7, (120, 190, 230))
    t.set(14, 10, (255, 230, 140))
    t.rect(2, 12, 13, 12, (90, 250, 240))
    t.light_from_top_left(20, -30)
    t.outline(-80)
    t.save('item/freighter.png')


# ------------------------------------------------------------------ round 9
STEEL = (150, 156, 164)


def maintenance_desk_front():
    """A service counter: a pegboard with a wrench and a hammer, and a Goop gauge."""
    t = casing(70, base=lit(BEIGE, 2))
    t.rect(1, 1, 14, 9, (92, 74, 54))                    # pegboard
    t.noise(1, 1, 14, 9, 6)
    t.inset(1, 1, 14, 9, hi=14, lo=-30)
    for y in range(2, 9, 2):
        for x in range(2, 14, 2):
            t.set(x, y, lit((92, 74, 54), -36))
    for i in range(6):                                   # wrench, diagonal
        t.set(3 + i, 7 - i, lit(STEEL, 20 - i * 4))
    t.set(2, 8, STEEL); t.set(3, 8, lit(STEEL, -20)); t.set(2, 7, lit(STEEL, -20))
    t.set(9, 1, STEEL); t.set(9, 2, lit(STEEL, 10)); t.set(8, 1, lit(STEEL, -30))
    t.rect(11, 3, 11, 8, (130, 96, 60))                  # hammer handle and head
    t.rect(10, 2, 13, 3, lit(STEEL, -10))
    t.rect(1, 10, 14, 10, COMPANY)                       # counter edge
    t.rect(1, 11, 14, 11, COMPANY_DARK)
    t.rect(3, 12, 12, 14, (34, 36, 40))                  # Goop gauge
    t.rect(4, 13, 9, 13, GOOP)
    t.blend(10, 13, GOOP, 0.4)
    t.set(12, 12, (90, 255, 120))
    t.save('block/maintenance_desk_front.png')


def maintenance_desk_side():
    t = casing(71, base=lit(BEIGE, 2))
    t.rect(0, 10, 15, 10, COMPANY)
    t.rect(0, 11, 15, 11, COMPANY_DARK)
    for y in (3, 5, 7):
        t.rect(3, y, 12, y, lit(BEIGE, -40))
    for x, y in ((2, 13), (13, 13)):
        t.screw(x, y)
    t.save('block/maintenance_desk_side.png')


def maintenance_desk_top():
    t = casing(72, base=lit(STEEL, -10), brushed=True)
    t.rect(2, 2, 13, 13, lit(STEEL, 6))
    t.inset(2, 2, 13, 13, hi=16, lo=-26)
    t.rect(4, 6, 11, 8, (66, 70, 78))                    # a vise
    t.rect(6, 5, 9, 5, lit(STEEL, 30))
    t.save('block/maintenance_desk_top.png')


def employee_handbook():
    t = Tex(seed=70)
    cover, spine, page = COMPANY_DARK, (28, 70, 112), (238, 234, 220)
    t.rect(3, 2, 12, 13, cover)
    t.noise(3, 2, 12, 13, 5)
    t.rect(3, 2, 4, 13, spine)                       # spine
    t.rect(5, 13, 12, 13, page)                      # page edge
    t.rect(12, 3, 12, 13, page)
    for y in range(4, 13, 2):
        t.adjust(12, y, -18)
    t.rect(6, 4, 10, 4, (226, 230, 236))             # title plate
    t.rect(6, 5, 10, 5, (200, 206, 214))
    for x, y in ((8, 7), (7, 8), (8, 8), (9, 8), (8, 9)):   # company mark
        t.set(x, y, COMPANY)
    t.set(8, 8, (236, 240, 246))
    t.rect(6, 11, 10, 11, lit(cover, 24))
    t.light_from_top_left(22, -26)
    t.outline(-70)
    t.save('item/employee_handbook.png')


# ------------------------------------------------------------------ round 10: badges, armor, modules, R&D

def mask_fill(t, rows, base, x0=0, y0=0, noise=5, grad=10):
    """Fills the '#' cells of an ASCII mask with a shaded base color."""
    h = len(rows)
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch == '#':
                t.set(x0 + i, y0 + j, lit(base, int(grad - 2 * grad * j / max(1, h - 1))))
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch == '#':
                t.adjust(x0 + i, y0 + j, t.rng.randint(-noise, noise))


HELMET = ["", "", "", "....########....", "...##########...", "..############..", "..############..",
          "..####....####..", "..###......###..", "..###......###.."]
CHEST = ["..###......###..", ".#####....#####.", ".##############.", ".##############.", "..############..",
         "...##########...", "...##########...", "...##########...", "...##########...", "...##########...",
         "...##########...", "....########...."]
LEGS = ["", "", "...##########...", "...##########...", "...####..####...", "...####..####...", "...###....###...",
        "...###....###...", "...###....###...", "...###....###...", "...###....###...", "...###....###..."]
BOOTS = ["", "", "", "", "", "...###....###...", "...###....###...", "...###....###...", "...###....###...",
         "...###....###...", "..####....####..", ".#####....#####.", ".#####....#####."]

VISOR_HELMET = ["", "", ".....######.....", "....########....", "...##########...", "..############..",
                "..############..", "..############..", "..############..", "..############..", "..####....####..",
                "...###....###..."]
ARMOR_VISOR = {'riot': (92, 128, 170), 'asset_protection': (210, 44, 54), 'synergy': (70, 170, 255),
               'company_alloy': (120, 190, 226)}

ARMOR_LINES = {
    # name: (base, trim, accent)
    'security': ((44, 54, 82), COMPANY, (232, 196, 80)),
    'riot': ((72, 76, 86), (24, 24, 28), HAZARD),
    'asset_protection': ((38, 38, 44), (210, 170, 60), (180, 40, 50)),
    # white plate over a navy undersuit, cobalt trim, and lines that glow: the best alloy there is, finished by someone not from here
    'synergy': ((236, 240, 248), (44, 88, 204), (120, 225, 255)),
    'company_alloy': ((206, 202, 190), (150, 205, 228), (250, 250, 246)),
}

SYN, NAVY = (110, 220, 255), (26, 38, 84)   # Synergy's glow and its undersuit

MODULE_COLORS = {
    'night_shift': (110, 100, 220), 'risk_assessment': (230, 70, 60), 'rebreather': (60, 170, 230),
    'executive_flight': (240, 200, 60), 'hazard_pay': (250, 130, 40), 'liability_shield': (120, 200, 120),
    'fast_track': (70, 220, 210), 'career_ladder': (200, 140, 240), 'golden_parachute': (236, 196, 80),
    'upward_mobility': (150, 220, 255),
}

MODULE_ICONS = {
    'night_shift': [(7, 6), (8, 6), (6, 7), (6, 8), (7, 9), (8, 9)],                  # crescent
    'risk_assessment': [(8, 5), (8, 6), (8, 7), (8, 9)],                               # !
    'rebreather': [(7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)],     # bubble
    'executive_flight': [(5, 8), (6, 7), (7, 7), (8, 7), (9, 7), (10, 8), (7, 6), (8, 6)],  # wings
    'hazard_pay': [(8, 5), (7, 6), (8, 6), (7, 7), (8, 7), (9, 7), (8, 8), (8, 9)],    # flame
    'liability_shield': [(6, 6), (7, 6), (8, 6), (9, 6), (6, 7), (9, 7), (7, 8), (8, 8), (7, 9)],  # shield
    'fast_track': [(5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (8, 6), (8, 8), (9, 7)],    # arrow
    'career_ladder': [(6, 5), (9, 5), (6, 6), (7, 6), (8, 6), (9, 6), (6, 7), (9, 7), (6, 8), (7, 8), (8, 8), (9, 8), (6, 9), (9, 9)],
    'golden_parachute': [(6, 6), (7, 5), (8, 5), (9, 6), (6, 7), (9, 7), (7, 8), (8, 8), (7, 9), (8, 9)],
    'upward_mobility': [(7, 5), (8, 5), (6, 6), (9, 6), (7, 6), (8, 6), (7, 7), (8, 7), (7, 8), (8, 8), (7, 9), (8, 9)],
}


def badge_items():
    # Employee ID Badge: a card on a company lanyard.
    t = Tex(seed=601)
    for i in range(6):
        t.set(3 + i // 2, 1 + i, COMPANY_DARK); t.set(12 - i // 2, 1 + i, COMPANY_DARK)
    t.rect(4, 7, 11, 14, (236, 238, 242)); t.noise(4, 7, 11, 14, 3)
    t.rect(4, 7, 11, 8, COMPANY)
    t.rect(5, 10, 7, 12, (150, 120, 100)); t.rect(5, 12, 7, 13, (70, 80, 110))
    for x in range(8, 11):
        t.set(x, 10, (120, 126, 140)); t.set(x, 12, (170, 176, 188))
    t.light_from_top_left(20, -24); t.outline(-70); t.save('item/id_badge.png')
    # Pedometer: a clip-on step counter.
    t = Tex(seed=602)
    shaded_panel(t, 4, 3, 11, 13, (210, 214, 220), noise=3)
    t.rect(5, 5, 10, 8, (60, 90, 70)); t.inset(5, 5, 10, 8, hi=12, lo=-30)
    for x in (6, 7, 9):
        t.set(x, 6, SCREEN_GREEN); t.set(x, 7, lit(SCREEN_GREEN, -60))
    t.rect(6, 10, 9, 11, COMPANY); t.rect(7, 1, 8, 2, (90, 94, 102))
    t.light_from_top_left(); t.outline(-70); t.save('item/pedometer.png')
    # Wristwatch: strap and a round face.
    t = Tex(seed=603)
    t.rect(6, 0, 9, 15, (40, 34, 30)); t.noise(6, 0, 9, 15, 6)
    for y in range(4, 12):
        for x in range(4, 12):
            if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 14:
                t.set(x, y, (196, 200, 210))
    for y in range(5, 11):
        for x in range(5, 11):
            if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 7:
                t.set(x, y, (244, 244, 236))
    t.set(8, 6, BLACK); t.set(8, 7, BLACK); t.set(9, 8, BLACK); t.set(8, 8, COMPANY)
    t.light_from_top_left(); t.outline(-70); t.save('item/wristwatch.png')
    # Pocket Protector: a plastic sleeve with three pens.
    t = Tex(seed=604)
    for x, c in ((5, (200, 40, 50)), (7, (40, 70, 170)), (9, (30, 30, 34)), (11, (40, 70, 170))):
        t.rect(x, 2, x, 6, c); t.set(x, 1, lit(c, 30))
    t.rect(4, 6, 12, 13, (226, 232, 240)); t.noise(4, 6, 12, 13, 3)
    t.rect(4, 6, 12, 6, (250, 252, 255))
    t.rect(6, 10, 10, 11, COMPANY)
    t.light_from_top_left(); t.outline(-70); t.save('item/pocket_protector.png')
    # Executive Cufflinks: two gold links with blue stones.
    t = Tex(seed=605)
    for x0, y0 in ((2, 3), (8, 8)):
        t.rect(x0, y0, x0 + 5, y0 + 4, (222, 182, 70)); t.bevel(x0, y0, x0 + 5, y0 + 4, hi=40, lo=-40)
        t.rect(x0 + 2, y0 + 1, x0 + 3, y0 + 3, (50, 90, 200)); t.adjust(x0 + 2, y0 + 1, 60)
    t.outline(-70); t.save('item/executive_cufflinks.png')
    # Hazmat Badge: yellow disc, black hazard mark.
    t = Tex(seed=606)
    for y in range(16):
        for x in range(16):
            if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 36:
                t.set(x, y, HAZARD)
    for x, y in ((7, 4), (8, 4), (7, 5), (8, 5), (4, 9), (5, 9), (5, 10), (10, 9), (11, 9), (10, 10), (7, 7), (8, 7), (7, 8), (8, 8)):
        t.set(x, y, BLACK)
    t.noise(0, 0, 15, 15, 4); t.light_from_top_left(26, -30); t.outline(-80); t.save('item/hazmat_badge.png')
    # Noise-Cancelling Headphones.
    t = Tex(seed=607)
    for x in range(3, 13):
        y = 3 if 5 <= x <= 10 else 4
        t.set(x, y, (40, 42, 48)); t.set(x, y + 1, (60, 62, 70))
    for x0 in (2, 11):
        t.rect(x0, 5, x0 + 2, 6, (40, 42, 48))
        t.rect(x0, 7, x0 + 2, 12, COMPANY_DARK); t.bevel(x0, 7, x0 + 2, 12, hi=30, lo=-30, inner=False)
    t.outline(-70); t.save('item/noise_cancelling_headphones.png')
    # Community Liaison Pin: green disc with a little house.
    t = Tex(seed=608)
    for y in range(16):
        for x in range(16):
            if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 30:
                t.set(x, y, (60, 160, 90))
    for x, y in ((7, 4), (8, 4), (6, 5), (9, 5), (5, 6), (10, 6)):
        t.set(x, y, (240, 240, 230))
    t.rect(6, 7, 9, 10, (240, 240, 230)); t.rect(7, 9, 8, 10, (120, 80, 50))
    t.noise(0, 0, 15, 15, 3); t.light_from_top_left(26, -30); t.outline(-80); t.save('item/community_liaison_pin.png')
    # Frequent Flyer Card: a gold card with a wing.
    t = Tex(seed=609)
    t.vgrad(1, 4, 14, 12, (236, 200, 90), (190, 150, 50))
    t.set(1, 4, (0, 0, 0, 0)); t.set(14, 4, (0, 0, 0, 0)); t.set(1, 12, (0, 0, 0, 0)); t.set(14, 12, (0, 0, 0, 0))
    for x, y in ((4, 8), (5, 7), (6, 7), (7, 6), (8, 6), (9, 6), (6, 8), (7, 8), (8, 7)):
        t.set(x, y, (255, 250, 230))
    t.rect(10, 10, 13, 10, (120, 90, 30))
    t.light_from_top_left(26, -24); t.outline(-70); t.save('item/frequent_flyer_card.png')


def round10():
    badge_items()
    for line in ARMOR_LINES:
        for piece in ('helmet', 'chestplate', 'leggings', 'boots'):
            armor_icon(line, piece)
        armor_layers(line)
    for name in MODULE_COLORS:
        module_item(name)
    researcher_entity()


# ------------------------------------------------------------------ round 11: Armor Station
def armor_station_front():
    t = casing(1101, DARK_STEEL, brushed=True)
    # Display with a chestplate outline on it and a charge gauge beside it.
    t.rect(2, 2, 10, 10, (12, 24, 18))
    t.inset(2, 2, 10, 10, hi=20, lo=-24)
    chest = [(4, 4), (5, 4), (8, 4), (9, 4), (3, 5), (4, 5), (5, 5), (6, 5), (7, 5), (8, 5), (9, 5), (10, 5),
             (4, 6), (5, 6), (6, 6), (7, 6), (8, 6), (9, 6), (5, 7), (6, 7), (7, 7), (8, 7), (5, 8), (6, 8), (7, 8), (8, 8)]
    for x, y in chest:
        if 2 < x < 10 and 2 < y < 10:
            t.set(x, y, SCREEN_GREEN)
    t.glow(6.5, 6, 4, SCREEN_GREEN, 0.25)
    # Goop charge gauge.
    t.rect(12, 2, 13, 10, (30, 36, 40))
    for y in range(5, 11):
        t.set(12, y, lit(GOOP, -8 * (y - 5)))
        t.set(13, y, lit(GOOP, -8 * (y - 5) - 10))
    # Company stripe and a tool drawer.
    t.rect(1, 12, 14, 12, COMPANY)
    t.rect(3, 13, 12, 14, lit(DARK_STEEL, 10))
    t.bevel(3, 13, 12, 14, 18, -18, inner=False)
    t.rect(7, 14, 8, 14, STEEL)
    t.save('block/armor_station_front.png')


def armor_station_side():
    t = casing(1102, DARK_STEEL, brushed=True)
    t.rect(1, 12, 14, 12, COMPANY)
    for y in (3, 5, 7, 9):
        t.rect(3, y, 12, y, lit(DARK_STEEL, -24))      # vents
        t.rect(3, y + 1, 12, y + 1, lit(DARK_STEEL, 16))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.screw(x, y)
    t.save('block/armor_station_side.png')


def armor_station_top():
    t = casing(1103, STEEL, brushed=True)
    # Work surface with a recessed fitting cradle and a module port.
    t.rect(3, 3, 12, 10, lit(DARK_STEEL, -10))
    t.inset(3, 3, 12, 10, hi=-26, lo=20)
    for x in range(5, 11):
        t.set(x, 6, lit(TEAL, -30))
        t.set(x, 7, lit(TEAL, -50))
    t.rect(5, 12, 10, 13, (30, 36, 40))
    t.set(6, 12, TEAL)
    t.set(9, 12, TEAL)
    t.rect(0, 0, 15, 0, lit(STEEL, 20))
    t.save('block/armor_station_top.png')


def round11():
    armor_station_front()
    armor_station_side()
    armor_station_top()


# ------------------------------------------------------------------ round 12: company employees out in the world
EMPLOYEE_LOOKS = [
    # skin, hair, shirt, tie (None = open collar), slacks, long hair
    ((224, 182, 148), (70, 50, 34), (238, 240, 244), (150, 30, 40), (54, 58, 70), False),
    ((150, 104, 72), (26, 22, 20), (170, 200, 232), None, (90, 80, 66), False),
    ((236, 196, 164), (196, 160, 90), (240, 226, 170), (40, 70, 130), (40, 42, 50), True),
    ((110, 74, 50), (34, 28, 26), (196, 180, 220), None, (60, 62, 68), True),
]


def round12():
    for n in range(len(EMPLOYEE_LOOKS)):
        employee_entity(n)


# ------------------------------------------------------------------ round 12b: the takeover
VEIN = (172, 194, 216)          # the goop's blue-grey veins (living goop's spot colour, a touch darker)
VEIN_CORE = (146, 170, 198)
GRASS_FRAY = (92, 138, 62)
PULSE_FRAMES = 20


def _torus_seeds(n, seed, min_d=4.2):
    """Cell centres on a 16x16 torus (distances wrap), kept apart so the cells come out even-ish."""
    rng = random.Random(seed)
    pts = []
    while len(pts) < n:
        x, y = rng.uniform(0, 16), rng.uniform(0, 16)
        if all(_wrap_d(x, y, a, b) >= min_d for a, b in pts):
            pts.append((x, y))
    return pts


def _wrap_d(x0, y0, x1, y1):
    dx = abs(x0 - x1)
    dy = abs(y0 - y1)
    return math.hypot(min(dx, 16 - dx), min(dy, 16 - dy))


def _cells(x, y, seeds):
    """Distance to the nearest and second-nearest cell centre (wrapping), and which cell this pixel is in."""
    ds = sorted((_wrap_d(x + 0.5, y + 0.5, a, b), i) for i, (a, b) in enumerate(seeds))
    return ds[0][0], ds[1][0], ds[0][1]


def _wave_noise(x, y, seed):
    """Smooth noise that repeats every 16 pixels both ways (sums of whole-period sines), for tiling textures."""
    rng = random.Random(seed)
    v = 0.0
    for _ in range(4):
        a, b = rng.choice((1, 1, 2)), rng.choice((0, 1, 1, 2))
        ph, amp = rng.uniform(0, math.tau), rng.uniform(0.5, 1.0)
        v += amp * math.sin(2 * math.pi * (a * x + b * y) / 16 + ph)
    return v / 3.0


GRASS_VARIANTS = ('', '_b', '_c')


def _membrane(seeds):
    out = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            d1, d2, _ = _cells(x, y, seeds)
            out[y][x] = d2 - d1
    return out


def goop_grass_tissue(frame, variant=0):
    """
    Round 17: goop grass as one living tissue instead of a flat tile. Big soft lobes of goop packed edge to edge, with
    blue-grey veins in the creases (thick in places, thread-thin in others) and faint capillaries across the lobes.
    The pattern wraps at every edge, so veins run on into the next block and a lawn reads as one organism with no grid.
    Three variants share exactly the same border but grow differently inside, and the game picks one per block, so the
    lawn doesn't repeat. A pulse of brighter fluid travels diagonally through the veins (the same moment on every
    block, so it rolls across the whole lawn) and the lobes swell very slightly with it.
    """
    t = Tex(seed=1720)
    base_seeds = _torus_seeds(5, 1723, min_d=5.6)
    border = _membrane(base_seeds)
    inner = border
    if variant:
        # Grow differently inside: the variant splits the lobe nearest the middle (b) or shifts it over (c). Only the
        # middle changes, so the blend below barely has to bend the veins to meet the shared border.
        mid = min(range(len(base_seeds)), key=lambda i: _wrap_d(base_seeds[i][0], base_seeds[i][1], 8, 8))
        seeds = list(base_seeds)
        mx, my = seeds[mid]
        if variant == 1:
            seeds.append(((mx + 3.2) % 16, (my + 2.4) % 16))
            seeds[mid] = ((mx - 1.2) % 16, (my - 0.9) % 16)
        else:
            seeds[mid] = ((mx - 2.2) % 16, (my + 2.0) % 16)
        inner = _membrane(seeds)
    fine = _torus_seeds(13, 1724 + variant, min_d=2.6)
    rng = random.Random(1722 + variant)
    membrane = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)                 # 0 on the border: every variant matches its neighbours there
            w = min(1.0, max(0.0, (edge - 1) / 3.0))
            membrane[y][x] = border[y][x] * (1 - w) + inner[y][x] * w
    phase = frame / PULSE_FRAMES
    for y in range(16):
        for x in range(16):
            m = membrane[y][x]
            width = 0.55 + 0.45 * _wave_noise(x, y, 1726)          # veins swell and thin along their length
            # light from the top left: each lobe a soft dome (on the border, compare with the wrapped border field)
            up_left = membrane[y - 1][x - 1] if x and y else border[(y - 1) % 16][(x - 1) % 16]
            slope = m - up_left
            wave = math.cos(2 * math.pi * ((x + y) / 16.0 - phase))
            crest = max(0.0, wave) ** 3
            tint = _wave_noise(x, y, 1727)
            surface = mix(GOOP, (234, 238, 242) if tint < 0 else (246, 238, 220), min(1.0, abs(tint)) * 0.6)
            if m < width:                                            # vein
                c = mix(VEIN_CORE, VEIN, min(1.0, m / max(0.2, width)))
                c = mix(lit(c, int(30 * crest)), (222, 238, 252), 0.55 * crest)
            elif m < width + 1.6:                                    # crease shading into the vein
                k = (m - width) / 1.6
                c = lit(mix(VEIN, surface, 0.45 + 0.55 * k), int(12 * crest * (1 - k)))
            else:                                                    # the lobe's surface
                h = min(1.0, (m - width - 1.6) / 3.0)
                c = lit(surface, int(-4 + 6 * h + 2 * wave))
                f1, f2, _ = _cells(x, y, fine)
                if f2 - f1 < 0.45 and min(x, y, 15 - x, 15 - y) > 1:  # capillaries, barely there (not on the border)
                    c = mix(c, VEIN, 0.22 + 0.2 * crest)
            noise = rng.randint(-2, 2) if min(x, y, 15 - x, 15 - y) > 0 else 0   # border pixels identical in every variant
            c = lit(c, int(max(-10, min(10, slope * 5))) + noise)
            t.set(x, y, c)
    glints = random.Random(1728 + variant)
    for _ in range(3):                                               # wet glints on a few lobes
        x, y = glints.randrange(2, 14), glints.randrange(2, 14)
        if membrane[y][x] > 2.4:
            t.set(x, y, (255, 255, 250))
    return t


def goop_grass_top():
    for v, suffix in enumerate(GRASS_VARIANTS):
        strip = Image.new('RGBA', (16, 16 * PULSE_FRAMES))
        for f in range(PULSE_FRAMES):
            strip.paste(goop_grass_tissue(f, v).im, (0, 16 * f))
        path = os.path.join(ROOT, 'block/goop_grass_top%s.png' % suffix)
        strip.save(path)
        with open(path + '.mcmeta', 'w') as out:
            out.write('{\n  "animation": {\n    "frametime": 3,\n    "interpolate": true\n  }\n}\n')


def goop_grass_edge():
    """
    Overlay for an edge of goop grass that borders anything else (drawn for the north edge; the model turns it for the
    others). The goop thins into rounded lobes there: ground shows between them, under a thin film of goop at first and
    in shadow right under the goop's soft lip.
    """
    t = Tex(seed=1730)
    rng = random.Random(1731)
    reach = []                                            # rows of ground showing per column (0 = a lobe reaches the edge)
    for x in range(16):
        w = 2.2 + 1.5 * math.sin(2 * math.pi * x / 8 + 0.9) + 0.8 * math.sin(2 * math.pi * x / 5.3 + 2.4)
        reach.append(max(0, min(5, int(round(w)))))
    reach[0] = reach[15] = min(reach[0], 1)               # corners meet the next edge's overlay cleanly
    for x in range(16):
        r = reach[x]
        for y in range(r):
            base = mix(GRASS_FRAY, (120, 92, 60), rng.choice([0.0, 0.0, 0.2, 0.45]))
            if y == r - 1:
                c = lit(base, -26)                        # shadow right under the lip
            elif y == r - 2:
                c = mix(lit(base, -10), GOOP, 0.35)       # a thin film of goop creeping ahead
            else:
                c = lit(base, rng.randint(-8, 2))
            t.set(x, y, c)
        if r > 0:
            t.set(x, r, lit(GOOP, 7))                     # the goop's soft lit lip
    t.save('block/goop_grass_edge.png')


def dirt_fill(t, x0, y0, x1, y1, seed):
    rng = random.Random(seed)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            base = rng.choice([(134, 96, 67), (121, 85, 58), (150, 108, 74), (108, 76, 52)])
            t.set(x, y, base)


def goop_grass_side():
    """Dirt under a thick cap of goop tissue that hangs down in rounded lobes, wrapping at the sides so the cap runs on
    along a slope, with a vein in its crease and thin blue-grey roots reaching down into the soil."""
    t = Tex(seed=1212)
    dirt_fill(t, 0, 0, 15, 15, 1213)
    rng = random.Random(1740)
    depths = []
    for x in range(16):                                   # periodic cap depth: seamless from block to block
        d = 4.2 + 1.5 * math.sin(2 * math.pi * x / 16 + 0.8) + 1.0 * math.sin(2 * math.pi * 3 * x / 16 + 2.0)
        depths.append(max(3, int(round(d))))
    for x in range(16):
        depth = depths[x]
        for y in range(depth):
            if y == 0:
                c = lit(GOOP, 10)                         # lit top edge, where it meets the top face
            elif y == depth - 1:
                c = lit(GOOP, -7)                         # underside of the lobe, in its own shadow
            else:
                c = lit(GOOP, rng.randint(-3, 3))
            t.set(x, y, c)
        crease = min(2, depth - 2)                        # a vein running along the cap
        if crease >= 1 and (x % 5) != 2:
            t.set(x, crease, mix(VEIN, GOOP, 0.5))
        t.adjust(x, depth, -24)                           # shadow the cap casts on the soil
    for x0 in (3, 9, 14):                                 # roots
        x = x0
        for y in range(depths[x0] + 1, 15):
            if rng.random() < 0.3:
                x = (x + rng.choice((-1, 1))) % 16
            if rng.random() < 0.85:
                t.set(x, y, mix(VEIN_CORE, (120, 90, 64), 0.2 + 0.04 * y))
    t.save('block/goop_grass_side.png')


def round12b():
    goop_grass_top()
    goop_grass_side()
    goop_grass_edge()
    founder_entity()


# ------------------------------------------------------------------ round 13: Enriched Goop Block, liquid Goop
ENRICHED = (150, 222, 240)


def enriched_goop_block():
    """
    Round 15: the Goop Block's gel look, bluer and darker, with a glimmer: little four-point sparkles twinkle on the
    shell in turn (an animated texture), and a few bright facets sit in the core.
    """
    frames = 24
    rng = random.Random(1313)
    base, hi, lo = (118, 172, 222), (198, 232, 255), (52, 96, 156)
    shell = Tex(16, 16 * frames, seed=131)
    sparkles = [(7, 5, 0), (11, 9, 6), (5, 10, 12), (10, 12, 18), (12, 4, 3)]
    # Brightness of a sparkle over its life: a dot, a star, a dot, gone.
    life = [0.35, 0.7, 1.0, 1.0, 0.6, 0.3]
    for f in range(frames):
        gel_shell(shell, 16 * f, base, hi, lo, 190, random.Random(1313))
        for sx, sy, start in sparkles:
            age = (f - start) % frames
            if age >= len(life):
                continue
            b = life[age]
            oy = 16 * f
            shell.set(sx, oy + sy, mix(hi, (255, 255, 255), b), clamp(170 + 85 * b))
            if b >= 0.7:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    shell.set(sx + dx, oy + sy + dy, mix(base, (235, 250, 255), b), clamp(150 + 90 * b))
            if b >= 1.0:
                for dx, dy in ((2, 0), (-2, 0), (0, 2), (0, -2)):
                    shell.set(sx + dx, oy + sy + dy, mix(base, hi, 0.8), 200)
    shell.save('block/enriched_goop_block.png')
    with open(os.path.join(ROOT, 'block', 'enriched_goop_block.png.mcmeta'), 'w') as out:
        out.write('{\n  "animation": {\n    "frametime": 3\n  }\n}\n')
    core = Tex(seed=132)
    gel_core(core, (92, 146, 206), (30, 62, 118), rng)
    # Facets where the enrichment set in.
    for x, y in ((5, 5), (10, 7), (7, 10), (11, 11)):
        core.set(x, y, (225, 248, 255), 250)
        core.blend(x + 1, y + 1, (40, 90, 150), 0.6)
    core.save('block/enriched_goop_block_core.png')
    gel_model('enriched_goop_block')


def liquid_frames(name, base, deep, frames, flow):
    """An animated, seamlessly tiling liquid: slow lumps drifting through, plus a .mcmeta to animate it."""
    t = Tex(16, 16 * frames, seed=sum(map(ord, name)))
    rng = random.Random(len(name) * 97 + frames)
    blobs = [(rng.uniform(0, 16), rng.uniform(0, 16), rng.uniform(2.2, 4.2), rng.uniform(0, math.tau)) for _ in range(9)]
    for f in range(frames):
        phase = f / frames
        for y in range(16):
            for x in range(16):
                v = 0.0
                for bx, by, r, p in blobs:
                    if flow:
                        cy = (by + phase * 16) % 16
                        cx = bx + 0.6 * math.sin(p + phase * math.tau)
                    else:
                        cx = (bx + 1.2 * math.sin(p + phase * math.tau)) % 16
                        cy = (by + 1.2 * math.cos(p + phase * math.tau)) % 16
                    dx = min(abs(x - cx), 16 - abs(x - cx))
                    dy = min(abs(y - cy), 16 - abs(y - cy))
                    d = math.hypot(dx, dy)
                    if d < r:
                        v += (1 - d / r) ** 2
                c = mix(deep, base, min(1.0, 0.35 + 0.5 * v))
                t.set(x, y + 16 * f, lit(c, int(6 * math.sin((x + y + f) * 0.9))))
    t.save('block/%s.png' % name)
    with open(os.path.join(ROOT, 'block', '%s.png.mcmeta' % name), 'w') as out:
        out.write('{\n  "animation": {\n    "frametime": %d,\n    "interpolate": true\n  }\n}\n' % (3 if flow else 4))


def round13():
    enriched_goop_block()
    liquid_frames('liquid_goop_still', GOOP, (198, 192, 176), 32, False)
    liquid_frames('liquid_goop_flow', GOOP, (198, 192, 176), 32, True)
    liquid_frames('liquid_enriched_goop_still', mix(GOOP, ENRICHED, 0.6), (70, 150, 190), 32, False)
    liquid_frames('liquid_enriched_goop_flow', mix(GOOP, ENRICHED, 0.6), (70, 150, 190), 32, True)
    bucket('goop_bucket', GOOP)
    bucket('enriched_goop_bucket', mix(GOOP, ENRICHED, 0.6))


def synergy_battery():
    """A squat battery cell: dark casing, company-white cap, cyan charge band."""
    t = Tex(seed=142)
    dark = (60, 64, 72)
    cyan = (90, 220, 235)
    for y in range(3, 14):
        for x in range(4, 12):
            c = lit(dark, 18 - (x - 4) * 4)
            if 7 <= y <= 9:
                c = mix(cyan, (255, 255, 255), 0.25 if y == 7 else 0.0)
            t.set(x, y, c)
    for x in range(6, 10):
        t.set(x, 2, (236, 232, 222))
    for x in range(4, 12):
        t.set(x, 3, (236, 232, 222))
    t.set(5, 5, (130, 136, 146))
    t.set(5, 11, (130, 136, 146))
    t.glow(7.5, 8, 4.0, cyan, 0.2)
    t.outline(-70)
    t.save('item/synergy_battery.png')


def round14():
    company_alloy()
    synergy_battery()


ALLOY = (206, 202, 190)
ALLOY_SHEEN = (150, 205, 228)


def laser_bolt():
    """The laser's streak: white hot down the middle, fading to clear at the edges."""
    t = Tex(16, 16, seed=1505)
    for y in range(16):
        edge = abs(y - 7.5) / 7.5
        a = max(0.0, 1.0 - edge ** 1.6)
        c = mix((255, 255, 255), (200, 235, 255), edge)
        for x in range(16):
            t.set(x, y, c, clamp(255 * a))
    t.save('entity/laser_bolt.png')


def round15():
    for piece in ('helmet', 'chestplate', 'leggings', 'boots'):
        armor_icon('company_alloy', piece)
    armor_layers('company_alloy')
    company_alloy_block()
    company_alloy_shield()
    company_alloy_rifle()
    laser_bolt()


# ------------------------------------------------------------------ round 15: the Union
UNION_PURPLE = (150, 92, 200)


def uplink_front():
    t = Tex(seed=1503)
    shaded_panel(t, 0, 0, 15, 15, DARK_STEEL, noise=3, grad=6)
    # Three rack units, each with a row of LEDs and vent slots.
    for i, y0 in enumerate((2, 6, 10)):
        t.rect(2, y0, 13, y0 + 2, PLASTIC)
        t.inset(2, y0, 13, y0 + 2, hi=14, lo=-26)
        for x in range(8, 13, 2):
            t.set(x, y0 + 1, lit(PLASTIC, -18))
        for k, x in enumerate((3, 4, 5)):
            on = (i + k) % 3 != 2
            t.set(x, y0 + 1, (110, 200, 255) if on else (40, 70, 100))
            if on:
                t.glow(x, y0 + 1, 1.2, (110, 200, 255), 0.25)
    t.rect(6, 14, 9, 14, COMPANY)                    # a company-blue label at the foot
    t.save('block/uplink_front.png')


def uplink_side():
    t = Tex(seed=1504)
    shaded_panel(t, 0, 0, 15, 15, DARK_STEEL, noise=3, grad=6)
    for y in range(3, 13, 2):
        t.rect(4, y, 11, y, lit(DARK_STEEL, -24))    # vents
        t.rect(4, y + 1, 11, y + 1, lit(DARK_STEEL, 10))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.screw(x, y)
    t.save('block/uplink_side.png')


def living_goop():
    """The slime layout (64 x 32) in goop: a see-through white shell with a brighter rim and a gloss, a paler opaque core
    inside it, and hollow dark eyes and mouth on the core."""
    t = Tex(64, 32, seed=1540)
    rng = random.Random(1541)
    for yy in range(32):
        for xx in range(64):
            t.set(xx, yy, (0, 0, 0), 0)

    def shell(name, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                edge = xx in (x, x + w - 1) or yy in (y, y + h - 1)
                c = lit(GOOP, (10 if edge else -6) + rng.choice((0, 0, -5, 4)))
                t.set(xx, yy, c, 210 if edge else 150)
        if name not in ('bottom',):
            t.set(x + 1, y + 1, (255, 255, 255), 235); t.set(x + 2, y + 1, (255, 255, 255), 200)
            t.set(x + 1, y + 2, (255, 255, 255), 200)
    box(t, 0, 0, 8, 8, 8, shell)

    def core(name, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                local = (yy - y) / max(1, h - 1)
                t.set(xx, yy, lit((232, 228, 216), int(6 - 18 * local) + rng.choice((0, 0, -6, 5))))
    box(t, 0, 16, 6, 6, 6, core)

    def hollow(name, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                t.set(xx, yy, (38, 38, 46))
    box(t, 32, 0, 2, 2, 2, hollow)
    box(t, 32, 4, 2, 2, 2, hollow)
    box(t, 32, 8, 1, 1, 1, hollow)
    t.save('entity/living_goop.png')


def round15_boss():
    herobrine_entity(False)
    herobrine_entity(True)
    living_goop()


def round15_union():
    for f in (union_card, pink_slip, uplink_front, uplink_side, uplink_top, world_seed, round15_boss):
        f()


# ================================================================== texture overhaul (round 15b): people
# Every person is drawn the same way: each face of each box gets volume shading (lighter at the top, darker at the
# bottom, rounder at the edges), a material grain (skin, cotton, wool twill, denim, leather, hair strands), then the
# details: faces with brows, eyes, noses and mouths; collars, lapels, seams, folds, pockets, buttons; belts, cuffs,
# knuckles and shoes with soles and a shine.
SIDES = ('front', 'left', 'back', 'right')
PART_BOXES = {'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4),
              'rarm': (40, 16, 4, 12, 4), 'larm': (32, 48, 4, 12, 4), 'rleg': (0, 16, 4, 12, 4), 'lleg': (16, 48, 4, 12, 4)}


def skin_faces(u, v, w, h, d):
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


def grain(mat, gx, gy, rng):
    if mat == 'skin':
        return rng.choice((0, 0, 0, 1, -1, 2, -2))
    if mat == 'cotton':
        return rng.choice((0, 0, 1, -1, 2, -2, -3))
    if mat == 'wool':
        return (-4 if (gx + gy) % 3 == 0 else 1) + rng.choice((0, 0, 1, -1, -2))
    if mat == 'denim':
        return (-5 if gx % 2 == 0 else 1) + (10 if rng.random() < 0.06 else 0) + rng.choice((0, 1, -1, -2))
    if mat == 'leather':
        return rng.choice((0, 0, 2, -2, -4, 3))
    if mat == 'metal':
        return rng.choice((0, 0, 3, -3, 5, -1))
    if mat == 'plastic':
        return rng.choice((0, 0, 0, 1, -1))
    if mat == 'goop':
        return rng.choice((0, 0, 3, -3, -6, 5))
    return rng.choice((0, 1, -1))


class Person:
    """A 64 x 64 player-layout skin, painted part by part and face by face."""

    def __init__(self, seed, w=64, h=64):
        self.t = Tex(w, h, seed=seed)
        self.rng = random.Random(seed * 7 + 1)

    def rect(self, part, face):
        return skin_faces(*PART_BOXES[part])[face]

    def vol(self, part, face, base, mat, rows=None, cols=None, cyl=True, light=0):
        """Fills (some of) a face with volume shading and material grain. Gradients use the whole face's height."""
        x0, y0, w, h = self.rect(part, face)
        r0, r1 = rows if rows else (0, h - 1)
        c0, c1 = cols if cols else (0, w - 1)
        for j in range(max(0, r0), min(h - 1, r1) + 1):
            for i in range(max(0, c0), min(w - 1, c1) + 1):
                v = light
                if face in SIDES:
                    v += 12 - 27 * (j / max(1, h - 1))
                    if cyl and w >= 3:
                        e = abs((i + 0.5) / w - 0.5) * 2
                        v += 7 - 21 * e * e
                elif face == 'top':
                    v += 10
                else:
                    v -= 22
                v += grain(mat, x0 + i, y0 + j, self.rng)
                self.t.set(x0 + i, y0 + j, lit(base, round(v / 3) * 3))

    def fill(self, part, base, mat, rows=None, ends=True, **kw):
        """A whole part, or a band of rows around all four sides (plus its top/bottom when {@code ends})."""
        for f in SIDES:
            self.vol(part, f, base, mat, rows=rows, **kw)
        if ends:
            x0, y0, w, h = self.rect(part, 'front')
            if rows is None or rows[0] == 0:
                self.vol(part, 'top', base, mat, **kw)
            if rows is None or rows[1] >= h - 1:
                self.vol(part, 'bottom', base, mat, **kw)

    def px(self, part, face, i, j, c, a=255):
        x0, y0, w, h = self.rect(part, face)
        if 0 <= i < w and 0 <= j < h:
            self.t.set(x0 + i, y0 + j, c, a)

    def adj(self, part, face, i, j, d):
        x0, y0, w, h = self.rect(part, face)
        if 0 <= i < w and 0 <= j < h:
            self.t.adjust(x0 + i, y0 + j, d)

    def get(self, part, face, i, j):
        x0, y0, w, h = self.rect(part, face)
        return self.t.get(x0 + i, y0 + j)

    def row(self, part, j, c=None, d=0, faces=SIDES):
        """One row all the way round a limb: a belt, a cuff, a sole line."""
        for f in faces:
            x0, y0, w, h = self.rect(part, f)
            for i in range(w):
                if c is not None:
                    self.t.set(x0 + i, y0 + j, lit(c, d + grain('leather', i, j, self.rng)))
                else:
                    self.t.adjust(x0 + i, y0 + j, d)

    def clear(self, part, face, rows=None):
        x0, y0, w, h = self.rect(part, face)
        r0, r1 = rows if rows else (0, h - 1)
        for j in range(r0, r1 + 1):
            for i in range(w):
                self.t.set(x0 + i, y0 + j, (0, 0, 0), 0)

    def save(self, rel):
        self.t.save(rel)


# -- heads
def hair_mask(style, face, i, j):
    back_half = (i <= 3) if face == 'right' else (i >= 4)
    if face == 'top':
        return True
    if face == 'bottom':
        return False
    if style == 'long':
        if face == 'front':
            return j <= 1 or (i in (0, 7) and j <= 6) or (j == 2 and i in (1, 6))
        if face == 'back':
            return True
        ear = (j in (4, 5)) and ((i in (3, 4)) if face == 'right' else (i in (3, 4)))
        return j <= 7 and not ear
    if style == 'receding':
        if face == 'front':
            return j == 0 and i not in (3, 4) or (j == 1 and i in (0, 7))
        if face == 'back':
            return j <= 5
        return j <= 1 or (j <= 4 and back_half)
    if style == 'curly':
        if face == 'front':
            return j <= 1 or (j == 2 and i in (0, 1, 3, 6, 7))
        if face == 'back':
            return j <= 6
        return j <= 3 or (j <= 5 and back_half)
    if style == 'slick':
        if face == 'front':
            return j <= 1 or (j == 2 and i in (0, 7))
        if face == 'back':
            return j <= 4
        return j <= 2 or (j <= 3 and back_half)
    if style == 'steve':
        if face == 'front':
            return j <= 1 or (j == 2 and i in (0, 7))
        if face == 'back':
            return j <= 5
        return j <= 1 or (j <= 3 and back_half)
    # short
    if face == 'front':
        return j <= 1 or (j == 2 and i in (0, 7))
    if face == 'back':
        return j <= 5
    return j <= 2 or (j <= 4 and back_half)


def draw_head(p, skin, hair, style='short', eyes='normal', iris=(60, 80, 110), mouth='neutral', stubble=None,
              mustache=None, sunken=False):
    for f in ('top', 'bottom') + SIDES:
        p.vol('head', f, skin, 'skin', cyl=(f in SIDES))
    # Hair: strands (each column keeps its own offset), lighter on top, a shadow line where it meets skin.
    strands = [p.rng.choice((-7, -3, 0, 0, 3, 6)) for _ in range(8)]
    for f in ('top',) + SIDES:
        x0, y0, w, h = p.rect('head', f)
        for j in range(h):
            for i in range(w):
                if not hair_mask(style, f, i, j):
                    continue
                v = strands[i % 8] + grain('cotton', i, j, p.rng)
                if f == 'top':
                    v += 8 + (6 if (i + j) % 5 == 0 else 0)
                else:
                    v += 6 - 3 * j
                    if j + 1 < h and not hair_mask(style, f, i, j + 1):
                        v -= 8                                             # the edge of the hair, in its own shade
                p.px('head', f, i, j, lit(hair, round(v / 2) * 2))
        if f != 'top':
            for j in range(1, h):
                for i in range(w):
                    if hair_mask(style, f, i, j - 1) and not hair_mask(style, f, i, j):
                        p.adj('head', f, i, j, -12)                         # hair casts a shadow on the skin
    if style == 'slick':
        for i in (1, 2, 3, 5):
            p.adj('head', 'front', i, 0, 22)                                # brilliantine
        for i in range(2, 6):
            p.adj('head', 'top', i, 4, 18)
    # Ears.
    for f, ex in (('right', 4), ('left', 3)):
        if not hair_mask(style, f, ex, 4):
            p.px('head', f, ex, 4, lit(skin, -6)); p.px('head', f, ex, 5, lit(skin, -12))
            p.adj('head', f, ex + (1 if f == 'right' else -1), 4, -16)
    # Face.
    F = 'front'
    brow = lit(hair, -18) if sum(hair[:3]) > 150 else lit(hair, -6)
    if eyes == 'sunglasses':
        for i in range(1, 7):
            p.px('head', F, i, 3, (34, 34, 40)); p.px('head', F, i, 4, (18, 18, 24))
        p.px('head', F, 1, 3, (60, 60, 70)); p.px('head', F, 2, 3, (130, 140, 160)); p.px('head', F, 5, 3, (130, 140, 160))
        p.px('head', F, 3, 4, lit(skin, -22)); p.px('head', F, 4, 4, lit(skin, -22))        # the bridge
        p.px('head', F, 0, 3, (24, 24, 28)); p.px('head', F, 7, 3, (24, 24, 28))           # arms of the frame
        p.px('head', F, 1, 2, brow); p.px('head', F, 6, 2, brow)
    else:
        for i in (1, 2, 5, 6):
            p.px('head', F, i, 3, brow if i in (2, 5) or eyes != 'goop' else lit(brow, -10))
        if eyes == 'goop':
            for i in (1, 2, 5, 6):
                p.px('head', F, i, 4, (252, 252, 246))
            if sunken:
                for i in (1, 2, 5, 6):
                    p.adj('head', F, i, 5, -14)
                p.adj('head', F, 0, 4, -10); p.adj('head', F, 7, 4, -10); p.adj('head', F, 3, 4, -8); p.adj('head', F, 4, 4, -8)
        else:
            p.px('head', F, 1, 4, (246, 246, 244)); p.px('head', F, 2, 4, iris)
            p.px('head', F, 6, 4, (246, 246, 244)); p.px('head', F, 5, 4, iris)
            p.adj('head', F, 2, 5, -6); p.adj('head', F, 5, 5, -6)
        if eyes == 'glasses':
            frame = (40, 40, 46)
            for i in (0, 1, 2, 3):
                p.px('head', F, i if i < 3 else 3, 3, frame) if i != 3 else None
            for i in (1, 2, 5, 6):
                p.px('head', F, i, 3, frame)
            p.px('head', F, 0, 4, frame); p.px('head', F, 3, 4, frame); p.px('head', F, 4, 4, frame); p.px('head', F, 7, 4, frame)
            p.px('head', F, 1, 4, (238, 246, 255)); p.px('head', F, 6, 4, (238, 246, 255))
    # Nose: lit on the left, a shadow on the right and under it.
    p.adj('head', F, 3, 5, 6); p.adj('head', F, 4, 5, -12); p.adj('head', F, 4, 6, -4)
    # Mouth.
    lip = mix(lit(skin, -40), (140, 60, 60), 0.25)
    if mustache:
        for i in range(2, 6):
            p.px('head', F, i, 6, lit(mustache, (6 if i in (2, 3) else -4)))
        p.px('head', F, 3, 7, lip); p.px('head', F, 4, 7, lit(lip, 10))
    else:
        if mouth == 'smile':
            p.px('head', F, 2, 6, lit(skin, -26)); p.px('head', F, 5, 6, lit(skin, -26))
            p.px('head', F, 3, 6, lip); p.px('head', F, 4, 6, lip)
            p.adj('head', F, 3, 7, -6); p.adj('head', F, 4, 7, -6)
        elif mouth == 'thin':
            p.px('head', F, 2, 6, lit(skin, -18)); p.px('head', F, 3, 6, lit(skin, -34)); p.px('head', F, 4, 6, lit(skin, -34))
            p.px('head', F, 5, 6, lit(skin, -12))
        else:
            p.px('head', F, 3, 6, lip); p.px('head', F, 4, 6, lit(lip, -6))
    # Cheeks and jaw.
    p.adj('head', F, 1, 5, 4); p.adj('head', F, 6, 5, 2)
    for j in (5, 6, 7):
        p.adj('head', F, 0, j, -8); p.adj('head', F, 7, j, -10)
    p.adj('head', F, 3, 7, -3); p.adj('head', F, 4, 7, -3)
    if stubble:
        for i, j in ((1, 6), (2, 7), (5, 7), (6, 6), (2, 6), (5, 6), (1, 7), (6, 7), (3, 7), (4, 7)):
            if p.rng.random() < 0.8:
                p.px('head', F, i, j, mix(p.get('head', F, i, j), stubble, 0.35))
        for f in ('left', 'right'):
            for j in (6, 7):
                for i in range(8):
                    if p.rng.random() < 0.4:
                        p.px('head', f, i, j, mix(p.get('head', f, i, j), stubble, 0.3))


# -- bodies
def draw_hands(p, part, skin, glove=None, cuff=None, cuff_row=9, watch=None):
    if cuff:
        p.fill(part, cuff, 'cotton', rows=(cuff_row, cuff_row), ends=False)
        p.row(part, cuff_row, d=4)
    hand = glove or skin
    p.fill(part, hand, 'leather' if glove else 'skin', rows=(cuff_row + 1, 11), ends=False)
    p.vol(part, 'bottom', lit(hand, 6), 'leather' if glove else 'skin')
    for f in SIDES:
        p.adj(part, f, 1, 11, -8); p.adj(part, f, 2, 11, -6)
    for i in range(4):
        p.adj(part, 'front', i, 10, 8 if glove else 4)                    # knuckles catch the light
    if glove:
        p.adj(part, 'front', 1, 10, 14)
    if watch:
        p.row(part, cuff_row, c=(46, 40, 36))
        p.px(part, 'front', 1, cuff_row, watch); p.px(part, 'front', 2, cuff_row, lit(watch, 30))


def draw_shoes(p, part, shoe, rows=(10, 11), shine=True, laces=False):
    p.fill(part, shoe, 'leather', rows=rows, ends=False)
    p.vol(part, 'bottom', lit(shoe, -16), 'leather')
    p.row(part, rows[1], d=-14)                                                # the sole
    for f in SIDES:
        p.adj(part, f, 0, rows[1], -4)
    if shine:
        p.adj(part, 'front', 1, rows[0], 26); p.adj(part, 'front', 2, rows[0], 14)
    if laces:
        p.px(part, 'front', 1, rows[0], lit(shoe, 40)); p.px(part, 'front', 2, rows[0], lit(shoe, 30))


def draw_trousers(p, part, cloth, mat='wool', crease=True, hem=9):
    p.fill(part, cloth, mat)
    if crease:
        for j in range(0, hem + 1):
            p.adj(part, 'front', 1, j, 7); p.adj(part, 'front', 2, j, -3)
    outer = 'right' if part == 'rleg' else 'left'
    for j in range(12):
        p.adj(part, outer, 2 if outer == 'right' else 1, j, -7)            # side seam
    p.adj(part, 'front', 1, 6, -6); p.adj(part, 'front', 2, 5, -5)         # the knee
    p.row(part, hem, d=-5)


def draw_suit_body(p, jacket, shirt, tie=None, lapel=None, badge=None, pocket_square=None, back_text=None, belt=None):
    p.fill('body', jacket, 'wool')
    F = 'front'
    lap = lapel or lit(jacket, 14)
    # Shirt and tie in the V of the jacket.
    for j in range(0, 6):
        for i in (3, 4):
            p.px('body', F, i, j, lit(shirt, 4 - j * 2 + grain('cotton', i, j, p.rng)))
    p.px('body', F, 2, 0, lit(shirt, 6)); p.px('body', F, 5, 0, lit(shirt, 6))        # collar points
    if tie:
        p.px('body', F, 3, 1, lit(tie, 6)); p.px('body', F, 4, 1, lit(tie, -6))       # the knot
        for j in range(2, 9):
            for i in (3, 4):
                stripe = 10 if (j + i) % 3 == 0 else 0
                p.px('body', F, i, j, lit(tie, stripe - (6 if i == 4 else 0) - j))
        p.px('body', F, 3, 9, lit(tie, -14))
    # Lapels with a lit edge, the notch, and the jacket closing over the tie.
    for j in range(0, 6):
        p.px('body', F, 2, j, lit(lap, -j * 2)); p.px('body', F, 5, j, lit(lap, -4 - j * 2))
    p.px('body', F, 1, 1, lit(lap, -4)); p.px('body', F, 6, 1, lit(lap, -8))
    p.px('body', F, 1, 2, lit(jacket, -10)); p.px('body', F, 6, 2, lit(jacket, -10))
    for j in range(6, 12):
        p.adj('body', F, 4, j, -9); p.adj('body', F, 3, j, 4)
    for j in (7, 9):
        p.px('body', F, 3, j, lit(jacket, -26)); p.adj('body', F, 3, j - 1, 10)           # buttons
    # Pockets: breast welt and two flapped hip pockets.
    p.adj('body', F, 5, 3, -12); p.adj('body', F, 6, 3, -12)
    for i in (0, 1, 6, 7):
        p.adj('body', F, i, 8, -14); p.adj('body', F, i, 7, 6)
    if pocket_square:
        p.px('body', F, 6, 2, pocket_square); p.px('body', F, 5, 2, lit(pocket_square, -30))
    if badge:
        p.px('body', F, 6, 3, lit(badge, 30)); p.px('body', F, 5, 3, badge)
        p.px('body', F, 5, 4, lit(badge, -30)); p.px('body', F, 6, 4, lit(badge, -10))
    # Seams, collar at the back, a vent.
    for f in ('left', 'right'):
        for j in range(12):
            p.adj('body', f, 1, j, -7)
    p.row('body', 11, d=-8)
    for i in range(8):
        p.adj('body', 'back', i, 0, -8)
    for j in range(8, 12):
        p.adj('body', 'back', 4, j, -12)
    p.px('body', 'top', 3, 1, shirt); p.px('body', 'top', 4, 1, shirt)
    p.px('body', 'top', 3, 2, lit(shirt, -12)); p.px('body', 'top', 4, 2, lit(shirt, -12))
    if back_text:
        for i in range(1, 7):
            p.px('body', 'back', i, 2, lit(back_text, -4 if i % 2 else 6)); p.px('body', 'back', i, 3, lit(back_text, -18 if i % 3 == 0 else -4))
    if belt:
        leather, buckle = belt
        p.row('body', 9, c=leather)
        p.px('body', F, 3, 9, buckle); p.px('body', F, 4, 9, lit(buckle, -40))
        p.adj('body', F, 3, 8, -6); p.adj('body', F, 4, 8, -6)


def draw_suit_arm(p, part, jacket, skin, shirt, glove=None, cufflink=None):
    p.fill(part, jacket, 'wool')
    for f in ('front', 'back'):
        p.adj(part, f, 1, 6, -9); p.adj(part, f, 2, 5, -6); p.adj(part, f, 1, 5, 6)     # the elbow
    p.row(part, 8, d=-10)
    for i in range(4):
        p.adj(part, 'top', i, 3, -6)
    draw_hands(p, part, skin, glove=glove, cuff=shirt, cuff_row=9)
    if cufflink:
        p.px(part, 'left' if part == 'rarm' else 'right', 1, 9, cufflink)


# -- the people
def guard_entity():
    """Company security: navy suit, sunglasses, earpiece, badge, duty belt, gloves."""
    p = Person(42)
    skin, hair, suit, shirt, tie = (196, 146, 112), (46, 34, 28), (38, 44, 62), (236, 238, 240), (36, 76, 132)
    draw_head(p, skin, hair, 'short', eyes='sunglasses', mouth='thin', stubble=(60, 44, 36))
    # The earpiece: a little bud and a curly wire down into the collar.
    p.px('head', 'right', 4, 4, (28, 28, 32)); p.px('head', 'right', 4, 5, (60, 64, 72))
    for j in (6, 7):
        p.px('head', 'right', 5, j, (190, 200, 214) if j % 2 == 0 else (150, 160, 176))
    draw_suit_body(p, suit, shirt, tie=tie, badge=(214, 176, 64), back_text=(206, 212, 224),
                   belt=((20, 20, 24), (196, 200, 210)))
    # Holster on his right hip, radio on his left.
    for j in (9, 10, 11):
        p.px('body', 'right', 1, j, lit((26, 24, 24), 6 if j == 9 else -4 * (j - 9)))
        p.px('body', 'right', 2, j, lit((26, 24, 24), -6))
    p.px('body', 'right', 1, 9, (60, 58, 56))
    p.px('body', 'left', 2, 9, (40, 42, 46)); p.px('body', 'left', 2, 10, (30, 32, 36)); p.px('body', 'left', 1, 9, (90, 220, 120))
    for part in ('rarm', 'larm'):
        draw_suit_arm(p, part, suit, skin, shirt, glove=(30, 30, 34))
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, lit(suit, -4))
        draw_shoes(p, part, (22, 22, 26))
    p.save('entity/guard.png')


def founder_entity():
    """Brian: charcoal suit, white shirt, red tie, pocket square, gold cufflinks; slick black hair; goop eyes."""
    p = Person(1215)
    skin, hair, suit, shirt, tie = (216, 200, 188), (30, 26, 26), (34, 34, 40), (240, 240, 242), (128, 18, 26)
    draw_head(p, skin, hair, 'slick', eyes='goop', mouth='smile', sunken=True)
    draw_suit_body(p, suit, shirt, tie=tie, pocket_square=(244, 244, 244))
    for part in ('rarm', 'larm'):
        draw_suit_arm(p, part, suit, skin, shirt, cufflink=(226, 190, 80))
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, suit)
        draw_shoes(p, part, (16, 14, 14))
    p.save('entity/founder.png')
    # The eyes again, alone, for the layer that glows in the dark.
    e = Tex(64, 64, seed=1216)
    for ex in (1, 2, 5, 6):
        e.set(8 + ex, 8 + 4, (250, 250, 244))
    e.save('entity/founder_eyes.png')


def herobrine_entity(goop=False):
    """Brian with the suit off: his brother's face, the face most people here have, and eyes that are all goop. The
    goop version is the second phase: it runs from his eyes, from his collar and climbs from his hands and feet."""
    p = Person(1530 + goop)
    skin, hair, shirt, pants, shoe = (178, 128, 96), (58, 40, 26), (26, 152, 158), (50, 56, 140), (78, 76, 82)
    draw_head(p, skin, hair, 'steve', eyes='goop', mouth='neutral', stubble=(70, 48, 34), sunken=True)
    # A t-shirt: collar ring, folds, a hem.
    p.fill('body', shirt, 'cotton')
    F = 'front'
    for i in (2, 3, 4, 5):
        p.adj('body', F, i, 0, -14)
    p.px('body', F, 3, 0, lit(skin, -8)); p.px('body', F, 4, 0, lit(skin, -14))
    p.px('body', F, 3, 1, lit(shirt, -18))
    for i, j in ((2, 4), (5, 5), (1, 7), (6, 8), (3, 9), (4, 6)):
        p.adj('body', F, i, j, -10); p.adj('body', F, i, j - 1, 6)
    p.row('body', 11, d=-12)
    for f in ('left', 'right'):
        for j in range(12):
            p.adj('body', f, 1, j, -6)
    for part in ('rarm', 'larm'):
        p.fill(part, skin, 'skin')
        p.fill(part, shirt, 'cotton', rows=(0, 3), ends=False)
        p.vol(part, 'top', shirt, 'cotton')
        p.row(part, 3, d=-12)
        p.row(part, 4, d=-8)
        draw_hands(p, part, skin, cuff_row=9)
        p.adj(part, 'front', 1, 6, -5)
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, pants, mat='denim', crease=False)
        p.adj(part, 'front', 1, 1, -8); p.adj(part, 'front', 2, 1, -8)        # pocket
        p.adj(part, 'front', 1, 6, 10); p.adj(part, 'front', 2, 6, 6)        # worn knee
        draw_shoes(p, part, shoe, shine=False, laces=True)
        for f in SIDES:
            p.adj(part, f, 0, 0, -14); p.adj(part, f, 1, 0, -14); p.adj(part, f, 2, 0, -14); p.adj(part, f, 3, 0, -14)  # shirt hem shadow
        for j in (4, 5):
            p.adj(part, F, 0 if part == 'rleg' else 3, j, -8)                  # fold behind the knee
        p.adj(part, F, 1, 5, -10); p.adj(part, F, 2, 5, -6); p.adj(part, F, 1, 4, 8)   # knee crease
        for j in range(1, 9):
            p.adj(part, 'right' if part == 'rleg' else 'left', 3 if part == 'rleg' else 0, j, -8)   # outer seam
        p.row(part, 8, d=-10)                                                   # turned-up cuff
        p.row(part, 7, d=6)
    # Face: brow shadow over the goop eyes, nose shading, cheekbones, a hollow under the eyes.
    for i in (1, 2, 5, 6):
        p.adj('head', F, i, 3, -14)
        p.adj('head', F, i, 5, -8)
    p.adj('head', F, 3, 5, 10); p.adj('head', F, 4, 5, -6)
    p.adj('head', F, 3, 6, -12); p.adj('head', F, 4, 6, -16)
    p.adj('head', F, 0, 4, -10); p.adj('head', F, 7, 4, -10)
    p.adj('head', F, 0, 5, 6); p.adj('head', F, 7, 5, -4)
    for i in range(8):                                                          # hair strands
        if i % 3 == 1:
            p.adj('head', 'top', i, 2, 14); p.adj('head', 'top', i, 3, 10); p.adj('head', 'top', i, 5, -10)
            p.adj('head', F, i, 0, 10)
        if i % 3 == 2:
            p.adj('head', F, i, 1, -10)
    # Shirt: armpit shadows, a lit shoulder line, deeper folds pulled toward the belt.
    for j in (1, 2, 3):
        p.adj('body', F, 0, j, -12); p.adj('body', F, 7, j, -16)
    for i in range(1, 7):
        p.adj('body', F, i, 1, 6)
    for i, j in ((2, 9), (3, 10), (5, 9), (4, 10)):
        p.adj('body', F, i, j, -12)
    for part in ('rarm', 'larm'):
        for f in SIDES:
            x0, y0, w, h = p.rect(part, f)
            for i in range(w):
                p.adj(part, f, i, 2, 10)                                        # sleeve hem lip
        p.adj(part, 'front', 1, 7, -6); p.adj(part, 'front', 2, 7, -6)          # inside of the elbow
    if goop:
        goopify(p, p.rng)
    p.save('entity/herobrine_goop.png' if goop else 'entity/herobrine.png')


def goopify(p, rng):
    """Goop taking over a skin: out of the eyes and down the face, from the collar, up from the hands and feet."""
    def ooze(part, face, i, j, d=0):
        x0, y0, w, h = p.rect(part, face)
        if not (0 <= i < w and 0 <= j < h):
            return
        p.px(part, face, i, j, lit(GOOP, d + grain('goop', i, j, rng)))

    for i, run in ((1, 3), (2, 2), (5, 2), (6, 3)):
        for j in range(5, 5 + run):
            ooze('head', 'front', i, j, -6 * (j - 5))
        ooze('head', 'front', i, 5 + run - 1, -14)                        # the drip's tip, in shadow
    for part in ('rarm', 'larm', 'rleg', 'lleg'):
        for f in SIDES:
            x0, y0, w, h = p.rect(part, f)
            for i in range(w):
                top = h - (5 if part.endswith('leg') else 4) - rng.choice((0, 1, 1, 2, 3, 5))
                for j in range(top, h):
                    ooze(part, f, i, j, 10 if j == top else (-4 if j == h - 1 else 0))
                p.adj(part, f, i, top - 1, -10)                              # its edge sits on the cloth
        p.vol(part, 'bottom', GOOP, 'goop')
    for i, n in ((3, 5), (4, 7), (0, 3), (7, 5)):
        for j in range(n):
            ooze('body', 'front', i, j, -5 * j + (8 if j == 0 else 0))
    for i, n in ((2, 4), (5, 3)):
        for j in range(n):
            ooze('body', 'back', i, j, -5 * j)
    for i, j in ((2, 0), (5, 1), (3, 3), (6, 2)):
        ooze('head', 'top', i, j, 6)


def employee_entity(n):
    """Business casual: shirt (tie or open collar), slacks, belt, lanyard and badge, rolled sleeves."""
    skin, hair, shirt, tie, slacks, long_hair = EMPLOYEE_LOOKS[n]
    p = Person(1200 + n)
    style = 'long' if long_hair else ('short', 'curly', 'short', 'curly')[n]
    draw_head(p, skin, hair, style, eyes='normal', iris=((70, 100, 140), (60, 40, 30), (80, 120, 90), (50, 36, 28))[n],
              mouth='smile')
    F = 'front'
    p.fill('body', shirt, 'cotton')
    p.px('body', F, 2, 0, lit(shirt, 14)); p.px('body', F, 5, 0, lit(shirt, 14))        # collar points
    p.adj('body', F, 2, 1, -10); p.adj('body', F, 5, 1, -10)
    if tie:
        p.px('body', F, 3, 0, lit(tie, 4)); p.px('body', F, 4, 0, lit(tie, -8))
        for j in range(1, 8):
            p.px('body', F, 3, j, lit(tie, 4 - j)); p.px('body', F, 4, j, lit(tie, -8 - j))
    else:
        p.px('body', F, 3, 0, skin); p.px('body', F, 4, 0, lit(skin, -8)); p.px('body', F, 3, 1, lit(skin, -12))
        for j in (3, 5, 7):
            p.px('body', F, 4, j, lit(shirt, -26)); p.adj('body', F, 4, j - 1, 8)
        for j in range(2, 9):
            p.adj('body', F, 3, j, -5)
    p.adj('body', F, 1, 2, -10); p.adj('body', F, 2, 2, -10)                   # shirt pocket
    for i, j in ((2, 8), (5, 8), (6, 7), (1, 5)):
        p.adj('body', F, i, j, -10)                                            # tucked-in folds
    p.row('body', 9, c=(44, 32, 26))
    p.px('body', F, 3, 9, (200, 196, 180)); p.px('body', F, 4, 9, (140, 136, 120))
    p.fill('body', slacks, 'wool', rows=(10, 11), ends=False)
    p.vol('body', 'bottom', slacks, 'wool')
    for f in ('left', 'right'):
        for j in range(9):
            p.adj('body', f, 1, j, -6)
    # Lanyard and badge.
    strap = (40, 90, 150)
    for i, j in ((1, 0), (1, 1), (2, 2), (6, 0), (6, 1), (5, 2)):
        p.px('body', F, i, j, lit(strap, 8 if j == 0 else -2 * j))
    p.px('body', F, 5, 3, (226, 190, 80)); p.px('body', F, 6, 3, lit(COMPANY, 6))
    p.px('body', F, 5, 4, (246, 246, 242)); p.px('body', F, 6, 4, (150, 120, 100))
    p.px('body', F, 5, 5, (220, 222, 226)); p.px('body', F, 6, 5, (200, 202, 208))
    p.px('body', 'back', 1, 0, strap); p.px('body', 'back', 6, 0, strap)
    for part in ('rarm', 'larm'):
        p.fill(part, shirt, 'cotton')
        p.row(part, 5, d=10); p.row(part, 6, d=-14)                            # rolled sleeves
        p.fill(part, skin, 'skin', rows=(7, 11), ends=False)
        draw_hands(p, part, skin, cuff_row=9, watch=(200, 200, 210) if part == 'larm' and n % 2 == 0 else None)
        p.fill(part, skin, 'skin', rows=(7, 9), ends=False) if not (part == 'larm' and n % 2 == 0) else None
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, slacks)
        draw_shoes(p, part, (40, 30, 24))
    p.save('entity/employee_%d.png' % n)


def researcher_entity():
    """Dr. Pike: lab coat over a blue shirt and tie, glasses, grey hair going back, a neat moustache."""
    p = Person(77)
    skin, hair, coat, shirt, tie = (214, 170, 134), (168, 168, 172), (238, 240, 244), (150, 190, 230), (36, 80, 140)
    draw_head(p, skin, hair, 'receding', eyes='glasses', iris=(70, 90, 110), mustache=(150, 150, 156))
    F = 'front'
    p.fill('body', coat, 'cotton', light=-2)
    for j in range(0, 7):
        for i in (3, 4):
            p.px('body', F, i, j, lit(shirt, 2 - j * 2))
    p.px('body', F, 3, 1, lit(tie, 6)); p.px('body', F, 4, 1, lit(tie, -6))
    for j in range(2, 7):
        p.px('body', F, 3, j, lit(tie, -j)); p.px('body', F, 4, j, lit(tie, -8 - j))
    for j in range(7, 12):
        p.px('body', F, 3, j, lit(coat, -26)); p.px('body', F, 4, j, lit(coat, -34))   # the coat hangs open
    for j in range(0, 12):
        p.adj('body', F, 2, j, 8 if j < 5 else -6); p.adj('body', F, 5, j, 4 if j < 5 else -10)
    p.adj('body', F, 1, 1, -8); p.adj('body', F, 6, 1, -10)                      # lapel notches
    p.adj('body', F, 5, 3, -12); p.adj('body', F, 6, 3, -12)                      # breast pocket
    p.px('body', F, 5, 2, (200, 40, 50)); p.px('body', F, 6, 2, (40, 70, 170))   # pens
    p.px('body', F, 1, 3, (226, 190, 80)); p.px('body', F, 1, 4, (246, 246, 242))  # badge
    for i in (0, 1, 6, 7):
        p.adj('body', F, i, 8, -12)
    for part in ('rarm', 'larm'):
        p.fill(part, coat, 'cotton', light=-2)
        p.adj(part, 'front', 1, 6, -8); p.adj(part, 'front', 2, 5, -6)
        p.row(part, 8, d=-12)
        draw_hands(p, part, skin, cuff=lit(shirt, -4), cuff_row=9)
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, (72, 74, 82))
        p.fill(part, coat, 'cotton', rows=(0, 3), ends=False, light=-4)
        p.vol(part, 'top', coat, 'cotton')
        p.row(part, 3, d=-14)
        draw_shoes(p, part, (70, 46, 32))
    p.save('entity/researcher.png')


# ================================================================== texture overhaul (round 15b): gear
def diag_coords(x, y):
    """For items drawn along the bottom-left to top-right diagonal: (along, across). along runs 0 at the bottom left
    to 15 at the top right; across is 0 on the center line, negative toward the top left (lit) side."""
    return (x - y + 15) / 2.0, (x + y - 15) / 2.0


def edge_outline(t, color=(26, 28, 34)):
    """Adds a dark outline just outside the shape (vanilla item style), on the four sides of each opaque pixel."""
    add = []
    for y in range(t.h):
        for x in range(t.w):
            if t.opaque(x, y):
                continue
            if any(t.opaque(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                add.append((x, y))
    for x, y in add:
        t.set(x, y, color)


def company_alloy_rifle():
    """The laser rifle, held like a crossbow: polymer stock with a rubber butt pad, pistol grip and trigger guard, an
    alloy receiver with panel lines and a glowing company-blue cell, a scope with a lens glint, a vented barrel shroud
    and a white-hot emitter. Drawn along the diagonal in (along, across) = (x - y, x + y) steps."""
    t = Tex(seed=1504)
    poly, alloy = (64, 68, 80), ALLOY
    cell, hot = (100, 205, 250), (236, 252, 255)
    parts = [  # (name, along range, across range); across 15 is the center line, smaller is the lit top-left side
        ('hot', (11, 15), (15, 16)),
        ('barrel', (3, 10), (14, 16)),
        ('receiver', (-5, 2), (13, 17)),
        ('scope', (-4, 3), (11, 12)),
        ('grip', (-7, -4), (18, 20)),
        ('guard', (-3, 0), (18, 19)),
        ('wrist', (-9, -6), (14, 16)),
        ('stock', (-13, -10), (13, 17)),
    ]
    for y in range(16):
        for x in range(16):
            a, s = x - y, x + y
            for name, (a0, a1), (s0, s1) in parts:
                if a0 <= a <= a1 and s0 <= s <= s1:
                    break
            else:
                continue
            side = int(20 - 42 * (s - s0) / max(1, s1 - s0))
            if name in ('stock', 'wrist', 'grip'):
                c = lit(poly, side // 2 + t.rng.choice((0, 0, 3, -3)))
                if name == 'stock' and a <= -12:
                    c = lit((36, 32, 32), side // 3)                             # rubber butt pad
                if name == 'stock' and s == s0 and a > -12:
                    c = lit(poly, 30)
            elif name == 'guard':
                c = lit(poly, -14) if (a in (-3, 0) or s == 19) else None
            elif name == 'receiver':
                c = lit(alloy, side // 2 + (6 if (x * 3 + y) % 5 == 0 else 0))
                if a in (-1, 2):
                    c = lit(alloy, -36)                                         # panel lines
                if -1 < a < 2 and 14 <= s <= 16:
                    c = mix(cell, hot, 0.5 if s == 14 else 0.0)                 # the cell window
            elif name == 'barrel':
                c = lit(alloy, side // 2)
                if s == 15 and a % 2 == 1:
                    c = (64, 64, 70)                                            # vents
                if a == 10:
                    c = lit(alloy, -30)
            elif name == 'scope':
                c = lit((36, 40, 52), 22 if s == 11 else -4)
                if a >= 2:
                    c = (120, 200, 255) if s == 12 else (236, 250, 255)         # lens and its glint
            else:
                c = hot if a >= 13 else mix(cell, hot, 0.55)
            if c is not None:
                t.set(x, y, c)
    for x, y in ((6, 7), (8, 5)):                                               # scope mounts
        if not t.opaque(x, y):
            t.set(x, y, lit(alloy, -24))
    edge_outline(t)
    t.glow(14.6, 0.6, 2.2, hot, 0.45)
    t.set(15, 0, (255, 255, 255))
    t.save('item/company_alloy_rifle.png')


def company_alloy_shield():
    """Front: a riveted alloy plate with a raised rim, a company-blue diagonal band and the white company disc with a
    soft glow. Back: dark straps and bracing."""
    t = Tex(seed=1502)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 5, y - 5) / 16
            c = lit(ALLOY, int(14 - 34 * d) + t.rng.choice((0, 0, 2, -2, -4)))
            if (x + y) % 5 == 0:
                c = lit(c, 3)                                               # faint brushing
            t.set(x, y, c)
    for i in range(16):
        for dd in (-1, 0, 1):
            x, y = i, 15 - i + dd
            if 0 <= y < 16:
                t.set(x, y, lit(COMPANY, (12 if dd == -1 else (-18 if dd == 1 else 0))))
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r < 2.6:
                t.set(x, y, lit((250, 250, 246), int(6 - 8 * r) - (14 if x + y > 16 else 0)))
            elif r < 3.4:
                t.set(x, y, lit(COMPANY_DARK, 10 if x + y <= 15 else -16))   # the disc's blue ring
            elif r < 4.0:
                t.adjust(x, y, -24 if x + y > 15 else 12)
    for x in range(16):
        t.set(x, 0, lit(ALLOY, 34)); t.set(x, 1, lit(ALLOY, 16)); t.set(x, 15, lit(ALLOY, -56)); t.set(x, 14, lit(ALLOY, -24))
    for y in range(16):
        t.set(0, y, lit(ALLOY, 28)); t.set(1, y, lit(ALLOY, 12)); t.set(15, y, lit(ALLOY, -50)); t.set(14, y, lit(ALLOY, -22))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13), (7, 2), (7, 13), (2, 7), (13, 7)):
        t.set(x, y, lit(ALLOY, 40)); t.set(x + 1, y + 1, lit(ALLOY, -46))   # rivets
    t.save('item/company_alloy_shield.png')
    b = Tex(seed=1503)
    for y in range(16):
        for x in range(16):
            b.set(x, y, lit(ALLOY, -30 + b.rng.choice((0, 0, 3, -3, -6))))
    for i in range(16):
        b.set(i, 7, lit((60, 50, 44), 6)); b.set(i, 8, lit((60, 50, 44), -14))          # leather strap
        b.set(7, i, lit(ALLOY, -54)); b.set(8, i, lit(ALLOY, -40))                       # brace
    for x, y in ((3, 7), (12, 7)):
        b.set(x, y, (180, 176, 168))
    b.save('item/company_alloy_shield_back.png')



def armor_icon(line, piece):
    """Inventory icons for the five armor lines: shaded like a curved plate lit from the top left, with seams, rivets,
    trims and each line's own details (cap and vest, riot visor and hazard band, gold-trimmed black plate, glowing
    synergy lines, pale alloy plates)."""
    base, trim, accent = ARMOR_LINES[line]
    t = Tex(seed=zlib.crc32(('%s/%s' % (line, piece)).encode()) % 1000)   # stable, unlike hash()
    rows = {'helmet': HELMET, 'chestplate': CHEST, 'leggings': LEGS, 'boots': BOOTS}[piece]
    cells = [(x, y) for y, row in enumerate(rows) for x, ch in enumerate(row) if ch == '#']
    if line == 'security' and piece == 'helmet':
        cells = [(x, y) for x, y in cells if y <= 6] + [(x, 7) for x in range(1, 15)]   # a cap with a brim
    elif piece == 'helmet':
        cells = [(x, y) for y, row in enumerate(VISOR_HELMET) for x, ch in enumerate(row) if ch == '#']
    x0, x1 = min(c[0] for c in cells), max(c[0] for c in cells)
    y0, y1 = min(c[1] for c in cells), max(c[1] for c in cells)
    mat = 'cotton' if line == 'security' and piece in ('chestplate', 'leggings') else ('plastic' if line == 'synergy' else 'metal')
    for x, y in cells:
        nx, ny = (x - x0) / max(1, x1 - x0), (y - y0) / max(1, y1 - y0)
        v = 18 - 30 * ny - 12 * abs(nx - 0.38) + grain(mat, x, y, t.rng)
        t.set(x, y, lit(base, round(v / 3) * 3))
    S = set(cells)

    def put(x, y, c):
        if (x, y) in S:
            t.set(x, y, c)

    if piece == 'helmet':
        if line == 'security':
            for x in range(1, 15):
                put(x, 7, lit(base, -30 + (10 if x < 6 else 0)))                  # brim
            for x in range(4, 12):
                put(x, 6, lit(trim, -10))                                         # band
            put(7, 4, lit(accent, 30)); put(8, 4, accent); put(7, 5, lit(accent, -20)); put(8, 5, lit(accent, -36))
        else:
            visor = ARMOR_VISOR[line]
            for x in range(5, 11):                                                # visor glass, wraps to the cheeks
                put(x, 8, lit(visor, 16 - (x - 5) * 4)); put(x, 9, lit(visor, -10 - (x - 5) * 4))
            put(5, 8, lit(visor, 70)); put(6, 8, lit(visor, 44)); put(5, 9, lit(visor, 24))   # glare
            for x in range(3, 13):
                put(x, 7, lit(base, -22))                                         # brow ridge
            for x in range(6, 10):
                put(x, 2, lit(trim if line != 'riot' else base, 30)); put(x, 3, lit(trim if line != 'riot' else base, 12))  # crest
            for y in (10, 11):
                put(4, y, lit(base, -14)); put(11, y, lit(base, -24))             # cheek guards
            if line == 'riot':
                for x in (6, 8):
                    put(x, 10, (30, 30, 34)); put(x + 1, 10, (30, 30, 34))        # breathing grille
                put(7, 10, (30, 30, 34)); put(8, 10, lit(base, -10))
            if line == 'synergy':
                t.glow(7.5, 8.5, 3.2, SYN, 0.35)
            if line == 'asset_protection':
                for x in range(3, 13):
                    put(x, 6, lit(trim, 14 - (x - 3) * 3))                        # gold band
            for x, y in ((3, 6), (12, 6)):
                put(x, y, lit(base, 40)); put(x, y + 1, lit(base, -40))           # rivets
    elif piece == 'chestplate':
        for y in range(2, 12):
            put(7, y, lit(base, -16)); put(8, y, lit(base, 6))                    # center seam
        for x in (1, 2, 3, 12, 13, 14):
            put(x, 1, lit(trim, 8 if x < 8 else -10)); put(x, 0, lit(trim, 20))   # shoulder pads
        for y in (6, 9):
            for x in range(3, 13):
                put(x, y, lit(base, -20)); put(x, y - 1, lit(base, 6))            # plate segments
        if line == 'security':
            for x, y in ((4, 7), (5, 7), (10, 7), (11, 7)):
                put(x, y, lit(base, 12))                                          # vest pockets
            put(10, 3, lit(accent, 30)); put(11, 3, accent); put(10, 4, lit(accent, -20)); put(11, 4, lit(accent, -36))
        if line == 'riot':
            for y in (7, 8):
                for x in range(3, 13):
                    put(x, y, lit(HAZARD, 8 - y) if (x + y) % 4 < 2 else (30, 30, 34))   # diagonal hazard band
        if line == 'asset_protection':
            for x in range(3, 13):
                put(x, 3, lit(trim, 10 if x < 8 else -10))
            put(7, 5, accent); put(8, 5, lit(accent, -30))
        if line == 'synergy':
            for y in range(3, 11):
                put(5, y, lit(SYN, 10 - y)); put(10, y, lit(SYN, -y))
            put(7, 4, (240, 255, 255)); put(8, 4, (200, 250, 250))
            t.glow(7.5, 4.5, 2.6, SYN, 0.35)
        if line == 'company_alloy':
            for x in range(4, 12):
                t.blend(x, 3, ALLOY_SHEEN, 0.6)
            for y in range(2, 11):
                put(5, y, lit(base, -34)); put(10, y, lit(base, -34))             # panel lines
            put(7, 7, ALLOY_SHEEN); put(8, 7, lit(ALLOY_SHEEN, -30))              # core light
            put(4, 10, lit(base, 30)); put(11, 10, lit(base, 30))
    elif piece == 'leggings':
        for x in range(3, 13):
            put(x, 2, lit(trim, 6 - (x - 3) * 2)); put(x, 3, lit(base, -14))       # belt
        put(7, 2, accent); put(8, 2, lit(accent, -30))
        for y in range(4, 12):
            put(4, y, lit(base, 10)); put(11, y, lit(base, -12))
        if line == 'riot':
            for x, y in ((3, 7), (4, 7), (5, 7), (10, 7), (11, 7), (12, 7), (3, 8), (4, 8), (10, 8), (11, 8)):
                put(x, y, lit((34, 34, 40), 16 if y == 7 else 0))                 # knee pads
        if line == 'security':
            put(4, 6, lit(base, -18)); put(5, 6, lit(base, -18)); put(11, 6, lit(base, -18))
        if line == 'synergy':
            for y in range(5, 12):
                put(4, y, lit(SYN, -y)); put(11, y, lit(SYN, -y))
        if line == 'asset_protection':
            put(4, 8, trim); put(11, 8, trim)
        if line == 'company_alloy':
            for y in range(4, 12):
                put(5, y, lit(base, -30)); put(10, y, lit(base, -30))
        if line != 'riot':
            for x in (4, 5, 10, 11):
                put(x, 7, lit(base, 22)); put(x, 8, lit(base, -26))               # knee plates
    else:
        for x in range(16):
            put(x, 12, lit(base, -44)); put(x, 11, lit(base, -6))                 # soles
            put(x, 5, lit(trim, 10)); put(x, 6, lit(trim, -14))                   # cuffs
        put(2, 11, lit(base, 34)); put(1, 11, lit(base, 20)); put(11, 11, lit(base, 34)); put(10, 11, lit(base, 20))   # toe caps
        detail = SYN if line == 'synergy' else (HAZARD if line == 'riot' else trim)
        for y in (8, 9):
            put(4, y, lit(detail, -6 * (y - 8))); put(12, y, lit(detail, -6 * (y - 8)))

    if line == 'synergy':
        # Not company work: undersuit showing at the joints, and a script of dots and dashes nobody here can read.
        if piece == 'helmet':
            for y in range(2, 8):
                put(7, y, lit(SYN, 30 - y * 6)); put(8, y, lit(trim, 10 - y * 4))     # a lit seam down the crown
            for x in (3, 4, 11, 12):
                put(x, 9, NAVY); put(x, 10, lit(NAVY, 10))                            # undersuit at the jaw
            put(2, 5, SYN); put(3, 4, lit(SYN, -30)); put(13, 5, lit(SYN, -20)); put(12, 4, lit(SYN, -50))
        elif piece == 'chestplate':
            for x in range(3, 13):
                put(x, 6, NAVY); put(x, 9, lit(NAVY, 8))                              # undersuit between the plates
            for x, y in ((6, 4), (9, 4), (7, 3), (8, 3), (7, 5), (8, 5)):
                put(x, y, lit(trim, 20))                                              # the core's cobalt housing
            put(7, 4, (240, 255, 255)); put(8, 4, (190, 240, 255))
            for x, y in ((3, 3), (4, 4), (3, 5), (12, 3), (11, 4), (12, 5), (4, 7), (4, 8), (11, 7), (6, 10), (9, 10), (10, 10)):
                put(x, y, lit(SYN, -8 * (y - 3)))                                     # the script
            t.glow(7.5, 4.5, 3.0, SYN, 0.4)
        elif piece == 'leggings':
            for x in (3, 4, 5, 10, 11, 12):
                put(x, 6, NAVY); put(x, 9, lit(NAVY, 8))                              # undersuit behind the knee
            for x, y in ((5, 4), (10, 4), (5, 10), (10, 11), (6, 5), (9, 5)):
                put(x, y, lit(SYN, -6 * (y - 4)))
        else:
            for x in range(16):
                put(x, 7, NAVY)                                                       # undersuit at the ankle
            for x, y in ((3, 9), (5, 10), (11, 9), (13, 10), (2, 10), (10, 10)):
                put(x, y, lit(SYN, -10 * (y - 9)))
    edge_outline(t, lit(base, -96) if sum(base) > 200 else (14, 14, 18))
    t.save('item/%s_%s.png' % ('riot' if line == 'riot' else line, piece))


def armor_layers(line):
    """64 x 32 worn armor: layer 1 (helmet, chest and arms, boots) and layer 2 (leggings), painted with the same
    volume shading and grain as the people, with plate seams, rivets, trims and each line's details."""
    base, trim, accent = ARMOR_LINES[line]
    tex_name = {'security': 'security', 'riot': 'riot_gear', 'asset_protection': 'asset_protection', 'synergy': 'synergy',
                'company_alloy': 'company_alloy'}[line]
    mat = 'plastic' if line == 'synergy' else ('cotton' if line == 'security' else 'metal')
    visor = ARMOR_VISOR.get(line)
    for layer in (1, 2):
        p = Person(300 + layer + len(line), 64, 32)
        if layer == 1:
            # Helmet.
            p.fill('head', base, mat)
            if line == 'security':
                for f in SIDES:
                    p.clear('head', f, rows=(4, 7))
                p.row('head', 3, c=lit(base, -8))
                for i in range(8):
                    p.px('head', 'front', i, 3, lit(base, -30)); p.px('head', 'front', i, 2, lit(trim, -12))
                p.px('head', 'front', 3, 1, lit(accent, 24)); p.px('head', 'front', 4, 1, accent)
            else:
                for i in range(1, 7):
                    p.px('head', 'front', i, 3, lit(visor, 12 - i * 3)); p.px('head', 'front', i, 4, lit(visor, -i * 3))
                p.px('head', 'front', 1, 3, lit(visor, 60)); p.px('head', 'front', 2, 3, lit(visor, 40))
                for f, cols in (('right', (6, 7)), ('left', (0, 1))):                                   # visor wraps round
                    for i in cols:
                        p.px('head', f, i, 3, lit(visor, -4)); p.px('head', f, i, 4, lit(visor, -22))
                    p.px('head', f, cols[0] if f == 'right' else cols[1], 2, lit(base, -26))
                for i in range(8):
                    p.adj('head', 'front', i, 2, -18)                                                   # brow ridge
                    p.adj('head', 'front', i, 5, -12)
                for i in (0, 7):
                    for j in (5, 6, 7):
                        p.adj('head', 'front', i, j, -14)                                               # cheek guards
                if line == 'riot':
                    for i in (2, 3, 4, 5):
                        p.px('head', 'front', i, 6, (28, 28, 32) if i % 2 == 0 else lit(base, -24))   # breathing grille
                if line == 'asset_protection':
                    for f in SIDES:
                        p.row('head', 1, c=trim, faces=(f,))                                           # gold band
                for i in range(3, 5):
                    for j in range(8):
                        p.px('head', 'top', i, j, lit(trim if line != 'riot' else base, 18 - j * 2))   # crest
                for f in ('left', 'right'):
                    p.px('head', f, 3, 4, lit(base, 34)); p.px('head', f, 4, 5, lit(base, -36))     # rivets
                    p.px('head', f, 2, 6, lit(trim, -10)); p.px('head', f, 5, 6, lit(trim, -10))
                if line == 'riot':
                    for f in ('left', 'right'):
                        for j in (3, 5):
                            p.px('head', f, 6 if f == 'left' else 1, j, (26, 26, 30))                   # vents
            # Chest.
            p.fill('body', base, mat)
            for j in range(12):
                p.adj('body', 'front', 3, j, 5); p.adj('body', 'front', 4, j, -12)   # center seam
            for j in (5, 8):
                p.row('body', j, d=-16); p.row('body', j - 1, d=6)                     # plate segments
            p.row('body', 11, c=lit(trim, -24))
            for f in ('left', 'right'):
                for j in range(12):
                    p.adj('body', f, 2, j, -8)
                p.px('body', f, 1, 2, lit(base, 30)); p.px('body', f, 2, 3, lit(base, -30))
            if line == 'security':
                for i, j in ((1, 6), (2, 6), (5, 6), (6, 6)):
                    p.adj('body', 'front', i, j, 14); p.adj('body', 'front', i, j + 1, -14)        # pockets
                p.px('body', 'front', 5, 2, lit(accent, 30)); p.px('body', 'front', 6, 2, accent)
                p.px('body', 'front', 5, 3, lit(accent, -20)); p.px('body', 'front', 6, 3, lit(accent, -36))
                for i in range(1, 7):
                    p.px('body', 'back', i, 2, lit((214, 220, 230), 6 if i % 2 else -6))
                    p.px('body', 'back', i, 3, lit((214, 220, 230), -18 if i % 3 == 0 else -6))
            for j in range(1, 11):
                p.adj('body', 'back', 3, j, -14); p.adj('body', 'back', 4, j, 8)                        # spine plate
            if line == 'riot':
                for f in SIDES:
                    x0, y0, w, h = p.rect('body', f)
                    for i in range(w):
                        for j in (6, 7):
                            p.px('body', f, i, j, lit(HAZARD, 4 - 6 * (j - 6)) if (x0 + i + j) % 4 < 2 else (30, 30, 34))
            if line == 'asset_protection':
                for i in range(8):
                    p.px('body', 'front', i, 1, lit(trim, 10 - i * 2))
                p.px('body', 'front', 2, 3, accent); p.px('body', 'front', 2, 4, lit(accent, -40))
            if line == 'synergy':
                for j in range(2, 10):
                    p.px('body', 'front', 1, j, lit(SYN, 10 - j)); p.px('body', 'front', 6, j, lit(SYN, -j))
                p.t.glow(20 + 3.5, 20 + 3.5, 2.4, SYN, 0.45)
                p.px('body', 'front', 3, 3, (240, 255, 255)); p.px('body', 'front', 4, 3, (200, 250, 250))
            if line == 'company_alloy':
                for i in range(1, 7):
                    p.t.blend(20 + i, 20 + 2, ALLOY_SHEEN, 0.6)
                for f in ('front', 'back'):
                    for j in range(1, 11):
                        p.adj('body', f, 1, j, -44); p.adj('body', f, 6, j, -44)                        # panel lines
                for j in (5, 8):
                    p.row('body', j, d=-22)                                                             # graphite undersuit at the joints
                p.row('rarm', 6, d=-30)
                p.px('body', 'front', 3, 6, ALLOY_SHEEN); p.px('body', 'front', 4, 6, lit(ALLOY_SHEEN, -30))   # core light
            if line == 'synergy':
                for j in range(2, 8):
                    p.px('body', 'back', 2, j, lit(SYN, -6 - j)); p.px('body', 'back', 5, j, lit(SYN, -6 - j))   # power pack
            # Arms: shoulder pads, forearm guards.
            p.fill('rarm', base, mat)
            p.fill('rarm', lit(trim, -6), mat, rows=(0, 2), ends=False)
            p.vol('rarm', 'top', lit(trim, 4), mat)
            p.row('rarm', 3, d=-16)
            if line == 'security':
                for f in SIDES:
                    p.clear('rarm', f, rows=(4, 11))
                p.clear('rarm', 'bottom')
            else:
                p.row('rarm', 6, d=-12); p.row('rarm', 9, c=lit(trim, -10))
                if line == 'synergy':
                    p.row('rarm', 7, c=SYN)
                if line == 'riot':
                    p.fill('rarm', (34, 34, 40), 'leather', rows=(10, 11), ends=False)
            # Boots: only the bottom five rows of the leg.
            p.fill('rleg', lit(base, -6), mat)
            for f in SIDES:
                p.clear('rleg', f, rows=(0, 6))
            p.clear('rleg', 'top')
            p.row('rleg', 7, c=lit(trim, -4))
            p.row('rleg', 11, d=-20)
            p.adj('rleg', 'front', 1, 9, 22); p.adj('rleg', 'front', 2, 9, 12)
            for i in range(4):
                p.adj('rleg', 'front', i, 10, 10)                                                       # toe cap
            p.row('rleg', 8, c=SYN if line == 'synergy' else (HAZARD if line == 'riot' else trim), d=-10, faces=('left', 'right'))
            if line == 'synergy':
                p.px('rleg', 'front', 1, 8, SYN); p.px('rleg', 'front', 2, 8, SYN)
        else:
            # Leggings: the waist, then the legs down to the top of the boots.
            p.fill('body', base, mat)
            for f in SIDES:
                p.clear('body', f, rows=(0, 6))
            p.clear('body', 'top')
            p.row('body', 7, c=lit(trim, -8))
            p.px('body', 'front', 3, 7, accent); p.px('body', 'front', 4, 7, lit(accent, -30))
            p.fill('rleg', base, mat)
            for f in SIDES:
                p.clear('rleg', f, rows=(8, 11))
            p.clear('rleg', 'bottom')
            for j in range(8):
                p.adj('rleg', 'front', 1, j, 6); p.adj('rleg', 'right', 2, j, -8)
            p.row('rleg', 0, d=-10)
            if line != 'riot':
                for i in range(4):
                    p.adj('rleg', 'front', i, 4, 18); p.adj('rleg', 'front', i, 5, -20)                # knee plate
            if line == 'company_alloy':
                for j in range(1, 8):
                    p.adj('rleg', 'right', 1, j, -40)
                p.row('rleg', 6, d=-26)
            if line == 'riot':
                p.fill('rleg', (34, 34, 40), 'leather', rows=(4, 6), ends=False)
                p.row('rleg', 4, d=14)
            if line == 'security':
                p.adj('rleg', 'right', 1, 3, 12); p.adj('rleg', 'right', 2, 3, 12); p.adj('rleg', 'right', 1, 5, -14); p.adj('rleg', 'right', 2, 5, -14)
            if line == 'synergy':
                for j in range(1, 7):
                    p.px('rleg', 'front', 1, j, lit(SYN, -j))
            if line == 'asset_protection':
                p.row('rleg', 5, c=trim)
        if line == 'synergy':
            if layer == 1:
                for i in range(8):
                    p.px('head', 'top', 3, i, lit(SYN, 20 - i * 5)); p.px('head', 'top', 4, i, lit(trim, 10 - i * 3))   # lit seam over the crown
                p.px('head', 'front', 3, 0, lit(SYN, 10)); p.px('head', 'front', 3, 1, lit(SYN, -10)); p.px('head', 'front', 4, 1, lit(trim, 0))
                for f in ('left', 'right', 'back'):
                    p.row('head', 7, c=NAVY, faces=(f,))                                                 # undersuit at the neck
                    for i, j in ((1, 1), (2, 1), (4, 1), (6, 2), (5, 5), (2, 5), (1, 4)):
                        p.px('head', f, i, j, lit(SYN, -8 * j))                                          # the script
                for f in SIDES:
                    p.row('body', 5, c=NAVY, faces=(f,)); p.row('body', 8, c=lit(NAVY, 8), faces=(f,))   # undersuit between the plates
                for i, j in ((2, 2), (5, 2), (2, 4), (5, 4), (3, 2), (4, 2), (3, 4), (4, 4)):
                    p.px('body', 'front', i, j, lit(trim, 16))                                           # the core's cobalt housing
                p.px('body', 'front', 3, 3, (240, 255, 255)); p.px('body', 'front', 4, 3, (190, 240, 255))
                p.px('body', 'front', 2, 3, lit(SYN, 10)); p.px('body', 'front', 5, 3, lit(SYN, -10))
                for i, j in ((0, 1), (7, 2), (0, 6), (1, 7), (6, 7), (7, 9), (2, 10), (5, 10)):
                    p.px('body', 'front', i, j, lit(SYN, -5 * j))
                for j in range(1, 11):
                    p.px('body', 'back', 3, j, lit(SYN, 16 - j * 4) if j % 3 else (240, 255, 255))        # a lit spine with nodes
                    p.px('body', 'back', 4, j, lit(trim, -j * 2))
                for i, j in ((1, 1), (6, 1), (0, 4), (7, 4), (1, 9), (6, 9)):
                    p.px('body', 'back', i, j, lit(SYN, -6 * j))
                p.row('rarm', 3, c=NAVY); p.row('rarm', 8, c=lit(NAVY, 8))                               # undersuit at shoulder and elbow
                for i, j in ((1, 5), (2, 5), (1, 10), (2, 11), (3, 10)):
                    p.px('rarm', 'right', i, j, lit(SYN, -4 * j)); p.px('rarm', 'front', i, j, lit(SYN, -4 * j - 10))
                p.row('rleg', 7, c=NAVY)
                p.px('rleg', 'right', 1, 9, SYN); p.px('rleg', 'right', 2, 10, lit(SYN, -20)); p.px('rleg', 'back', 1, 9, lit(SYN, -10))
            else:
                p.row('rleg', 3, c=NAVY); p.row('rleg', 6, c=lit(NAVY, 8))                               # undersuit above and below the knee
                for i, j in ((2, 1), (3, 2), (2, 7), (0, 7)):
                    p.px('rleg', 'right', i, j, lit(SYN, -5 * j)); p.px('rleg', 'back', i, j, lit(SYN, -5 * j - 10))
        p.save('models/armor/%s_layer_%d.png' % (tex_name, layer))



# -- hero items, redrawn
def blob_shade(t, cx, cy, rx, ry, base, hi=26, lo=-30, cut=None):
    """A soft rounded lump lit from the top left: four tones and a rim of reflected light at the bottom right."""
    for y in range(t.h):
        for x in range(t.w):
            dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
            d = dx * dx + dy * dy
            if d > 1 or (cut and not cut(x, y)):
                continue
            l = -(dx + dy) * 0.7 + (1 - d) * 0.5                                   # facing the light, and bulge
            v = lo + (hi - lo) * max(0.0, min(1.0, (l + 0.9) / 1.8))
            if d > 0.72 and dx + dy > 0.6:
                v += 10                                                            # reflected light on the rim
            t.set(x, y, lit(base, round(v / 6) * 6))


def company_goop():
    """A cafeteria tray of Company Goop: a glossy white dome on a pleated paper tray with a company-blue band, a drip
    running over the edge."""
    t = Tex(seed=30)
    for y in range(11, 15):
        inset = (y - 11) // 2
        for x in range(1 + inset, 15 - inset):
            c = lit((238, 242, 248), 10 - (y - 11) * 8 + (6 if x % 2 == 0 else -6))   # pleats
            t.set(x, y, c)
    for x in range(1, 15):
        t.set(x, 12, lit(COMPANY, 8 if x % 2 == 0 else -4))
    blob_shade(t, 8.0, 11.2, 6.2, 8.2, GOOP, hi=20, lo=-34, cut=lambda x, y: y <= 11)
    for x, y in ((5, 5), (6, 5), (5, 6), (6, 4), (9, 4)):
        t.set(x, y, (255, 255, 255))                                               # highlights
    t.set(4, 7, lit(GOOP, 12))
    for y in (11, 12, 13):
        t.set(12, y, lit(GOOP, -6 - (y - 11) * 8))                                # a drip over the edge
    t.set(12, 14, lit(GOOP, -30))
    t.set(10, 9, lit(GOOP, -24)); t.set(11, 8, lit(GOOP, -18))
    edge_outline(t, (92, 96, 108))
    t.save('item/company_goop.png')


def goop_blob():
    """A single blob of goop: glossy, wobbly, with a tail where it was pulled off something bigger."""
    t = Tex(seed=31)
    blob_shade(t, 7.6, 9.0, 4.6, 4.2, GOOP, hi=22, lo=-32)
    for x, y in ((9, 4), (10, 3), (10, 4)):
        t.set(x, y, lit(GOOP, 6 - (4 - y) * 6))                                   # the tail
    t.set(11, 3, lit(GOOP, -6))
    t.set(5, 7, (255, 255, 255)); t.set(6, 6, (255, 255, 255)); t.set(5, 8, lit(GOOP, 16))
    t.set(10, 11, lit(GOOP, -6))
    edge_outline(t, (96, 98, 110))
    t.save('item/goop_blob.png')


def enriched_goop():
    """Enriched Goop: denser, bluer and faceted, lit from inside, with a couple of sparkles."""
    t = Tex(seed=39)
    glow_c = (150, 230, 255)
    base = mix(GOOP, glow_c, 0.55)
    cx, cy = 7.5, 8.0
    for y in range(16):
        for x in range(16):
            dx, dy = (x + 0.5 - cx) / 5.0, (y + 0.5 - cy) / 6.0
            if abs(dx) + abs(dy) * 0.85 > 1.0:
                continue
            facet = (0 if dx < 0 else 1) + (0 if dy < 0 else 2)                    # four facets
            v = (24, 4, -6, -30)[facet]
            v += int(10 * (1 - abs(dx) - abs(dy)))                                  # glow from the core
            t.set(x, y, lit(base, v + t.rng.choice((0, 0, 3, -3))))
    for i in range(-4, 5):
        if t.opaque(int(cx + i * 0.0), int(cy)):
            pass
    for y in range(3, 14):
        t.adjust(7, y, 8)                                                           # the ridge down the middle
    for x in range(3, 13):
        t.adjust(x, 8, -6)
    for x, y in ((6, 5), (5, 6), (6, 4)):
        t.set(x, y, (255, 255, 255))
    t.set(10, 11, lit(glow_c, -30))
    edge_outline(t, (40, 80, 120))
    t.glow(7.5, 8, 6.0, glow_c, 0.18)
    t.set(12, 3, (255, 255, 255)); t.set(12, 2, (200, 240, 255)); t.set(13, 3, (200, 240, 255))   # sparkle
    t.save('item/enriched_goop.png')


def keycard_item():
    """The employee keycard: rounded plastic card, company band with the logo, photo, name lines, a gold chip, a
    metal grommet for the lanyard and a glossy sheen."""
    t = Tex(seed=33)
    for y in range(4, 13):
        for x in range(1, 15):
            if (x, y) in ((1, 4), (14, 4), (1, 12), (14, 12)):
                continue
            t.set(x, y, lit((236, 238, 242), 6 - (y - 4) * 2 + t.rng.choice((0, 0, 1, -1))))
    for y in (4, 5, 6):
        for x in range(1, 15):
            if (x, y) in ((1, 4), (14, 4)):
                continue
            t.set(x, y, lit(COMPANY, 10 - (y - 4) * 8))
    t.set(3, 5, (250, 250, 250)); t.set(4, 5, (220, 236, 250)); t.set(3, 4, lit(COMPANY, 30))      # logo
    t.set(12, 5, (60, 64, 72)); t.set(12, 4, (190, 196, 206)); t.set(11, 5, (190, 196, 206))       # grommet
    # Photo: a little face.
    t.rect(2, 7, 5, 11, (200, 214, 230))
    t.set(3, 8, (90, 66, 50)); t.set(4, 8, (90, 66, 50))
    t.set(3, 9, (210, 168, 132)); t.set(4, 9, (196, 152, 118))
    t.set(3, 10, (60, 80, 120)); t.set(4, 10, (60, 80, 120)); t.set(2, 10, (60, 80, 120)); t.set(5, 10, (60, 80, 120))
    t.set(2, 11, (60, 80, 120)); t.set(3, 11, (50, 70, 110)); t.set(4, 11, (50, 70, 110)); t.set(5, 11, (50, 70, 110))
    for x in range(7, 14):
        t.set(x, 8, (120, 126, 140) if x < 12 else (236, 238, 242))
        t.set(x, 10, (176, 182, 196) if x < 11 else (236, 238, 242))
    t.rect(10, 11, 12, 12, (220, 184, 74))                                        # chip
    t.set(10, 11, (246, 220, 120)); t.set(11, 12, (170, 136, 50)); t.set(12, 12, (150, 120, 44))
    for i in range(5):                                                            # sheen
        t.adjust(6 + i, 12 - i, 10)
    t.light_from_top_left(14, -18)
    edge_outline(t, (40, 52, 76))
    t.save('item/keycard.png')


def pocket_computer():
    """The Pocket Computer: a chunky handheld with a bezel, a screen showing the task list and a little chart, glare,
    a lit status light, a keypad with raised keys and a stubby antenna."""
    t = Tex(seed=36)
    case = (72, 76, 88)
    for y in range(3, 15):
        for x in range(2, 14):
            t.set(x, y, lit(case, 10 - (y - 3) * 2 - (x - 2) + t.rng.choice((0, 0, 2, -2))))
    t.set(12, 1, lit(case, 20)); t.set(12, 2, lit(case, 6))                       # antenna
    t.set(12, 0, (255, 90, 80))
    for y in range(4, 10):
        for x in range(3, 13):
            t.set(x, y, lit((14, 52, 62), 6 - (y - 4) * 3))
    t.inset(3, 4, 12, 9, hi=18, lo=-30)
    for x in range(4, 9):
        t.set(x, 5, (140, 245, 250))
    for x in range(4, 7):
        t.set(x, 6, (90, 190, 200))
    for x, h in ((8, 1), (9, 2), (10, 3), (11, 2)):
        for y in range(9 - h, 9):
            t.set(x, y, (110, 230, 160))                                          # chart
    t.set(4, 8, (140, 245, 250)); t.set(5, 8, (90, 190, 200))
    t.adjust(3, 4, 40); t.adjust(4, 4, 24); t.adjust(3, 5, 24)                    # glare
    for y in (11, 13):
        for x in (3, 5, 7, 9, 11):
            t.set(x, y, lit(case, 40)); t.set(x + 1, y, lit(case, 14))
            t.set(x, y + 1, lit(case, -24)) if y + 1 <= 14 else None
    t.set(11, 11, COMPANY); t.set(12, 11, lit(COMPANY, -20))
    t.set(3, 3, (110, 240, 140))                                                  # status light
    edge_outline(t, (26, 28, 34))
    t.save('item/pocket_computer.png')


def pocket_scanner():
    """The Pocket Scanner: a safety-yellow handheld with a rubber grip, a green readout, a red lens with its glow, and
    a trigger."""
    t = Tex(seed=37)
    body = (232, 176, 48)
    for y in range(4, 9):
        for x in range(2, 13):
            if (x, y) in ((2, 4), (2, 8)):
                continue
            t.set(x, y, lit(body, 14 - (y - 4) * 8 + t.rng.choice((0, 0, 2, -2))))
    for x in range(3, 12):
        t.set(x, 8, lit(body, -34))
    for y in range(9, 14):
        for x in range(5, 8):
            t.set(x, y, lit((58, 60, 68), 8 - (x - 5) * 8 + (6 if y % 2 == 0 else -4)))   # ribbed grip
    t.set(8, 9, (40, 40, 46)); t.set(8, 10, (52, 52, 58))                          # trigger
    t.rect(4, 5, 8, 6, (30, 40, 34))
    for x in (5, 6, 7):
        t.set(x, 5, (110, 255, 150) if x != 7 else (60, 160, 90))
    t.set(5, 6, (60, 160, 90))
    t.rect(12, 5, 13, 7, (210, 40, 40))
    t.set(12, 5, (255, 150, 140)); t.set(13, 7, (130, 20, 24))
    t.set(10, 5, lit(body, -30)); t.set(10, 6, lit(body, -30))                     # seam
    edge_outline(t, (44, 34, 20))
    t.glow(14.2, 6, 2.4, (255, 90, 60), 0.5)
    t.save('item/pocket_scanner.png')



def char_map(t, rows, x0=0, y0=0):
    """Returns {(x, y): char} for a little picture drawn as text, '.' for empty."""
    out = {}
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != '.':
                out[(x0 + i, y0 + j)] = ch
    return out


def company_alloy():
    """An ingot of pale company metal in three-quarter view: a brushed, bright top face catching a goop-blue sheen, a
    front face with a stamped company mark, a dark end face, and a hard highlight along the front edge."""
    t = Tex(seed=141)
    m = char_map(t, [
        '.....TTTTTTTT...',
        '....TTTTTTTTTE..',
        '...TTTTTTTTTTEE.',
        '..TTTTTTTTTTTEE.',
        '.FFFFFFFFFFFFEE.',
        '.FFFFFFFFFFFFEE.',
        '.FFFFFFFFFFFFE..',
        '.FFFFFFFFFFFF...',
    ], 0, 5)
    for (x, y), ch in m.items():
        if ch == 'T':
            v = 26 - (y - 5) * 3 + t.rng.choice((0, 0, 2, -2))
            c = lit(ALLOY, v)
            c = mix(c, ALLOY_SHEEN, 0.10 + 0.22 * max(0.0, 1 - abs(x - 10 + (y - 5)) / 3.0))
        elif ch == 'F':
            c = lit(ALLOY, -4 - (y - 9) * 6 + t.rng.choice((0, 0, 2, -2)))
        else:
            c = lit(ALLOY, -40 - (y - 6) * 3)
        t.set(x, y, c)
    for x in range(3, 13):
        t.set(x, 8, lit(ALLOY, 38))                                               # the top-front edge catches light
    for x in range(6, 11):
        t.set(x, 6, (250, 250, 246))                                              # specular streak
    t.set(11, 6, mix((250, 250, 246), ALLOY_SHEEN, 0.5))
    # Stamped mark on the front: a little recessed square with the company blue inked in.
    t.rect(5, 10, 8, 11, lit(ALLOY, -18))
    t.set(5, 10, lit(ALLOY, -34)); t.set(6, 10, lit(ALLOY, -30)); t.set(5, 11, lit(ALLOY, -30))
    t.set(6, 11, mix(lit(ALLOY, -10), COMPANY, 0.45)); t.set(7, 11, mix(lit(ALLOY, -10), COMPANY, 0.3))
    t.set(8, 11, lit(ALLOY, 10))
    for x in range(1, 13):
        t.adjust(x, 12, -12)                                                      # ground contact
    edge_outline(t, (44, 46, 56))
    t.save('item/company_alloy.png')


def union_card():
    """The union card: a hand-cut paper card on worn stock, a purple band, three linked rings drawn by hand, a scribbled
    name, a red ink dot where it was signed in a hurry, a folded corner and a staple."""
    t = Tex(seed=1501)
    card = (232, 226, 210)
    for y in range(4, 13):
        for x in range(1, 15):
            if (x, y) in ((14, 4), (13, 4), (14, 5)):
                continue                                                           # the folded corner
            v = 8 - (y - 4) * 2 + t.rng.choice((0, 0, 0, 3, -3, -6))
            t.set(x, y, lit(card, v))
    t.set(13, 5, lit(card, -26)); t.set(13, 4, lit(card, -10)); t.set(14, 6, lit(card, -20))   # fold shadow
    t.set(12, 4, lit(card, 14))
    for y in (4, 5):
        for x in range(1, 13):
            t.set(x, y, lit(UNION_PURPLE, 12 - (y - 4) * 14 + t.rng.choice((0, 0, 4, -4))))
    for y in range(6, 13):
        t.set(1, y, lit(UNION_PURPLE, -12 - (y - 6) * 2))
    for cx in (4, 7, 10):                                                          # hand-drawn rings
        ring = ((cx, 7), (cx + 1, 7), (cx - 1, 8), (cx + 2, 8), (cx, 9), (cx + 1, 9))
        for x, y in ring:
            t.set(x, y, lit(UNION_PURPLE, -34))
        t.set(cx, 7, lit(UNION_PURPLE, -12))
    for x in range(3, 12):                                                         # scribbled name
        if x % 3:
            t.set(x, 11, (84, 82, 96) if x % 2 else (110, 108, 120))
    t.set(12, 11, (200, 50, 60)); t.set(12, 10, (230, 110, 110))                   # red ink dot
    t.set(3, 4, (190, 196, 206)); t.set(4, 4, (230, 234, 240)); t.set(5, 4, (150, 156, 168))   # staple
    for x in range(2, 15):
        t.adjust(x, 12, -16)
    edge_outline(t, (52, 40, 64))
    t.save('item/union_card.png')


def pink_slip():
    """The Pink Slip: a pink carbon-copy form with a darker header, typed fields, a stamp, a signature, a lifted corner
    and a gel corner where the Enriched Goop Block it was printed on shows through."""
    t = Tex(seed=1502)
    pink = (246, 170, 196)
    for y in range(2, 15):
        for x in range(3, 13):
            if (x, y) in ((12, 14), (11, 14), (12, 13)):
                continue
            t.set(x, y, lit(pink, 8 - (y - 2) - (x - 3) + t.rng.choice((0, 0, 3, -3))))
    for y in (2, 3):
        for x in range(3, 13):
            t.set(x, y, lit(pink, -34 - (y - 2) * 6))
    for x in (4, 5, 6, 8, 9):
        t.set(x, 2, lit(pink, -12))                                                # header lettering
    for y in (5, 7, 9):
        t.set(4, y, (150, 90, 112))
        for x in range(6, 12):
            t.set(x, y, lit(pink, -16))                                            # field lines
        for x in range(6, 6 + (y * 7) % 5 + 2):
            t.set(x, y - 1, (110, 64, 86))                                          # typed text
    for x, y in ((9, 10), (10, 10), (8, 11), (11, 11), (9, 12), (10, 12)):
        t.set(x, y, (196, 44, 60))                                                  # round stamp
    t.set(9, 11, (220, 80, 90)); t.set(10, 11, (176, 34, 50))
    for x, y in ((4, 12), (5, 11), (6, 12), (7, 11)):
        t.set(x, y, (60, 52, 70))                                                   # signature
    t.set(11, 13, lit(pink, 24)); t.set(12, 12, lit(pink, -20)); t.set(10, 14, lit(pink, -12))   # lifted corner
    for x, y in ((11, 12), (11, 11), (12, 11), (10, 13)):
        t.set(x, y, (214, 236, 255))                                                # gel showing through
    t.set(11, 11, (255, 255, 255))
    edge_outline(t, (92, 40, 60))
    t.save('item/pink_slip.png')


def world_seed():
    """The World Seed: a big, glossy seed with ridged husk, a crack glowing green, veins of light, and a two-leaf
    sprout pushing out of the top."""
    t = Tex(seed=1506)
    shell = (150, 104, 60)
    blob_shade(t, 7.6, 9.6, 4.8, 5.4, shell, hi=28, lo=-40)
    for y in range(5, 15):
        for x in range(3, 13):
            if t.opaque(x, y) and (x * 2 + y) % 5 == 0:
                t.adjust(x, y, -10)                                                 # husk ridges
    for x, y in ((6, 8), (7, 9), (7, 10), (8, 11), (8, 12), (9, 12)):
        t.set(x, y, (140, 240, 120))                                                # the crack
    t.set(7, 9, (220, 255, 200))
    for x, y in ((5, 10), (10, 10), (9, 8)):
        t.blend(x, y, (120, 220, 100), 0.45)                                        # veins of light
    t.set(5, 7, lit(shell, 50)); t.set(6, 6, lit(shell, 40))                         # gloss
    for x, y in ((8, 4), (8, 3)):
        t.set(x, y, (86, 170, 64))
    for x, y in ((9, 2), (10, 2), (10, 1), (11, 1)):
        t.set(x, y, (110, 200, 80))
    for x, y in ((7, 2), (6, 2), (6, 1), (5, 1)):
        t.set(x, y, (80, 160, 60))
    t.set(11, 1, (170, 240, 130)); t.set(10, 1, (140, 225, 110))
    edge_outline(t, (44, 30, 20))
    t.glow(7.6, 10.5, 3.0, (120, 240, 110), 0.28)
    t.save('item/world_seed.png')



# -- smaller items, redrawn with more depth
def module_item(name):
    """A suit module: a rounded plastic cartridge with a brushed metal frame, a recessed glass window with the icon lit
    from inside (with its own highlight and drop shadow), a label strip, two screws and gold edge contacts."""
    color = MODULE_COLORS[name]
    t = Tex(seed=500 + len(name))
    for y in range(2, 13):
        for x in range(4, 12):
            if (x, y) in ((4, 2), (11, 2), (4, 12), (11, 12)):
                continue
            t.set(x, y, lit(PLASTIC, 12 - (y - 2) * 2 - (x - 4) + t.rng.choice((0, 0, 2, -2))))
    for x in range(5, 11):
        t.set(x, 2, lit((196, 200, 210), 16))                                     # frame lip
    t.rect(5, 4, 10, 10, lit(color, -72))
    for y in range(4, 11):
        for x in range(5, 11):
            t.adjust(x, y, 10 - (y - 4) * 3)
    t.inset(5, 4, 10, 10, hi=16, lo=-34)
    for x, y in MODULE_ICONS[name]:
        t.set(x + 1, y + 1, lit(color, -96)) if not (x + 1, y + 1) in MODULE_ICONS[name] else None   # drop shadow
    for x, y in MODULE_ICONS[name]:
        t.set(x, y, color)
    top = min(MODULE_ICONS[name], key=lambda p: (p[1], p[0]))
    t.set(top[0], top[1], lit(color, 50))                                         # icon highlight
    t.adjust(5, 4, 34); t.adjust(6, 4, 18); t.adjust(5, 5, 18)                    # glass glare
    t.set(6, 11, lit(PLASTIC, -26)); t.set(7, 11, (236, 238, 242)); t.set(8, 11, (236, 238, 242)); t.set(9, 11, lit(PLASTIC, -26))
    t.set(5, 3, color); t.blend(6, 3, color, 0.4)                                  # status light
    t.screw(10, 3) if False else None
    t.set(10, 3, lit(PLASTIC, -36)); t.adjust(10, 3, 0)
    for x in range(5, 11):                                                        # gold contacts
        if x % 2 == 1:
            t.set(x, 13, (232, 196, 86)); t.set(x, 14, (176, 136, 48))
        else:
            t.set(x, 13, lit(PLASTIC, -40))
    t.glow(7.5, 7.5, 3.5, color, 0.2)
    t.light_from_top_left(16, -24)
    t.outline(-70)
    t.save('item/module_%s.png' % name)


def paper_sheet(t, x0, y0, x1, y1, paper, curl=True):
    """A sheet of paper: slightly warm at the top, a soft shadow toward the bottom right, fibres, a curled corner."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            v = 8 - 14 * ((y - y0) / max(1, y1 - y0)) * 0.7 - 6 * ((x - x0) / max(1, x1 - x0)) * 0.3
            t.set(x, y, lit(paper, round(v) + t.rng.choice((0, 0, 0, 2, -2, -4))))
    if curl:
        t.set(x1, y1, (0, 0, 0), 0)
        t.set(x1 - 1, y1, lit(paper, -30)); t.set(x1, y1 - 1, lit(paper, -30))
        t.set(x1 - 1, y1 - 1, lit(paper, 20))


def paper_item(seed, name, draw):
    t = Tex(seed=seed)
    paper = (240, 236, 222)
    paper_sheet(t, 3, 1, 12, 14, paper)
    for y in (1, 2):
        for x in range(3, 13):
            t.set(x, y, lit(COMPANY, 10 - (y - 1) * 14))
    t.set(4, 1, lit(COMPANY, 40)); t.set(5, 1, (240, 244, 250))
    draw(t)
    t.light_from_top_left(16, -22)
    edge_outline(t, (58, 62, 74))
    t.save('item/' + name + '.png')


def guard_contract():
    def draw(t):
        for y in range(4, 11):
            half = 3 if y < 8 else 3 - (y - 7)
            for x in range(8 - half, 8 + half):
                t.set(x, y, lit(COMPANY_DARK, 16 - (y - 4) * 5 - (x - 5) * 2))
        t.rect(7, 5, 8, 9, (236, 240, 246))
        t.set(8, 5, (255, 255, 255)); t.set(8, 9, (200, 206, 216))
        for x in range(4, 12):
            t.set(x, 12, (110, 110, 120) if x % 4 else (150, 150, 160))
        t.set(10, 11, (60, 60, 70)); t.set(11, 12, (60, 60, 70))
    paper_item(55, 'guard_contract', draw)


def branch_charter():
    def draw(t):
        for y in range(5, 12):
            for x in range(5, 11):
                t.set(x, y, lit((230, 232, 236), 8 - (x - 5) * 3))                 # tiny office building
        for y in (6, 8):
            for x in (6, 7, 9):
                t.set(x, y, (120, 200, 240) if x != 9 else (90, 160, 210))
        t.rect(7, 10, 8, 11, (90, 70, 50))
        t.rect(4, 4, 11, 4, COMPANY_DARK)
        t.set(4, 4, lit(COMPANY_DARK, 30))
        for x, y in ((9, 12), (10, 12), (11, 12), (10, 13), (9, 11), (10, 11), (11, 11)):
            t.set(x, y, (200, 40, 50))                                             # seal
        t.set(9, 11, (240, 100, 100)); t.set(11, 12, (150, 24, 34))
    paper_item(56, 'branch_charter', draw)


def partnership_charter():
    """A scroll: rolled ends with shading round the roll, letterhead, writing, signatures, a wax seal with a ribbon."""
    t = Tex(seed=49)
    paper = (238, 230, 206)
    paper_sheet(t, 3, 3, 12, 12, paper, curl=False)
    for y, sgn in ((1, 1), (2, 0), (13, 0), (14, -1)):
        for x in range(2, 14):
            v = (16, -4, 8, -26)[(1, 2, 13, 14).index(y)]
            t.set(x, y, lit(paper, v - (x - 2) + t.rng.choice((0, 0, 2))))
    for y in (1, 2, 13, 14):
        t.set(2, y, lit(paper, -30)); t.set(13, y, lit(paper, -40))
    t.rect(4, 4, 9, 4, COMPANY)
    t.set(4, 4, lit(COMPANY, 30))
    for y in (6, 8):
        for x in range(4, 12):
            if (x + y) % 5:
                t.set(x, y, (110, 110, 120))
    for x, y in ((8, 10), (9, 10), (10, 10), (8, 11), (9, 11), (10, 11), (9, 12)):
        t.set(x, y, (200, 40, 50))
    t.set(8, 10, (240, 100, 100)); t.set(10, 11, (150, 24, 34))
    t.set(8, 12, (170, 30, 40)); t.set(10, 12, (170, 30, 40)); t.set(8, 13, (150, 24, 34)); t.set(10, 13, (150, 24, 34))
    t.set(4, 11, (60, 60, 70)); t.set(5, 10, (60, 60, 70)); t.set(6, 11, (60, 60, 70))
    t.light_from_top_left(14, -20)
    edge_outline(t, (70, 56, 40))
    t.save('item/partnership_charter.png')


def eotm_plaque():
    """Employee of the Month: a walnut plaque with grain and a bevel, a brass plate with a polished highlight, a framed
    portrait, an engraved name and four brass pins."""
    t = Tex(seed=57)
    wood = (120, 78, 44)
    for y in range(1, 15):
        for x in range(2, 14):
            grain = 6 if (x * 3 + (y // 3)) % 7 == 0 else 0
            t.set(x, y, lit(wood, 6 - (y - 1) - grain + t.rng.choice((0, 0, 3, -3))))
    t.bevel(2, 1, 13, 14, hi=24, lo=-30)
    brass = (236, 196, 70)
    for y in range(3, 13):
        for x in range(4, 12):
            t.set(x, y, lit(brass, 16 - (y - 3) * 3 - (x - 4) * 2))
    t.inset(4, 3, 11, 12, hi=20, lo=-36)
    for i in range(4):
        t.adjust(5 + i, 7 - i, 26)                                                # polish streak
    t.rect(6, 4, 9, 7, (60, 44, 30))
    t.rect(7, 4, 8, 5, (210, 168, 132)); t.rect(6, 6, 9, 7, COMPANY_DARK)        # portrait
    t.set(7, 4, (90, 66, 50)); t.set(8, 4, (90, 66, 50)); t.set(7, 6, (236, 240, 246))
    for x in range(5, 11):
        t.set(x, 9, lit(brass, -60) if x % 3 else lit(brass, -40))               # engraved name
    t.set(7, 11, lit(brass, -60)); t.set(8, 11, lit(brass, -60))
    for x, y in ((3, 2), (12, 2), (3, 13), (12, 13)):
        t.set(x, y, (250, 224, 120)); t.adjust(x + 1, y + 1, -20)
    t.outline(-70)
    t.save('item/eotm_plaque.png')


def cup(seed, name, lid):
    """A paper coffee cup: tapered, rounded shading, a corrugated sleeve with the company mark, a ridged lid with a sip
    hole, and a wisp of steam."""
    t = Tex(seed=seed)
    for y in range(5, 15):
        inset = (y - 5) // 4
        x0, x1 = 4 + inset, 11 - inset
        for x in range(x0, x1 + 1):
            e = (x - x0) / max(1, x1 - x0)
            t.set(x, y, lit((242, 240, 232), round(14 - 34 * e * e) - (y - 5)))
    for y in range(8, 11):
        inset = (y - 5) // 4
        x0, x1 = 4 + inset, 11 - inset
        for x in range(x0, x1 + 1):
            e = (x - x0) / max(1, x1 - x0)
            t.set(x, y, lit((150, 100, 60), round(12 - 30 * e * e) + (4 if x % 2 else -4)))
    t.set(7, 9, COMPANY); t.set(8, 9, lit(COMPANY, -20))
    for x in range(3, 13):
        e = (x - 3) / 9
        t.set(x, 4, lit(lid, round(14 - 34 * e * e)))
        t.set(x, 3, lit(lid, round(24 - 30 * e * e)))
    for x in range(5, 11):
        t.set(x, 2, lit(lid, 20 - (x - 5) * 4))
    t.set(9, 2, (30, 30, 34))
    for x, y in ((6, 1), (7, 0)):
        t.set(x, y, (240, 240, 244), 120)
    t.outline(-70)
    t.save('item/' + name + '.png')


def energy_bar():
    """A wrapped energy bar on the diagonal: shiny foil wrapper in company blue with a gold stripe, crimped ends and a
    torn corner showing the bar."""
    t = Tex(seed=60)
    blue, gold = (60, 140, 220), (240, 200, 70)
    for i in range(10):
        x, y = 3 + i, 11 - i // 2
        for k, dy in enumerate(range(-2, 2)):
            c = gold if i in (4, 5) else blue
            if i == 9:
                c = (150, 104, 60) if k > 0 else blue                              # torn end, bar showing
            t.set(x, y + dy, lit(c, (22, 8, -6, -26)[k]))
    for i in (0, 9):
        x, y = 3 + i, 11 - i // 2
        for dy in range(-2, 2):
            t.adjust(x, y + dy, 10 if dy % 2 else -14)                              # crimps
    t.set(6, 8, (255, 255, 255)); t.set(7, 8, (220, 240, 255))
    t.set(10, 6, (255, 255, 255))
    t.outline(-70)
    t.save('item/energy_bar.png')


def goop_gummies():
    """A bag of gummies: crinkled foil-backed bag with a window, the gummies glossy and translucent inside."""
    t = Tex(seed=61)
    bag = (200, 220, 240)
    for y in range(3, 15):
        for x in range(3, 13):
            t.set(x, y, lit(bag, 10 - (x - 3) * 2 - (y - 3) + (4 if (x + y * 2) % 5 == 0 else 0)))
    for x in range(3, 13):
        t.set(x, 3, lit(COMPANY, 16 if x % 2 else 4)); t.set(x, 4, lit(COMPANY, -10))
    t.rect(4, 6, 11, 13, lit(bag, -40))                                            # window
    t.inset(4, 6, 11, 13, hi=12, lo=-16)
    for x, y, c in ((5, 7, (255, 120, 140)), (8, 8, GOOP), (10, 6, (140, 230, 160)), (5, 11, (250, 210, 90)),
                    (9, 11, GOOP), (7, 10, (180, 140, 240))):
        t.set(x, y, lit(c, 30)); t.set(x + 1, y, c); t.set(x, y + 1, c); t.set(x + 1, y + 1, lit(c, -30))
    t.light_from_top_left(16, -22)
    t.outline(-70)
    t.save('item/goop_gummies.png')


def mystery_meat():
    """A slab of something: marbled fat, a cut face, an unidentified green fleck and a shine that shouldn't be there."""
    t = Tex(seed=62)
    meat = (170, 90, 100)
    blob_shade(t, 7.8, 8.6, 5.4, 4.2, meat, hi=22, lo=-34)
    for x, y in ((4, 8), (5, 7), (6, 7), (9, 9), (10, 9), (11, 8), (7, 10)):
        t.set(x, y, lit((236, 206, 206), -(y - 7) * 6))                            # marbling
    t.set(10, 6, (120, 200, 120)); t.set(11, 6, (90, 170, 90))
    t.set(5, 6, (255, 236, 236)); t.set(6, 5, (255, 220, 220))
    edge_outline(t, (60, 30, 36))
    t.save('item/mystery_meat.png')


def goop_sushi():
    """Two pieces of goop maki: nori wrap with a sheen, rice grains, a glossy goop centre with a salmon-pink stripe."""
    t = Tex(seed=63)
    for cx, cy in ((5.0, 9.5), (10.5, 8.0)):
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + 0.5 - cx, (y + 0.5 - cy) * 1.15)
                if d >= 3.2:
                    continue
                if d > 2.4:
                    c = lit((34, 56, 34), 14 if x + 0.5 < cx and y + 0.5 < cy else -6)
                elif d > 1.3:
                    c = lit((246, 244, 236), t.rng.choice((6, 0, -10)))
                elif d > 0.6:
                    c = (240, 130, 90)
                else:
                    c = GOOP
                t.set(x, y, c)
        t.set(int(cx) - 1, int(cy - 1), (255, 255, 255))
    t.set(2, 8, (90, 120, 90)); t.set(8, 6, (90, 120, 90))
    edge_outline(t, (20, 30, 20))
    t.save('item/goop_sushi.png')


def goop_smoothie():
    """A smoothie: clear cup with condensation, pink smoothie with a goop swirl on top, a domed lid and a striped straw."""
    t = Tex(seed=64)
    for y in range(6, 15):
        inset = (y - 6) // 5
        x0, x1 = 5 + inset, 10 - inset
        for x in range(x0, x1 + 1):
            e = (x - x0) / max(1, x1 - x0)
            t.set(x, y, lit((230, 140, 180), round(14 - 30 * e * e) - (y - 6) * 2))
    for x, y in ((6, 9), (9, 11), (7, 12)):
        t.set(x, y, (250, 210, 230))                                               # condensation
    for x in range(5, 11):
        t.set(x, 6, lit(GOOP, 6 - (x - 5) * 3)); t.set(x, 7, lit(GOOP, -10) if x % 2 else lit((230, 140, 180), 10))
    for x in range(5, 11):
        t.set(x, 5, (220, 226, 236, 255))
    for x in range(6, 10):
        t.set(x, 4, (236, 240, 248))
    for y, c in ((3, (240, 240, 240)), (2, (230, 80, 90)), (1, (240, 240, 240))):
        t.set(9, y, c)
    t.set(10, 0, (230, 80, 90))
    t.outline(-70)
    t.save('item/goop_smoothie.png')


def goop_pie():
    """A goop pie: crimped golden crust with baked highlights, a lattice over a glossy goop filling."""
    t = Tex(seed=65)
    crust = (210, 160, 90)
    for y in range(5, 14):
        for x in range(1, 15):
            d = ((x + 0.5 - 8) / 6.8) ** 2 + ((y + 0.5 - 9) / 4.0) ** 2
            if d > 1:
                continue
            if d > 0.62:
                c = lit(crust, 16 if y < 9 else -16)
                if (x + y) % 2 == 0:
                    c = lit(c, 10)                                                 # crimps
            else:
                c = lit(GOOP, 10 - (y - 6) * 5)
                if (x + y) % 4 == 0 or (x - y) % 4 == 0:
                    c = lit(crust, 6 - (y - 6) * 3)                                # lattice
            t.set(x, y, c)
    for x in range(3, 13):
        if t.opaque(x, 13):
            t.set(x, 13, lit(crust, -40))
    t.set(5, 7, (255, 255, 255)); t.set(4, 6, lit(crust, 40))
    t.outline(-70)
    t.save('item/goop_pie.png')


def key_to_the_village():
    """A ceremonial key: polished gold bow with a set blue gem, a ribbed collar, a shaft with a bright edge, cut teeth."""
    t = Tex(seed=50)
    gold = (236, 196, 70)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 5, y - 5)
            if 1.6 <= d < 3.7:
                l = ((5 - x) + (5 - y)) / 4.0
                t.set(x, y, lit(gold, round(24 * l)))
    for i in range(7):
        t.set(7 + i, 7 + i, lit(gold, 18)); t.set(8 + i, 7 + i, lit(gold, -26))
    t.set(8, 8, lit(gold, -40)); t.set(7, 8, lit(gold, -10))                       # collar
    for x, y in ((11, 13), (12, 13), (13, 11), (13, 10), (12, 11)):
        t.set(x, y, lit(gold, -10))
    t.set(5, 5, COMPANY); t.set(4, 4, lit(COMPANY, 60)); t.set(6, 6, lit(COMPANY, -40)); t.set(5, 4, lit(COMPANY, 20))
    t.set(3, 3, (255, 250, 210))
    edge_outline(t, (70, 50, 16))
    t.save('item/key_to_the_village.png')


def tenure_goop():
    """Tenure Goop: a lump of goop shot through with gold, glossy, with veins that catch the light and a halo."""
    t = Tex(seed=76)
    gold = (246, 204, 92)
    base = mix(GOOP, gold, 0.42)
    blob_shade(t, 7.6, 8.8, 5.4, 4.8, base, hi=26, lo=-34)
    for x, y in ((4, 9), (5, 8), (6, 8), (7, 9), (8, 10), (9, 10), (10, 9), (11, 9), (8, 7), (9, 6)):
        t.set(x, y, lit(gold, 10 - (y - 6) * 6))
    t.set(9, 6, (255, 250, 210))
    for x, y in ((5, 6), (6, 5), (6, 6)):
        t.set(x, y, (255, 255, 240))
    edge_outline(t, (96, 74, 30))
    t.glow(7.6, 8.8, 6.5, gold, 0.18)
    t.save('item/tenure_goop.png')


# ------------------------------------------------------------------ round 16: Herobrine's reward
def goop_shard():
    """A Goop Shard: a long, sharp sliver of crystallized goop, white-blue with a faint pink and cyan sheen on its
    edges, a darker seam down the middle and a white-hot glint where the light catches it."""
    t = Tex(seed=1601)
    base = (206, 228, 246)
    # The shard runs from bottom left to top right; across its width it is cut into two facets.
    for y in range(16):
        for x in range(16):
            along = (x - (15 - y)) * 0.0 + (x + (15 - y)) / 2.0          # 0 at bottom left .. 15 at top right
            across = (x - (15 - y)) / 2.0                                  # 0 on the ridge
            # Angular, like a broken crystal: widens fast from the butt, then tapers straight to a sharp tip.
            half = 2.9 * (along - 1.5) / 3.5 if along < 5.0 else 2.9 * (14.0 - along) / 9.0
            if along < 1.5 or along > 14 or abs(across) > half:
                continue
            v = 26 if across < 0 else -14                                  # the lit facet and the shaded one
            v += int(8 * math.sin(along * 0.9))                            # growth bands
            c = lit(base, v + t.rng.choice((0, 0, 4, -4)))
            if abs(across) > half - 0.9:                                   # iridescent edges
                c = mix(c, (255, 170, 220) if across < 0 else (130, 230, 255), 0.45)
            t.set(x, y, c)
    for i in range(3, 13):
        x, y = i, 15 - i
        if t.opaque(x, y):
            t.adjust(x, y, -34)                                            # the seam
    for x, y in ((9, 5), (10, 4), (10, 5), (11, 4)):
        if t.opaque(x, y):
            t.set(x, y, (255, 255, 255))                                   # glint near the tip
    if t.opaque(5, 9):
        t.set(5, 9, (235, 248, 255))
    edge_outline(t, (40, 60, 96))
    t.glow(9.5, 6.5, 5.0, (170, 225, 255), 0.18)
    t.save('item/goop_shard.png')


def portal_swirl(t, oy, x0, y0, x1, y1, phase, round_mask=False):
    """A slow white goop vortex filling a rectangle (or the circle inside it), turned by {phase} (0..1)."""
    cx, cy = (x0 + x1 + 1) / 2.0, (y0 + y1 + 1) / 2.0
    r = min(x1 - x0 + 1, y1 - y0 + 1) / 2.0
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            if round_mask and d > r:
                continue
            a = math.atan2(dy, dx)
            arm = math.sin(a * 3 + d * 0.9 - phase * math.tau)             # three spiral arms
            v = 0.5 + 0.5 * arm
            v *= max(0.25, 1.0 - d / (r + 3.0))                            # brighter toward the eye
            c = mix((70, 96, 150), (246, 250, 255), v)
            if d < 1.3:
                c = (255, 255, 255)
            t.set(x, oy + y, c)


def goop_portal_side():
    """The Goop Portal's sides: a heavy dark-alloy frame with company-blue conduits and corner bolts around a window
    onto a turning goop vortex (animated)."""
    frames = 16
    t = Tex(16, 16 * frames, seed=1602)
    for f in range(frames):
        oy = 16 * f
        sub = Tex(seed=1602)
        shaded_panel(sub, 0, 0, 15, 15, DARK_STEEL, noise=3, grad=6)
        for x in range(16):
            for y in range(16):
                t.set(x, oy + y, sub.get(x, y)[:3])
        portal_swirl(t, oy, 3, 3, 12, 12, f / frames)
        for i in range(3, 13):                                             # recessed window lip
            t.adjust(i, oy + 2, -40); t.adjust(2, oy + i, -40)
            t.adjust(i, oy + 13, 18); t.adjust(13, oy + i, 18)
        for i in (5, 10):                                                  # conduits into the window
            t.set(i, oy + 1, COMPANY); t.set(i, oy + 14, COMPANY_DARK)
            t.set(1, oy + i, COMPANY); t.set(14, oy + i, COMPANY_DARK)
        for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
            t.set(x, oy + y, lit(STEEL, 20)); t.set(x + (1 if x < 8 else -1), oy + y + (1 if y < 8 else -1), lit(DARK_STEEL, -30))
    t.save('block/goop_portal_side.png')
    with open(os.path.join(ROOT, 'block', 'goop_portal_side.png.mcmeta'), 'w') as out:
        out.write('{\n  "animation": {\n    "frametime": 3\n  }\n}\n')


def goop_portal_top():
    """The top: a round port onto the vortex inside a ring of company-blue lights (animated)."""
    frames = 16
    t = Tex(16, 16 * frames, seed=1603)
    for f in range(frames):
        oy = 16 * f
        sub = Tex(seed=1603)
        shaded_panel(sub, 0, 0, 15, 15, DARK_STEEL, noise=3, grad=6)
        for x in range(16):
            for y in range(16):
                t.set(x, oy + y, sub.get(x, y)[:3])
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
                if 5.6 < d <= 6.8:
                    t.set(x, oy + y, lit(STEEL, 10 if x + y < 15 else -22))   # the ring
        portal_swirl(t, oy, 3, 3, 12, 12, -f / frames, round_mask=True)
        for k in range(8):                                                 # lights chasing round the ring
            a = k / 8 * math.tau
            x, y = int(8 + math.cos(a) * 6.2), int(8 + math.sin(a) * 6.2)
            on = (k - f // 2) % 8 in (0, 1)
            t.set(x, oy + y, (150, 225, 255) if on else COMPANY_DARK)
    t.save('block/goop_portal_top.png')
    with open(os.path.join(ROOT, 'block', 'goop_portal_top.png.mcmeta'), 'w') as out:
        out.write('{\n  "animation": {\n    "frametime": 3\n  }\n}\n')


def goop_shell():
    """Herobrine's goop shell, drawn as a slow swirl over him (additive: black shows nothing). 64 by 32, tiling."""
    t = Tex(64, 32, seed=1605)
    for y in range(32):
        for x in range(64):
            u, v = x / 64.0 * math.tau, y / 32.0 * math.tau
            w = math.sin(u * 2 + v * 1 + math.sin(v * 2) * 0.8) + 0.6 * math.sin(u * 3 - v * 2)
            w = max(0.0, w - 0.4) / 1.2
            n = t.rng.uniform(-0.05, 0.05)
            k = max(0.0, min(1.0, w + n))
            t.set(x, y, mix((0, 0, 0), (150, 190, 230), k ** 1.4))
    t.save('entity/goop_shell.png')


def round16():
    goop_shard()
    goop_portal_side()
    goop_portal_top()
    goop_portal_bottom()
    goop_shell()


# ------------------------------------------------------------------ round 17: what the goop leaves of a tree
HUSK = (196, 190, 176)


def goop_husk_side():
    """A natural log after the goop has been through it: bark bleached to bone, split, with goop in the cracks."""
    t = Tex(seed=1701)
    rng = random.Random(1702)
    for x in range(16):                                  # vertical bark plates, each column its own shade
        shade = rng.randint(-14, 10)
        for y in range(16):
            t.set(x, y, lit(HUSK, shade + rng.randint(-4, 4)))
    for x in (2, 6, 7, 11, 14):                          # deep splits between plates
        y0 = rng.randrange(0, 6)
        for y in range(y0, min(16, y0 + rng.randint(7, 14))):
            t.set(x, y, lit(HUSK, -48 + rng.randint(-6, 6)))
            t.adjust(x + 1, y, 10)                       # lit lip on the far side of each split
    for _ in range(5):                                   # goop seeping out of the splits
        x, y = rng.choice((2, 6, 7, 11, 14)), rng.randrange(16)
        for dy in range(rng.randint(1, 3)):
            t.set(x, (y + dy) % 16, lit(GOOP, 8 - 6 * dy))
    for _ in range(3):                                   # glistening specks
        t.set(rng.randrange(16), rng.randrange(16), (255, 255, 250))
    t.save('block/goop_husk.png')


def goop_husk_top():
    """The cut end: pale growth rings gone soft, a core of goop where the heartwood was."""
    t = Tex(seed=1703)
    rng = random.Random(1704)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d > 7.2:
                c = lit(HUSK, -30 + rng.randint(-5, 5))          # bark rim
            else:
                ring = int(d * 1.3) % 2
                c = lit(mix(HUSK, (226, 220, 204), 0.5), (8 if ring else -6) + rng.randint(-3, 3))
            if d < 2.6:
                c = lit(GOOP, int(10 * (1 - d / 2.6)) + rng.randint(-3, 3))
            t.set(x, y, c)
    for _ in range(3):                                   # radial checks
        a = rng.uniform(0, math.tau)
        for r in range(3, 8):
            t.adjust(int(7.5 + math.cos(a) * r), int(7.5 + math.sin(a) * r), -26)
    t.save('block/goop_husk_top.png')


def round17():
    goop_husk_side()
    goop_husk_top()


# ------------------------------------------------------------------ round 18: goop wildlife
# The boxes match client/GoopWildlifeModels.java (texOffs u, v and size w, h, d). Keep them the same.
GOOP_COW_BOXES = [('head', 0, 0, 8, 8, 6), ('horn', 22, 0, 1, 3, 1), ('body', 18, 4, 12, 18, 10),
                  ('udder', 52, 0, 4, 6, 1), ('leg', 0, 16, 4, 12, 4)]
GOOP_PIG_BOXES = [('head', 0, 0, 8, 8, 8), ('snout', 16, 16, 4, 3, 1), ('body', 28, 8, 10, 16, 8), ('leg', 0, 16, 4, 6, 4)]
GOOP_SHEEP_BOXES = [('head', 0, 0, 6, 6, 8), ('body', 28, 8, 8, 16, 6), ('leg', 0, 16, 4, 12, 4)]
GOOP_CHICKEN_BOXES = [('head', 0, 0, 4, 6, 3), ('beak', 14, 0, 4, 2, 2), ('wattle', 14, 4, 2, 2, 2),
                      ('body', 0, 9, 6, 8, 6), ('leg', 26, 0, 3, 5, 3), ('wing', 24, 13, 1, 4, 6)]
SOCKET = (38, 40, 50)
SOCKET_GLOW = (150, 192, 232)


def _sheet_cells(w, h, n, seed, min_d=4.0):
    rng = random.Random(seed)
    pts = []
    tries = 0
    while len(pts) < n and tries < 20000:
        tries += 1
        x, y = rng.uniform(0, w), rng.uniform(0, h)
        if all(math.hypot(x - a, y - b) >= min_d for a, b in pts):
            pts.append((x, y))
    return pts


def goop_coat(name, boxes, under, seed, patches=None, cover=0.72, extra=None, size=(64, 32), parts_under=None, holes_n=None):
    """
    A farm animal under a goop coat, on the model's own texture layout. The animal's own colour (under, or patches for
    a cow's markings) shows through in a few torn places, with a darker wet rim where the goop's edge lifts; everywhere
    else is white goop tissue with blue-grey veins in its creases, lighter on top faces and in shadow underneath. Eyes
    are hollow, with a faint blue light far back in them.
    """
    W, H = size
    t = Tex(W, H, seed=seed)
    rng = random.Random(seed + 1)
    cells = _sheet_cells(W, H, 34 * (W * H) // 2048, seed + 2, min_d=5.4)
    holes = _sheet_cells(W, H, holes_n or 16 * (W * H) // 2048, seed + 3, min_d=7.0 if not holes_n else 4.2)
    hole_r = {i: rng.uniform(1.2, 2.6) * (1.0 - cover) / 0.28 for i in range(len(holes))}

    def field(x, y):
        ds = sorted(math.hypot(x + 0.5 - a, y + 0.5 - b) for a, b in cells)
        return ds[1] - ds[0], ds[0]

    def hole(x, y):
        best = 9.0
        for i, (a, b) in enumerate(holes):
            best = min(best, math.hypot(x + 0.5 - a, y + 0.5 - b) - hole_r[i])
        return best

    def animal_colour(x, y, part=None):
        # Round 19: a colour (or a function of x, y) per model part, for monsters with clothes or bones under the goop.
        if parts_under and part in parts_under:
            c = parts_under[part]
            return c(x, y) if callable(c) else c
        if patches:
            for (a, b, r, c) in patches:
                if math.hypot(x - a, y - b) < r:
                    return c
        return under

    def face(part):
        def paint(fname, x0, y0, fw, fh):
            light = {'top': 12, 'bottom': -22, 'front': 2, 'back': -6, 'right': -2, 'left': -4}[fname]
            for yy in range(y0, y0 + fh):
                for xx in range(x0, x0 + fw):
                    local = (yy - y0) / max(1, fh - 1)
                    grad = int(6 - 12 * local) if fname not in ('top', 'bottom') else 0
                    hl = hole(xx, yy)
                    m, centre = field(xx, yy)
                    width = 0.32 + 0.3 * (0.5 + 0.5 * math.sin(xx * 0.7 + yy * 1.3 + seed))   # veins thicken and thin
                    if part == 'leg' and fname != 'top' and local > 0.78:
                        hl = -1        # hooves and feet show under the goop
                    if hl < 0:
                        c = lit(animal_colour(xx, yy, part), light + grad + rng.choice((0, 0, -4, 3)))
                        if part == 'leg' and local > 0.85 and fname != 'top' and name != 'goop_chicken':
                            c = lit((58, 48, 44), light + rng.choice((0, -3, 3)))
                    elif hl < 0.9:
                        c = lit(mix(VEIN_CORE, (120, 120, 132), 0.3), light - 6)   # the goop's wet lifted edge
                    else:
                        dome = int(8 - 4 * min(1.0, centre / 3.5))          # each lobe a soft swelling
                        surface = lit(GOOP, light + grad + dome + rng.choice((0, 0, -3, 2)))
                        if m < width:
                            c = lit(VEIN_CORE, light)
                        elif m < width + 0.9:
                            c = mix(VEIN, surface, (m - width) / 0.9)
                        else:
                            c = surface
                    t.set(xx, yy, c)
        return paint

    for part, u, v, w, h, d in boxes:
        box(t, u, v, w, h, d, face(part))
    if extra:
        extra(t, rng)
    t.save('entity/%s.png' % name)


def _eyes(t, pts):
    for (x, y) in pts:
        t.set(x, y, SOCKET)
    x, y = pts[-1]
    t.set(x, y, mix(SOCKET, SOCKET_GLOW, 0.55))


def goop_cow():
    def face(t, rng):
        # head front is at (6, 6), 8 x 8: hollow eyes, a goop-smoothed muzzle with two dark nostrils.
        _eyes(t, [(7, 9), (8, 9), (8, 10)])
        _eyes(t, [(12, 9), (11, 9), (11, 10)])
        for x in range(8, 12):
            for y in range(12, 14):
                t.set(x, y, lit(GOOP, -8 + rng.choice((0, -3))))
        t.set(9, 12, SOCKET); t.set(10, 12, SOCKET)
        for (x, y) in ((22, 1), (22, 2), (23, 1), (24, 1), (25, 1)):
            t.set(x, y, lit((196, 190, 170), -6))                      # horns, goop-crusted bone
    goop_coat('goop_cow', GOOP_COW_BOXES, (238, 232, 222), 1801,
              patches=[(30, 20, 5, (74, 52, 38)), (44, 26, 4, (74, 52, 38)), (55, 18, 5, (74, 52, 38)),
                       (3, 10, 3, (74, 52, 38)), (20, 26, 4, (74, 52, 38))], cover=0.70, extra=face)


def goop_pig():
    def face(t, rng):
        _eyes(t, [(9, 11), (10, 11)])           # head front is at (8, 8), 8 x 8
        _eyes(t, [(14, 11), (13, 11)])
        for x in range(17, 21):                 # snout front (17, 17), 4 x 3
            for y in range(17, 20):
                t.set(x, y, lit(mix((228, 150, 146), GOOP, 0.45), rng.choice((0, -4))))
        t.set(18, 18, SOCKET); t.set(19, 18, SOCKET)
    goop_coat('goop_pig', GOOP_PIG_BOXES, (226, 150, 146), 1811, cover=0.68, extra=face)


def goop_sheep():
    def face(t, rng):
        _eyes(t, [(8, 10), (9, 10)])            # head front is at (8, 8), 6 x 6
        _eyes(t, [(13, 10), (12, 10)])
        t.set(10, 13, SOCKET); t.set(11, 13, SOCKET)
    goop_coat('goop_sheep', GOOP_SHEEP_BOXES, (214, 196, 170), 1821, cover=0.74, extra=face)


def goop_chicken():
    def face(t, rng):
        _eyes(t, [(3, 5)])                      # head front is at (3, 3), 4 x 6
        _eyes(t, [(6, 5)])
        for (x, y) in [(xx, yy) for xx in range(14, 26) for yy in range(0, 4)]:
            if t.get(x, y)[3]:
                t.set(x, y, lit(mix((214, 160, 72), GOOP, 0.5), rng.choice((0, -5, 3))))     # goop-dulled beak
        for (x, y) in [(xx, yy) for xx in range(14, 22) for yy in range(4, 8)]:
            if t.get(x, y)[3]:
                t.set(x, y, lit(mix((180, 70, 70), GOOP, 0.4), rng.choice((0, -5))))         # wattle, faded
        for (x, y) in [(xx, yy) for xx in range(26, 38) for yy in range(0, 8)]:
            if t.get(x, y)[3] and y >= 4:
                t.set(x, y, lit(mix((214, 160, 72), GOOP, 0.35), rng.choice((0, -6))))        # feet
    goop_coat('goop_chicken', GOOP_CHICKEN_BOXES, (236, 234, 228), 1831, cover=0.80, extra=face)


def goop_drifter():
    """The slime layout (64 x 32) as a small jelly: a clear, faintly blue shell with a bright rim, a glowing pale-blue
    core with veins, two dim eyes and no mouth."""
    t = Tex(64, 32, seed=1840)
    rng = random.Random(1841)
    for yy in range(32):
        for xx in range(64):
            t.set(xx, yy, (0, 0, 0), 0)
    shell_c = mix(GOOP, (200, 224, 246), 0.35)

    def shell(name, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                edge = xx in (x, x + w - 1) or yy in (y, y + h - 1)
                c = lit(shell_c, (12 if edge else -4) + rng.choice((0, 0, -4, 4)))
                t.set(xx, yy, c, 190 if edge else 110)
        if name != 'bottom':
            t.set(x + 1, y + 1, (255, 255, 255), 230); t.set(x + 2, y + 1, (255, 255, 255), 190)
    box(t, 0, 0, 8, 8, 8, shell)

    def core(name, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                r = math.hypot(xx - (x + w / 2 - 0.5), yy - (y + h / 2 - 0.5)) / (w / 2)
                c = mix((236, 246, 255), (170, 204, 236), min(1.0, r))
                if (xx + yy) % 5 == 0 and r > 0.4:
                    c = mix(c, VEIN_CORE, 0.5)
                t.set(xx, yy, c)
    box(t, 0, 16, 6, 6, 6, core)

    def eye(name, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                t.set(xx, yy, (84, 104, 140))
    box(t, 32, 0, 2, 2, 2, eye)
    box(t, 32, 4, 2, 2, 2, eye)
    box(t, 32, 8, 1, 1, 1, core)      # no mouth: the mouth cube wears the core colour
    t.save('entity/goop_drifter.png')


def goop_nest_side():
    """A swollen sac of goop: big glossy lobes bulging out between thick veins, darker toward the bottom, with two dark
    pores the drifters squeeze out of."""
    t = Tex(seed=1850)
    rng = random.Random(1851)
    seeds = _torus_seeds(4, 1852, min_d=6.0)
    for y in range(16):
        for x in range(16):
            d1, d2, _ = _cells(x, y, seeds)
            m = d2 - d1
            dome = min(1.0, d1 / 5.0)
            base = lit(GOOP, int(14 - 26 * dome - y * 1.1) + rng.choice((0, 0, -3, 2)))
            if m < 0.9:
                c = lit(VEIN_CORE, -6 - y)
            elif m < 1.9:
                c = mix(VEIN, base, (m - 0.9))
            else:
                c = base
            t.set(x, y, c)
    for (px, py) in ((4, 9), (11, 5)):
        for (dx, dy) in ((0, 0), (1, 0), (0, 1), (1, 1)):
            t.set(px + dx, py + dy, SOCKET)
        t.set(px - 1, py, lit(VEIN_CORE, -10)); t.set(px + 2, py + 1, lit(GOOP, 18))
    for _ in range(4):
        x, y = rng.randrange(1, 15), rng.randrange(1, 10)
        if t.get(x, y)[0] > 200:
            t.set(x, y, (255, 255, 252))
    t.save('block/goop_nest_side.png')


def goop_nest_top():
    """The top of the sac: veins running in from the edge to a puckered pore in the middle."""
    t = Tex(seed=1860)
    rng = random.Random(1861)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            vein = abs(math.sin(a * 3.5 + r * 0.25)) < 0.18 and r > 2.2
            c = lit(GOOP, int(10 - r * 1.6) + rng.choice((0, 0, -3, 2)))
            if vein:
                c = mix(c, VEIN_CORE, 0.75)
            if r < 1.6:
                c = SOCKET
            elif r < 2.6:
                c = lit(VEIN_CORE, -8)
            t.set(x, y, c)
    t.save('block/goop_nest_top.png')


def goop_specimen():
    """A small sealed specimen jar: thick glass with a highlight, a lump of goop with a vein suspended inside, a company
    blue lid and a white label."""
    t = Tex(seed=1870)
    glass = (196, 222, 236)
    m = char_map(t, [
        '....LLLLLLL.....',
        '...LLLLLLLLL....',
        '....NNNNNNN.....',
        '...GGGGGGGGG....',
        '..GGGGGGGGGGG...',
        '..GGGGGGGGGGG...',
        '..GGGGGGGGGGG...',
        '..GGGGGGGGGGG...',
        '..GGGGGGGGGGG...',
        '..GGGGGGGGGGG...',
        '..GGGGGGGGGGG...',
        '..GGGGGGGGGGG...',
        '...GGGGGGGGG....',
    ], 1, 2)
    for (x, y), ch in m.items():
        if ch == 'L':
            t.set(x, y, lit(COMPANY, 10 - (y - 2) * 14))
        elif ch == 'N':
            t.set(x, y, lit(STEEL, -10))
        else:
            t.set(x, y, lit(glass, -6 - (y - 5)), 150)
    blob = char_map(t, [
        '...gggg..',
        '.ggggggg.',
        'gggvgggg.',
        'ggggvggggg',
        '.gggggvgg',
        '..ggggg..',
    ], 4, 7)
    for (x, y), ch in blob.items():
        t.set(x, y, lit(VEIN_CORE, -6) if ch == 'v' else lit(GOOP, 8 - (y - 7) * 4))
    for x in range(4, 12):                                    # label
        t.set(x, 13, (246, 244, 236)); t.set(x, 14, (232, 230, 220))
    t.set(5, 13, COMPANY_DARK); t.set(6, 13, COMPANY_DARK)
    for y in range(6, 13):
        t.set(4, y, (250, 252, 255), 210)                     # glass highlight
    t.outline()
    t.save('item/goop_specimen.png')


def auditor_entity():
    """The auditor: a charcoal three-piece suit, white shirt, thin black tie, rimless glasses, hair combed flat, and a
    clipboard tucked against one arm. Polite, unreadable."""
    p = Person(1880)
    skin, hair, suit, shirt, tie = (206, 168, 136), (52, 44, 40), (58, 60, 68), (242, 242, 240), (24, 24, 28)
    draw_head(p, skin, hair, 'short', eyes='glasses', iris=(80, 86, 96), mouth='neutral')
    F = 'front'
    p.fill('body', suit, 'wool')
    for j in range(0, 6):
        for i in (3, 4):
            p.px('body', F, i, j, lit(shirt, -j * 2))
    for j in range(1, 8):
        p.px('body', F, 3, j, lit(tie, 6 - j)); p.px('body', F, 4, j, lit(tie, -j))
    for j in range(0, 12):
        p.adj('body', F, 2, j, 10 if j < 6 else -4); p.adj('body', F, 5, j, 6 if j < 6 else -8)   # lapels, then the buttoned front
    for j in (7, 9):
        p.px('body', F, 4, j, lit(suit, -30))                                       # buttons
    p.adj('body', F, 6, 3, -10); p.px('body', F, 6, 2, (240, 240, 236))             # pocket square
    for part in ('rarm', 'larm'):
        p.fill(part, suit, 'wool')
        draw_hands(p, part, skin, cuff=lit(shirt, -4), cuff_row=9)
    # Clipboard against the left arm: brown board, white sheet, a steel clip.
    for j in range(3, 10):
        for i in range(0, 4):
            p.px('larm', 'front', i, j, (150, 108, 66) if i in (0, 3) or j in (3, 9) else (238, 236, 228))
    p.px('larm', 'front', 1, 3, (200, 204, 210)); p.px('larm', 'front', 2, 3, (170, 174, 182))
    for j in (5, 6, 7):
        p.px('larm', 'front', 1, j, (120, 124, 136)); p.px('larm', 'front', 2, j, (150, 154, 166))
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, lit(suit, -4))
        draw_shoes(p, part, (24, 22, 22))
    p.save('entity/auditor.png')


def goop_residue():
    """What escaped goop leaves on the floor: thin, wet splotches with a glossy rim and a vein or two, the floor showing
    through between them."""
    t = Tex(seed=1890)
    rng = random.Random(1891)
    blobs = [(4.5, 5.0, 3.6), (11.0, 4.0, 2.8), (9.0, 11.0, 4.0), (3.0, 12.5, 2.2), (13.5, 12.5, 1.6)]
    for y in range(16):
        for x in range(16):
            best = min(math.hypot(x + 0.5 - a, y + 0.5 - b) - r for a, b, r in blobs)
            if best < 0:
                rim = best > -0.9
                c = lit(GOOP, (10 if rim else -2) + rng.choice((0, 0, -3, 2)))
                if not rim and (x * 3 + y * 5) % 11 == 0:
                    c = mix(c, VEIN, 0.5)
                t.set(x, y, c, 235 if rim else 215)
    for (x, y) in ((3, 4), (10, 10), (11, 3)):
        t.set(x, y, (255, 255, 252))
    t.save('block/goop_residue.png')


def interoffice_package():
    """A brown interoffice envelope tied with red string, a company-blue routing label and a 'DELIVER BY' stamp."""
    t = Tex(seed=1895)
    paper = (196, 160, 112)
    for y in range(3, 14):
        for x in range(1, 15):
            t.set(x, y, lit(paper, 8 - (y - 3) * 2 + t.rng.choice((0, 0, -3, 2))))
    for x in range(1, 15):
        t.set(x, 3, lit(paper, 20))
    for x in range(2, 14):                                                     # flap shadow
        t.set(x, 4 + abs(x - 7) // 3, lit(paper, -16))
    for y in range(3, 14):
        t.set(8, y, (190, 40, 40))                                             # string
    for (x, y) in ((7, 7), (9, 7), (8, 8)):
        t.set(x, y, (150, 30, 30))
    for x in range(2, 7):
        for y in range(9, 12):
            t.set(x, y, (246, 246, 240))
    for x in range(2, 7):
        t.set(x, 9, lit(COMPANY, 0))
    t.set(3, 11, (90, 90, 96)); t.set(4, 11, (90, 90, 96)); t.set(5, 10, (90, 90, 96))
    for x in range(10, 14):
        t.set(x, 11, (170, 40, 50)); t.set(x, 12, (200, 70, 70))              # due-date stamp
    t.outline()
    t.save('item/interoffice_package.png')


# -- round 18: coworkers, the Staff Directory, the company mug
COWORKER_LOOKS = [
    # skin, hair, hair style, iris, eyes, mouth, outfit, main colour, second colour, trousers, extra
    ((222, 178, 142), (150, 146, 140), 'receding', (90, 110, 130), 'glasses', 'neutral', 'shortsleeve', (240, 240, 236), (120, 76, 40), (176, 156, 116), None),
    ((236, 198, 170), (120, 70, 40), 'long', (70, 110, 80), 'normal', 'smile', 'cardigan', (150, 104, 140), (238, 228, 206), (70, 70, 80), None),
    ((176, 126, 92), (40, 30, 26), 'curly', (60, 44, 30), 'normal', 'neutral', 'vest', (86, 120, 84), (180, 204, 226), (84, 76, 66), (110, 40, 36)),
    ((240, 204, 178), (210, 176, 110), 'short', (80, 120, 160), 'normal', 'smile', 'blazer', (40, 52, 86), (244, 244, 240), (64, 66, 72), None),
    ((120, 82, 58), (28, 24, 22), 'long', (50, 36, 28), 'normal', 'smile', 'sweater', (206, 160, 60), None, (48, 46, 54), None),
    ((214, 168, 130), (66, 46, 34), 'slick', (70, 90, 120), 'normal', 'thin', 'polo', (128, 36, 48), None, (170, 150, 112), None),
    ((198, 150, 116), (96, 70, 52), 'short', (80, 70, 50), 'normal', 'neutral', 'suspenders', (232, 230, 220), (40, 40, 44), (92, 82, 70), (120, 24, 30)),
    ((150, 104, 76), (22, 18, 18), 'curly', (46, 34, 26), 'glasses', 'smile', 'blouse', (60, 150, 150), (230, 230, 226), (54, 56, 64), None),
]


def _returned_eyes(p, skin):
    """Back after the stalemate: the same face, but the eyes have gone pale, as if goop had settled in them."""
    F = 'front'
    for i in (1, 2, 5, 6):
        p.px('head', F, i, 4, (250, 250, 244) if i in (1, 6) else mix(GOOP, VEIN, 0.25))
    p.px('head', F, 2, 5, mix(lit(skin, -8), VEIN, 0.3)); p.px('head', F, 5, 5, mix(lit(skin, -8), VEIN, 0.3))
    p.px('head', F, 1, 6, mix(lit(skin, 4), GOOP, 0.6))                      # one pale tear track


def coworker_entity(n, returned=False):
    """The named staff who keep office hours at a tower: eight distinct office outfits, each with a returned version."""
    skin, hair, style, iris, eyes, mouth, outfit, main, second, trousers, extra = COWORKER_LOOKS[n]
    if returned:
        skin = mix(skin, GOOP, 0.14)
    p = Person(1960 + n)
    draw_head(p, skin, hair, style, eyes=eyes, iris=iris, mouth='thin' if returned else mouth,
              mustache=(lit(hair, -10) if outfit == 'suspenders' else None))
    if returned:
        _returned_eyes(p, skin)
    F = 'front'
    if outfit == 'blazer':
        draw_suit_body(p, main, second, tie=None, badge=(226, 190, 80))
        for part in ('rarm', 'larm'):
            draw_suit_arm(p, part, main, skin, second)
    else:
        base = second if outfit in ('vest', 'cardigan') else main
        mat = 'wool' if outfit in ('sweater', 'cardigan', 'vest') else 'cotton'
        p.fill('body', base, 'cotton')
        if outfit == 'shortsleeve':
            p.px('body', F, 2, 0, lit(main, 14)); p.px('body', F, 5, 0, lit(main, 14))
            for j in range(1, 8):
                p.px('body', F, 3, j, lit(second, 4 - j)); p.px('body', F, 4, j, lit(second, -8 - j))
            p.px('body', F, 6, 2, (40, 60, 150)); p.px('body', F, 6, 3, lit(main, -14))   # pocket protector, pen
            p.px('body', F, 1, 2, (200, 40, 40))
        elif outfit == 'cardigan':
            for j in range(12):
                for i in (0, 1, 2, 5, 6, 7):
                    p.px('body', F, i, j, lit(main, (6 if i in (2, 5) else 0) - j + grain('wool', i, j, p.rng)))
            for j in (3, 6, 9):
                p.px('body', F, 2, j, lit(main, 30))                                         # buttons
            p.px('body', F, 3, 0, lit(second, -6)); p.px('body', F, 4, 0, lit(second, -6))
            for f in ('back', 'left', 'right'):
                p.vol('body', f, main, 'wool')
        elif outfit == 'vest':
            for j in range(1, 9):
                for i in range(8):
                    if (i <= 2 or i >= 5) or j >= 4:
                        argyle = 10 if (i + j) % 4 == 0 or (i - j) % 4 == 0 else 0
                        p.px('body', F, i, j, lit(main, argyle - j + grain('wool', i, j, p.rng)))
            for j in range(1, 8):
                p.px('body', F, 3, j, lit(extra, 4 - j)); p.px('body', F, 4, j, lit(extra, -6 - j))
            for f in ('back', 'left', 'right'):
                p.vol('body', f, main, 'wool', rows=(1, 8))
        elif outfit == 'sweater':
            for f in SIDES:
                p.vol('body', f, main, 'wool')
            for i in range(8):
                p.px('body', F, i, 0, lit(main, 10)); p.px('body', 'back', i, 0, lit(main, 10))      # roll neck
            for j in range(2, 12, 2):
                for i in range(8):
                    p.adj('body', F, i, j, -4)                                                        # ribbing
        elif outfit == 'polo':
            p.px('body', F, 2, 0, lit(main, 18)); p.px('body', F, 5, 0, lit(main, 18))
            p.px('body', F, 3, 0, skin); p.px('body', F, 4, 0, lit(skin, -10))
            p.px('body', F, 3, 1, lit(main, -20)); p.px('body', F, 3, 2, lit(main, -20))
            p.px('body', F, 5, 2, COMPANY); p.px('body', F, 6, 2, lit(COMPANY, -20))             # company logo
        elif outfit == 'suspenders':
            for j in range(12):
                p.px('body', F, 1, j, lit(second, 6 - j)); p.px('body', F, 6, j, lit(second, -j))
                p.px('body', 'back', 3, j, lit(second, -j)); p.px('body', 'back', 4, j, lit(second, -j))
            p.px('body', F, 3, 0, extra); p.px('body', F, 4, 0, lit(extra, -14))               # bow tie
            p.px('body', F, 2, 0, lit(extra, 8)); p.px('body', F, 5, 0, lit(extra, -6))
        elif outfit == 'blouse':
            for j in range(0, 3):
                p.px('body', F, 3, j, lit(skin, -6 - 4 * j)); p.px('body', F, 4, j, lit(skin, -12 - 4 * j))
            p.px('body', F, 2, 0, lit(main, 20)); p.px('body', F, 5, 0, lit(main, 20))
            strap = (200, 60, 60)
            for i, j in ((1, 0), (1, 1), (2, 2), (6, 0), (6, 1), (5, 2)):
                p.px('body', F, i, j, lit(strap, -2 * j))
            p.px('body', F, 4, 4, (246, 246, 242)); p.px('body', F, 5, 4, (150, 120, 100)); p.px('body', F, 4, 3, (226, 190, 80))
        for i, j in ((2, 8), (5, 8), (6, 7), (1, 5)):
            p.adj('body', F, i, j, -8)
        p.row('body', 9, c=(44, 32, 26))
        p.fill('body', trousers, 'wool', rows=(10, 11), ends=False)
        sleeve = main if outfit in ('sweater', 'cardigan', 'polo', 'blouse', 'shortsleeve', 'suspenders') else second
        for part in ('rarm', 'larm'):
            if outfit in ('shortsleeve', 'polo'):
                p.fill(part, sleeve, 'cotton', rows=(0, 3))
                p.row(part, 3, d=-14)
                p.fill(part, skin, 'skin', rows=(4, 11), ends=False)
                draw_hands(p, part, skin, cuff_row=9, watch=(196, 196, 204) if part == 'larm' else None)
                p.fill(part, skin, 'skin', rows=(4, 8), ends=False)
            else:
                p.fill(part, sleeve, 'wool' if outfit in ('sweater', 'cardigan') else 'cotton')
                p.adj(part, 'front', 1, 6, -8); p.adj(part, 'front', 2, 5, -6)
                draw_hands(p, part, skin, cuff=lit(sleeve, -8), cuff_row=9)
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, trousers)
        draw_shoes(p, part, (52, 38, 30) if n % 2 else (30, 28, 30))
    p.save('entity/coworker_%d%s.png' % (n, '_returned' if returned else ''))


DIRECTORY_FELT = (34, 34, 38)


def staff_directory(struck):
    """The lobby letter board: black felt in an oak frame, a header strip, eight lines of little white letters, and a red
    marker line through whoever has stopped coming in (the first {@code struck} of them, in a jumbled order)."""
    t = Tex(seed=1970)
    oak = (150, 108, 64)
    for y in range(1, 15):
        for x in range(1, 15):
            edge = x in (1, 14) or y in (1, 14)
            if edge:
                t.set(x, y, lit(oak, (10 if (x == 1 or y == 1) else -16) + t.rng.choice((0, 0, -4, 3))))
            else:
                t.set(x, y, lit(DIRECTORY_FELT, t.rng.choice((0, 0, -3, 2, 4))))
    for x in range(3, 13):
        t.set(x, 2, lit(COMPANY, 4 if x % 3 else -10))                       # header strip
    order = [3, 0, 6, 1, 5, 2, 7, 4]
    gone = set(order[:struck])
    lrng = random.Random(1971)
    for line in range(8):
        col, row = line % 2, line // 2
        x0, yy = (3 if col == 0 else 9), 5 + row * 2
        length = lrng.randint(3, 4)
        for x in range(x0, x0 + length):
            if lrng.random() < 0.85 or x == x0:
                t.set(x, yy, (226, 226, 220) if line not in gone else (130, 130, 126))
        if line in gone:
            for x in range(x0 - 1, x0 + length + 1):
                t.set(x, yy, (206, 44, 44) if x % 3 else (172, 28, 32))
    for x in range(3, 13):
        if x % 2:
            t.set(x, 12, (90, 90, 96))                                         # the small print
    t.save('block/staff_directory_%d.png' % struck)


def company_mug():
    """A company mug, block texture: blue glaze with a white band and the logo on the sides (u 0-7), and the rim with
    cold coffee in it on top (u 8-15)."""
    t = Tex(seed=1975)
    for y in range(16):
        for x in range(8):
            v = 10 - abs(x - 3) * 4 - y // 3
            c = COMPANY if not (6 <= y <= 8) else (240, 240, 236)
            t.set(x, y, lit(c, v + t.rng.choice((0, 0, -3, 3))))
    t.set(3, 7, COMPANY_DARK); t.set(4, 7, COMPANY_DARK)
    for y in range(16):
        for x in range(8, 16):
            r = max(abs(x - 11.5), abs(y - 7.5))
            if r > 3.5:
                t.set(x, y, lit(COMPANY, 8))
            elif r > 2.5:
                t.set(x, y, lit(COMPANY, 26))
            else:
                t.set(x, y, lit((70, 44, 28), t.rng.choice((0, -4, 4))))
    t.set(10, 6, (120, 90, 66))
    t.save('block/company_mug.png')


def company_mug_item():
    """A company mug, as an item: blue mug with a white band, a handle on the right, a wisp of steam long gone."""
    t = Tex(seed=1976)
    for y in range(4, 15):
        for x in range(3, 11):
            v = 16 - abs(x - 5) * 5 - (y - 4) * 2
            c = (240, 240, 236) if 8 <= y <= 9 else COMPANY
            t.set(x, y, lit(c, v))
    for x in range(3, 11):
        t.set(x, 4, lit(COMPANY, 30)); t.set(x, 14, lit(COMPANY, -40))
    for x in range(4, 10):
        t.set(x, 5, (70, 44, 28))
    for y in range(6, 12):
        t.set(12, y, lit(COMPANY, -10))
    t.set(11, 6, lit(COMPANY, -4)); t.set(11, 11, lit(COMPANY, -20))
    t.set(6, 8, COMPANY_DARK); t.set(7, 8, COMPANY_DARK)
    t.save('item/company_mug.png')


def coworkers_all():
    for n in range(len(COWORKER_LOOKS)):
        coworker_entity(n)
        coworker_entity(n, returned=True)
    for k in range(7):
        staff_directory(k)
    staff_directory_frame()
    company_mug()
    company_mug_item()


def round18():
    for f in (goop_cow, goop_pig, goop_sheep, goop_chicken, goop_drifter, goop_nest_side, goop_nest_top, goop_specimen,
              auditor_entity, goop_residue, interoffice_package, coworkers_all):
        f()


# ------------------------------------------------------------------ round 19: company posters (paintings)
# 5x7 capitals for poster lettering. Posters are 32 pixels a block so the lettering reads from across a village square.
POSTER_FONT = {
    'A': [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    'B': ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    'C': [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    'D': ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    'E': ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    'F': ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    'G': [".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####"],
    'H': ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    'I': [".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."],
    'J': ["..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."],
    'K': ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    'L': ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    'M': ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
    'N': ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    'O': [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    'P': ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    'R': ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    'S': [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    'T': ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    'U': ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    'V': ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    'W': ["#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#"],
    'Y': ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    '!': ["..#..", "..#..", "..#..", "..#..", "..#..", ".....", "..#.."],
    '.': [".....", ".....", ".....", ".....", ".....", ".....", "..#.."],
    ' ': [".....", ".....", ".....", ".....", ".....", ".....", "....."],
}

# 3x5 capitals for the small print.
POSTER_SMALL = {
    'A': [".#.", "#.#", "###", "#.#", "#.#"], 'C': [".##", "#..", "#..", "#..", ".##"],
    'D': ["##.", "#.#", "#.#", "#.#", "##."], 'E': ["###", "#..", "##.", "#..", "###"],
    'G': [".##", "#..", "#.#", "#.#", ".##"], 'I': ["###", ".#.", ".#.", ".#.", "###"],
    'L': ["#..", "#..", "#..", "#..", "###"], 'M': ["#.#", "###", "#.#", "#.#", "#.#"],
    'N': ["##.", "#.#", "#.#", "#.#", "#.#"], 'O': [".#.", "#.#", "#.#", "#.#", ".#."],
    'P': ["##.", "#.#", "##.", "#..", "#.."], 'R': ["##.", "#.#", "##.", "#.#", "#.#"],
    'S': [".##", "#..", ".#.", "..#", "##."], 'T': ["###", ".#.", ".#.", ".#.", ".#."],
    'U': ["#.#", "#.#", "#.#", "#.#", "###"], 'W': ["#.#", "#.#", "#.#", "###", "#.#"],
    'Y': ["#.#", "#.#", ".#.", ".#.", ".#."], '!': [".#.", ".#.", ".#.", "...", ".#."],
    ' ': ["...", "...", "...", "...", "..."],
}

POSTER_PAPER = (234, 226, 202)
POSTER_RED = (196, 70, 52)
POSTER_INK = (34, 52, 78)
POSTER_SUN = (244, 196, 70)


def poster_text_width(text, scale=1):
    return (len(text) * 6 - 1) * scale


def poster_text(t, x, y, text, c, scale=1, shadow=None):
    """Lettering, with an optional one-pixel drop shadow like a two-colour print run slightly off register."""
    for layer in ((shadow, 1), (c, 0)) if shadow else ((c, 0),):
        col, off = layer
        cx = x
        for ch in text:
            glyph = POSTER_FONT[ch]
            for gy, row in enumerate(glyph):
                for gx, bit in enumerate(row):
                    if bit == '#':
                        for sy in range(scale):
                            for sx in range(scale):
                                t.set(cx + gx * scale + sx + off, y + gy * scale + sy + off, col)
            cx += 6 * scale


def poster_centered(t, y, text, c, scale=1, shadow=None, x0=0, x1=None):
    x1 = t.w if x1 is None else x1
    poster_text(t, x0 + (x1 - x0 - poster_text_width(text, scale)) // 2, y, text, c, scale, shadow)


def poster_small(t, y, text, c):
    """Small print, centred."""
    x = (t.w - (len(text) * 4 - 1)) // 2
    for ch in text:
        for gy, row in enumerate(POSTER_SMALL[ch]):
            for gx, bit in enumerate(row):
                if bit == '#':
                    t.set(x + gx, y + gy, c)
        x += 4


def poster_paper(w, h, seed):
    """Printed paper: warm, a little mottled, darker toward the edges, with a blue frame line and four tape corners."""
    t = Tex(w, h, seed)
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y)
            d = -10 if edge == 0 else (-5 if edge == 1 else 0)
            t.set(x, y, lit(POSTER_PAPER, d + t.rng.randint(-4, 4)))
    for x in range(2, w - 2):
        t.set(x, 2, COMPANY_DARK)
        t.set(x, h - 3, COMPANY_DARK)
    for y in range(2, h - 2):
        t.set(2, y, COMPANY_DARK)
        t.set(w - 3, y, COMPANY_DARK)
    return t


def poster_tape(t):
    for (cx, cy) in ((0, 0), (t.w - 4, 0), (0, t.h - 4), (t.w - 4, t.h - 4)):
        for y in range(cy, cy + 4):
            for x in range(cx, cx + 4):
                t.blend(x, y, (250, 246, 228), 0.75)


def poster_band(t, y0, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(3, t.w - 3):
            t.set(x, y, lit(c, t.rng.randint(-3, 3)))
    for x in range(3, t.w - 3):
        t.adjust(x, y0, 18)
        t.adjust(x, y1, -22)


def poster_rays(t, cx, cy, x0, y0, x1, y1, c, n=14):
    """Sunburst wedges behind the subject, alternating paper and a soft tint."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            a = math.atan2(y - cy, x - cx)
            if int((a + math.pi) / (2 * math.pi) * n * 2) % 2 == 0:
                t.blend(x, y, c, 0.32)


def poster_disc(t, cx, cy, r, c, shade=True):
    for y in range(int(cy - r) - 1, int(cy + r) + 2):
        for x in range(int(cx - r) - 1, int(cx + r) + 2):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d <= r:
                k = 0
                if shade:
                    k = int(16 * (-(x - cx) - (y - cy)) / max(1, r))   # light from the top left
                t.set(x, y, lit(c, k))


def poster_smile_face(t, cx, cy, r, skin, eye=POSTER_INK):
    poster_disc(t, cx, cy, r, skin)
    ex = max(2, r // 3)
    for sx in (-ex, ex):
        t.rect(int(cx + sx) - 1, int(cy - r * 0.25) - 1, int(cx + sx), int(cy - r * 0.25) + 1, eye)
    # the smile: corners one pixel up
    half = max(2, int(r * 0.45))
    base = int(cy + r * 0.35)
    for i in range(-half, half + 1):
        t.set(int(cx) + i, base + (0 if abs(i) == half else 1), eye)


def poster_we_want_you():
    w, h = 64, 96
    t = poster_paper(w, h, 1901)
    poster_band(t, 4, 30, POSTER_RED)
    poster_centered(t, 7, "WE WANT", GOOP, 1, shadow=lit(POSTER_RED, -50))
    poster_centered(t, 16, "YOU!", GOOP, 2, shadow=lit(POSTER_RED, -50))
    poster_rays(t, 32, 58, 3, 31, w - 4, 78, COMPANY)
    # an office worker, head and shoulders: white shirt, company-blue tie and lanyard, pointing right at you
    suit = (58, 64, 78)
    for y in range(62, 79):
        half = 10 + (y - 62) // 2
        for x in range(32 - half, 32 + half + 1):
            t.set(x, y, lit(suit, -((x - 32) * 2) // 3 + t.rng.randint(-2, 2)))
    for y in range(62, 79):
        for x in range(28, 37):
            if abs(x - 32) <= 2 + (y - 62) // 4:
                t.set(x, y, lit(GOOP, -abs(x - 32) * 3))
    for y in range(63, 78):
        tw = 1 if y < 66 else 2
        for x in range(32 - tw, 32 + tw + 1):
            t.set(x, y, lit(COMPANY, -abs(x - 32) * 8))
    t.rect(26, 64, 26, 74, COMPANY_DARK)        # lanyard
    t.rect(25, 74, 28, 77, GOOP)                # badge
    t.set(26, 75, COMPANY)
    skin = (232, 190, 152)
    poster_smile_face(t, 32, 51, 10, skin)
    for x in range(23, 42):                       # neat side-parted hair
        for y in range(40, 45 + (1 if x < 30 else 0)):
            if math.hypot(x + 0.5 - 32, y + 0.5 - 51) <= 10.5:
                t.set(x, y, lit((92, 62, 40), t.rng.randint(-6, 6)))
    # the pointing hand, foreshortened toward the viewer
    poster_disc(t, 46, 66, 5, skin)
    poster_disc(t, 46, 63, 2.2, lit(skin, 14))
    t.set(46, 63, lit(skin, -30))
    t.rect(38, 66, 42, 70, suit)                   # cuff and sleeve
    t.rect(41, 65, 42, 69, GOOP)
    poster_small(t, 81, "APPLY AT ANY", POSTER_INK)
    poster_small(t, 87, "COMPANY TOWER", COMPANY_DARK)
    poster_tape(t)
    t.save('painting/we_want_you.png')


def poster_goop_is_good():
    w, h = 64, 64
    t = poster_paper(w, h, 1902)
    for y in range(3, h - 3):
        for x in range(3, w - 3):
            t.set(x, y, lit(mix(COMPANY, (150, 210, 240), (y - 3) / (h - 6)), t.rng.randint(-3, 3)))
    poster_rays(t, 32, 34, 3, 3, w - 4, h - 4, GOOP, 18)
    poster_centered(t, 6, "GOOP IS", GOOP, 1, shadow=COMPANY_DARK)
    # a bowl heaped with Company Goop
    for y in range(40, 50):
        half = 15 - (y - 40) * 1.1
        for x in range(int(32 - half), int(32 + half) + 1):
            t.set(x, y, lit(POSTER_RED, -((x - 32)) - (y - 40) * 2))
    for x in range(16, 49):
        t.set(x, 40, lit(POSTER_RED, 30))
    for y in range(26, 41):
        for x in range(17, 48):
            dy = (y - 40) / 14.0
            dx = (x - 32) / 15.0
            if dx * dx + dy * dy <= 1.0:
                t.set(x, y, lit(GOOP, int(14 - (x - 24) * 0.9 - (y - 26) * 0.8) + t.rng.randint(-2, 2)))
    for (sx, sy) in ((12, 22), (51, 20), (47, 33), (14, 36)):
        for d in range(-2, 3):
            t.set(sx + d, sy, POSTER_SUN)
            t.set(sx, sy + d, POSTER_SUN)
    poster_centered(t, 52, "GOOD!", GOOP, 1, shadow=COMPANY_DARK)
    poster_tape(t)
    t.save('painting/goop_is_good.png')


def poster_happy_village():
    w, h = 96, 64
    t = poster_paper(w, h, 1903)
    sky_bottom = 30
    for y in range(3, sky_bottom):
        for x in range(3, w - 3):
            t.set(x, y, lit(mix((150, 205, 236), POSTER_PAPER, (y - 3) / (sky_bottom - 3)), t.rng.randint(-2, 2)))
    poster_rays(t, 76, 11, 50, 3, w - 4, sky_bottom - 1, POSTER_SUN, 16)
    poster_disc(t, 76, 11, 5, POSTER_SUN, shade=False)
    # the white tower on the hill
    for y in range(6, sky_bottom):
        for x in range(58, 69):
            c = GOOP if (y - 6) % 4 else (176, 196, 210)
            if x in (58, 68):
                c = lit(c, -18)
            t.set(x, y, c)
    for y in range(8, sky_bottom - 4, 4):
        for x in range(60, 67, 2):
            t.set(x, y + 1, COMPANY)
    for y in range(sky_bottom - 4, sky_bottom):
        for x in range(3, w - 3):
            t.set(x, y, lit((112, 168, 84), t.rng.randint(-5, 5)))
    # a cheerful villager: long face, big nose, green robe
    robe = (66, 120, 64)
    for y in range(22, sky_bottom):
        for x in range(13, 33):
            t.set(x, y, lit(robe, -(x - 13) + t.rng.randint(-2, 2)))
    skin = (196, 150, 118)
    t.rect(16, 5, 29, 22, skin)
    for y in range(5, 23):
        t.adjust(16, y, 16)
        t.adjust(29, y, -18)
    t.rect(16, 5, 29, 6, (92, 70, 54))            # brow line
    t.rect(18, 9, 20, 10, GOOP)
    t.set(19, 9, (60, 120, 70))
    t.rect(25, 9, 27, 10, GOOP)
    t.set(26, 9, (60, 120, 70))
    t.rect(21, 10, 24, 18, lit(skin, -14))        # the nose
    t.rect(21, 10, 21, 18, lit(skin, 8))
    for x in range(18, 28):                        # smile under the nose
        t.set(x, 20 + (1 if 19 < x < 26 else 0), lit(skin, -60))
    poster_band(t, sky_bottom + 1, h - 4, COMPANY_DARK)
    poster_centered(t, sky_bottom + 3, "A HAPPY VILLAGE", GOOP)
    poster_centered(t, sky_bottom + 12, "IS A PRODUCTIVE", GOOP)
    poster_centered(t, sky_bottom + 21, "VILLAGE", POSTER_SUN)
    poster_tape(t)
    t.save('painting/happy_village.png')


def poster_friendly_guards():
    w, h = 64, 64
    t = poster_paper(w, h, 1904)
    poster_rays(t, 32, 30, 3, 3, w - 4, 46, COMPANY)
    navy = (40, 50, 76)
    # a guard in uniform and cap, waving
    for y in range(32, 45):
        half = 9 + (y - 32) // 2
        for x in range(32 - half, 32 + half + 1):
            t.set(x, y, lit(navy, -((x - 32)) // 2 + t.rng.randint(-2, 2)))
    t.rect(30, 33, 34, 44, lit(navy, 18))
    t.rect(27, 36, 29, 38, POSTER_SUN)           # badge
    skin = (226, 184, 146)
    poster_smile_face(t, 32, 24, 8, skin)
    t.rect(23, 14, 41, 18, navy)                  # cap
    t.rect(21, 18, 43, 19, lit(navy, -20))        # brim
    t.rect(30, 15, 34, 17, POSTER_SUN)
    t.rect(44, 22, 46, 34, navy)                  # raised arm
    poster_disc(t, 45, 19, 3.2, skin)             # waving hand
    for dx in (-3, 3):
        t.set(45 + dx, 15, lit(POSTER_INK, 60))
        t.set(45 + dx + (1 if dx > 0 else -1), 14, lit(POSTER_INK, 60))
    poster_small(t, 47, "GUARDS ARE", POSTER_INK)
    poster_centered(t, 53, "FRIENDS", POSTER_RED)
    poster_tape(t)
    t.save('painting/friendly_guards.png')


def poster_now_hiring():
    w, h = 64, 32
    t = poster_paper(w, h, 1905)
    poster_band(t, 3, h - 4, COMPANY)
    # a keycard on its lanyard
    t.rect(5, 10, 20, 23, GOOP)
    for y in range(10, 24):
        t.adjust(5, y, 14)
        t.adjust(20, y, -20)
    t.rect(5, 10, 20, 12, COMPANY_DARK)
    t.rect(7, 15, 10, 21, lit(COMPANY, 10))       # photo
    t.rect(12, 15, 18, 15, POSTER_INK)
    t.rect(12, 17, 17, 17, POSTER_INK)
    t.rect(12, 19, 15, 19, POSTER_INK)
    t.rect(12, 5, 13, 10, COMPANY_DARK)
    poster_centered(t, 7, "NOW", GOOP, 1, shadow=COMPANY_DARK, x0=22, x1=60)
    poster_centered(t, 17, "HIRING", GOOP, 1, shadow=COMPANY_DARK, x0=22, x1=60)
    poster_tape(t)
    t.save('painting/now_hiring.png')


def poster_smile():
    w, h = 32, 64
    t = poster_paper(w, h, 1906)
    poster_rays(t, 16, 24, 3, 3, w - 4, 46, POSTER_SUN, 12)
    poster_disc(t, 16, 24, 11, POSTER_SUN)
    for y in range(13, 36):
        for x in range(5, 28):
            if abs(math.hypot(x + 0.5 - 16, y + 0.5 - 24) - 11) < 0.7:
                t.set(x, y, lit(POSTER_SUN, -60))
    t.rect(11, 19, 12, 22, POSTER_INK)
    t.rect(20, 19, 21, 22, POSTER_INK)
    for i in range(-5, 6):
        t.set(16 + i, 27 + (0 if abs(i) == 5 else (1 if abs(i) == 4 else 2)), POSTER_INK)
    poster_band(t, 44, 56, COMPANY_DARK)
    poster_small(t, 48, "SMILE!", GOOP)
    poster_tape(t)
    t.save('painting/smile.png')


# ------------------------------------------------------------------ round 19: goopified monsters
# Vanilla model layouts (texOffs u, v and box w, h, d) for the monsters the goop gets back up. The renderers use the
# vanilla models, so these must match them exactly. Part names avoid 'leg', which goop_coat treats as an animal's hoof.
GOOPIFIED_ZOMBIE_BOXES = [('head', 0, 0, 8, 8, 8), ('body', 16, 16, 8, 12, 4), ('rarm', 40, 16, 4, 12, 4),
                          ('larm', 32, 48, 4, 12, 4), ('rshin', 0, 16, 4, 12, 4), ('lshin', 16, 48, 4, 12, 4)]
GOOPIFIED_SKELETON_BOXES = [('head', 0, 0, 8, 8, 8), ('body', 16, 16, 8, 12, 4), ('arm', 40, 16, 2, 12, 2),
                            ('shin', 0, 16, 2, 12, 2)]
GOOPIFIED_SPIDER_BOXES = [('head', 32, 4, 8, 8, 8), ('neck', 0, 0, 6, 6, 6), ('abdomen', 0, 12, 10, 8, 12),
                          ('limb', 18, 0, 16, 2, 2)]
GOOPIFIED_CREEPER_BOXES = [('head', 0, 0, 8, 8, 8), ('body', 16, 16, 8, 12, 4), ('foot', 0, 16, 4, 6, 4)]
GOOPIFIED_ENDERMAN_BOXES = [('head', 0, 0, 8, 8, 8), ('jaw', 0, 16, 8, 8, 8), ('body', 32, 16, 8, 12, 4),
                            ('limb', 56, 0, 2, 30, 2)]
EYE_GLOW = (130, 178, 236)
EYE_DIM = (44, 70, 108)


def _face(t, u, v, d, pts, colour):
    """Sets pixels on a box's front face: (u + d, v + d) is its top-left corner."""
    for (i, j) in pts:
        t.set(u + d + i, v + d + j, colour)


def _goopified_eyes(name, size, u, v, d, bright, dim=()):
    """The eyes layer: black (invisible) everywhere except a faint blue light far back in the sockets."""
    t = Tex(*size)
    _face(t, u, v, d, bright, EYE_GLOW)
    _face(t, u, v, d, dim, EYE_DIM)
    t.save('entity/%s.png' % name)


def goopified_zombie():
    skin, shirt, trousers = (86, 128, 72), (48, 140, 142), (60, 56, 132)

    def extra(t, rng):
        _face(t, 0, 0, 8, [(1, 3), (2, 3), (5, 3), (6, 3)], (52, 52, 60))
        _face(t, 0, 0, 8, [(1, 4), (2, 4), (5, 4), (6, 4)], SOCKET)
        _face(t, 0, 0, 8, [(1, 5), (6, 5)], lit(GOOP, -40))                    # goop running out of the eyes
        _face(t, 0, 0, 8, [(1, 6), (6, 6)], lit(GOOP, -20))
        _face(t, 0, 0, 8, [(2, 6), (5, 6)], lit(skin, -30))
        _face(t, 0, 0, 8, [(3, 6), (4, 6)], (44, 50, 40))                      # a slack mouth
        for (u, v) in ((0, 16), (16, 48)):                                    # shoes under the goop
            for x in range(u, u + 16):
                for y in (v + 14, v + 15):
                    if t.opaque(x, y) and rng.random() < 0.7:
                        t.set(x, y, lit((70, 68, 72), rng.choice((0, -4, 3))))
    goop_coat('goopified_zombie', GOOPIFIED_ZOMBIE_BOXES, skin, 1901, cover=0.62, holes_n=110, extra=extra, size=(64, 64),
              parts_under={'body': shirt, 'rshin': trousers, 'lshin': trousers})
    _goopified_eyes('goopified_zombie_eyes', (64, 64), 0, 0, 8, [(2, 4), (5, 4)], [(1, 4), (6, 4)])


def goopified_skeleton():
    bone, gap = (178, 172, 152), (52, 50, 48)

    def ribs(x, y):
        return bone if y % 2 == 0 or x in (19, 23, 24) else gap              # ribs either side of the spine

    def extra(t, rng):
        _face(t, 0, 0, 8, [(1, 3), (2, 3), (5, 3), (6, 3), (1, 4), (2, 4), (5, 4), (6, 4)], SOCKET)
        _face(t, 0, 0, 8, [(3, 5), (4, 5)], (60, 58, 56))                      # the nose
        _face(t, 0, 0, 8, [(2, 6), (4, 6)], lit(bone, 6))                      # teeth
        _face(t, 0, 0, 8, [(3, 6), (5, 6)], (70, 66, 60))
    goop_coat('goopified_skeleton', GOOPIFIED_SKELETON_BOXES, bone, 1911, cover=0.6, holes_n=60, extra=extra,
              parts_under={'body': ribs, 'head': lit(bone, 8)})
    _goopified_eyes('goopified_skeleton_eyes', (64, 32), 0, 0, 8, [(2, 4), (5, 4)], [(1, 3), (6, 3)])


def goopified_spider():
    shell, mark = (58, 48, 44), (96, 40, 36)

    def body(x, y):
        return mark if (x + y) % 7 == 0 else shell

    eyes_big = [(2, 3), (5, 3)]
    eyes_small = [(1, 4), (3, 4), (4, 4), (6, 4), (2, 5), (5, 5)]

    def extra(t, rng):
        _face(t, 32, 4, 8, eyes_big + eyes_small, SOCKET)
        _face(t, 32, 4, 8, [(3, 6), (4, 6)], (40, 34, 32))                     # fangs, gummed up
    goop_coat('goopified_spider', GOOPIFIED_SPIDER_BOXES, shell, 1921, cover=0.6, holes_n=60, extra=extra,
              parts_under={'abdomen': body})
    _goopified_eyes('goopified_spider_eyes', (64, 32), 32, 4, 8, eyes_big, eyes_small)


def goopified_creeper():
    greens = [(78, 156, 62), (96, 176, 76), (58, 128, 50), (110, 190, 92), (70, 142, 58)]

    def mottle(x, y):
        return greens[(x * 7 + y * 13 + (x * y) % 5) % len(greens)]

    def extra(t, rng):
        face = [(1, 2), (2, 2), (5, 2), (6, 2), (1, 3), (2, 3), (5, 3), (6, 3),
                (3, 4), (4, 4), (2, 5), (3, 5), (4, 5), (5, 5), (2, 6), (5, 6), (2, 7), (5, 7)]
        _face(t, 0, 0, 8, face, SOCKET)
        _face(t, 0, 0, 8, [(3, 6), (4, 6)], lit(GOOP, -24))                    # goop filling the mouth
    goop_coat('goopified_creeper', GOOPIFIED_CREEPER_BOXES, greens[0], 1931, cover=0.6, holes_n=60, extra=extra,
              parts_under={'head': mottle, 'body': mottle, 'foot': mottle})
    _goopified_eyes('goopified_creeper_eyes', (64, 32), 0, 0, 8, [(2, 3), (5, 3)], [(1, 3), (6, 3)])


def goopified_enderman():
    black = (24, 20, 30)

    def extra(t, rng):
        _face(t, 0, 0, 8, [(0, 4), (1, 4), (2, 4), (5, 4), (6, 4), (7, 4)], SOCKET)
    goop_coat('goopified_enderman', GOOPIFIED_ENDERMAN_BOXES, black, 1941, cover=0.6, holes_n=60, extra=extra)
    _goopified_eyes('goopified_enderman_eyes', (64, 32), 0, 0, 8, [(1, 4), (6, 4)], [(0, 4), (2, 4), (5, 4), (7, 4)])


def round19():
    for f in (poster_we_want_you, poster_goop_is_good, poster_happy_village, poster_friendly_guards, poster_now_hiring,
              poster_smile, goopified_zombie, goopified_skeleton, goopified_spider, goopified_creeper, goopified_enderman):
        f()


# ------------------------------------------------------------------ round 20: market job sites and jobs
WOOD = (166, 124, 78)
WOOD_DARK = (110, 78, 46)


def plank_panel(t, x0, y0, x1, y1, base=WOOD, rows=4):
    """Horizontal boards with a dark seam between each, lit from the top left."""
    shaded_panel(t, x0, y0, x1, y1, base, noise=4, grad=6, bevel=False)
    h = max(1, (y1 - y0 + 1) // rows)
    for y in range(y0 + h - 1, y1, h):
        t.rect(x0, y, x1, y, lit(base, -40))
        t.rect(x0, y + 1 if y + 1 <= y1 else y, x1, y + 1 if y + 1 <= y1 else y, lit(base, 12))
    for i, y in enumerate(range(y0, y1 + 1, h)):
        x = x0 + ((i * 5 + 3) % max(1, (x1 - x0)))
        t.set(x, y + h // 2 if y + h // 2 <= y1 else y, lit(base, -26))     # knots


def stripes(t, x0, y0, x1, y1, a, b, w=2):
    for x in range(x0, x1 + 1):
        c = a if ((x - x0) // w) % 2 == 0 else b
        for y in range(y0, y1 + 1):
            t.set(x, y, lit(c, -6 * (y - y0)))


def market_counter_front():
    t = Tex(seed=2001)
    plank_panel(t, 0, 4, 15, 15)
    stripes(t, 0, 0, 15, 3, (200, 50, 50), (240, 236, 226))        # awning edge
    t.rect(0, 3, 15, 3, lit((200, 50, 50), -50))
    shaded_panel(t, 3, 7, 12, 12, (60, 50, 40), noise=2, grad=4)    # the till window
    for x, c in ((4, (236, 214, 120)), (6, (120, 200, 90)), (8, (240, 240, 236)), (10, (210, 90, 60))):
        t.rect(x, 9, x + 1, 11, c)                                    # goods on show
        t.adjust(x, 9, 30)
    t.save('block/market_counter_front.png')


def market_counter_side():
    t = Tex(seed=2002)
    plank_panel(t, 0, 4, 15, 15)
    stripes(t, 0, 0, 15, 3, (200, 50, 50), (240, 236, 226))
    t.rect(0, 3, 15, 3, lit((200, 50, 50), -50))
    t.rect(0, 4, 0, 15, WOOD_DARK)
    t.rect(15, 4, 15, 15, WOOD_DARK)
    t.save('block/market_counter_side.png')


def market_counter_top():
    t = Tex(seed=2003)
    shaded_panel(t, 0, 0, 15, 15, (186, 146, 98), noise=3, grad=4)
    for y in (5, 10):
        t.rect(0, y, 15, y, lit((186, 146, 98), -30))
    t.rect(2, 2, 5, 3, (236, 214, 120))                               # a coin purse and a scale pan
    t.adjust(2, 2, 30)
    shaded_panel(t, 9, 11, 13, 14, (180, 180, 186), noise=2, grad=3)
    t.save('block/market_counter_top.png')


def produce_stand_front():
    t = Tex(seed=2004)
    plank_panel(t, 0, 0, 15, 15, base=(150, 112, 70))
    produce = [(210, 50, 40), (240, 150, 40), (120, 190, 70), (230, 210, 80)]
    for i, (x0, y0) in enumerate(((1, 1), (8, 1), (1, 8), (8, 8))):
        t.rect(x0, y0, x0 + 6, y0 + 6, (90, 64, 40))                  # crate
        t.rect(x0 + 1, y0 + 1, x0 + 5, y0 + 4, lit(produce[i], -20))
        for dx in range(0, 5, 2):
            t.set(x0 + 1 + dx, y0 + 1, lit(produce[i], 30))           # shiny tops of the fruit
        t.rect(x0, y0 + 5, x0 + 6, y0 + 6, lit((150, 112, 70), -20))  # crate slat
    t.save('block/produce_stand_front.png')


def produce_stand_side():
    t = Tex(seed=2005)
    plank_panel(t, 0, 0, 15, 15, base=(150, 112, 70))
    t.rect(0, 0, 0, 15, lit((150, 112, 70), -40))
    t.rect(15, 0, 15, 15, lit((150, 112, 70), -40))
    t.save('block/produce_stand_side.png')


def ledger_desk_front():
    t = Tex(seed=2007)
    plank_panel(t, 0, 0, 15, 15, base=(120, 84, 56))
    shaded_panel(t, 2, 3, 13, 7, (96, 66, 44), noise=2, grad=3)       # drawers
    shaded_panel(t, 2, 9, 13, 13, (96, 66, 44), noise=2, grad=3)
    for y in (5, 11):
        t.rect(7, y, 8, y, (220, 190, 110))                           # brass pulls
    t.save('block/ledger_desk_front.png')


def ledger_desk_side():
    t = Tex(seed=2008)
    plank_panel(t, 0, 0, 15, 15, base=(120, 84, 56))
    t.rect(0, 0, 15, 1, lit((120, 84, 56), 20))
    t.save('block/ledger_desk_side.png')


def ledger_desk_top():
    t = Tex(seed=2009)
    shaded_panel(t, 0, 0, 15, 15, (60, 90, 70), noise=2, grad=3)      # green leather top
    t.rect(0, 0, 15, 0, (120, 84, 56))
    t.rect(0, 15, 15, 15, (120, 84, 56))
    shaded_panel(t, 2, 3, 9, 12, (236, 230, 210), noise=2, grad=2, bevel=False)   # open ledger
    t.rect(5, 3, 6, 12, lit((236, 230, 210), -40))
    for y in range(5, 12, 2):
        t.rect(3, y, 4, y, (90, 90, 100))
        t.rect(7, y, 8, y, (90, 90, 100))
    t.rect(11, 4, 11, 10, (40, 40, 44))                               # quill
    t.rect(12, 3, 13, 5, (240, 240, 236))
    t.save('block/ledger_desk_top.png')


def villager_overlay(name, apron, accent, hat, hat_band=None, brim=True):
    """A job overlay for villagers and zombie villagers (64x64, the vanilla model layout): an apron on the robe front and
    a hat on the head layer. Everything else stays see-through so the villager's own clothes show."""
    t = Tex(64, 64, seed=sum(map(ord, name)))
    # Robe front (box at 0,38, 8x20x6): front face u 6..13, v 44..63. Apron from the waist down.
    t.rect(7, 47, 12, 62, apron)
    t.rect(7, 47, 12, 47, lit(apron, 26))
    t.rect(12, 48, 12, 62, lit(apron, -24))
    t.rect(9, 52, 10, 54, accent)                                     # pocket
    t.rect(6, 46, 13, 46, accent)                                     # apron strings at the waist
    # Body front (box at 16,20, 8x12x6): front face u 22..29, v 26..37. Apron bib.
    t.rect(24, 29, 27, 37, apron)
    t.rect(24, 29, 27, 29, lit(apron, 26))
    t.rect(23, 26, 23, 29, accent)
    t.rect(28, 26, 28, 29, accent)
    # Hat (head layer box at 32,0, 8x10x8): top u 40..47 v 0..7; sides v 8..17 (u 32..39 right, 40..47 front, 48..55 left, 56..63 back).
    t.rect(40, 0, 47, 7, hat)
    for u0 in (32, 40, 48, 56):
        t.rect(u0, 8, u0 + 7, 9, hat)
        t.rect(u0, 9, u0 + 7, 9, lit(hat, -30))
        if hat_band:
            t.rect(u0, 10, u0 + 7, 10, hat_band)
    t.noise(40, 0, 47, 7, 4)
    t.save('entity/villager/profession/' + name + '.png')
    t.save('entity/zombie_villager/profession/' + name + '.png')


def round20():
    for f in (market_counter_front, market_counter_side, market_counter_top, produce_stand_front, produce_stand_side,
              produce_stand_top, ledger_desk_front, ledger_desk_side, ledger_desk_top):
        f()
    villager_overlay('stallkeeper', (200, 60, 56), (240, 236, 226), (200, 60, 56), (240, 236, 226))
    villager_overlay('grocer', (90, 150, 70), (236, 214, 120), (214, 190, 120), (90, 150, 70))
    villager_overlay('broker', (52, 56, 70), (220, 190, 110), (40, 42, 50), (220, 190, 110))
    villager_overlay('mekanism_trader', (120, 126, 136), (90, 220, 120), (74, 78, 88), (90, 220, 120))


def notice_board_front():
    """Round 21: a cork board in a wooden frame with notes pinned to it (paper, a red pin each, scribbled lines)."""
    t = Tex(seed=2101)
    frame = (110, 76, 48)
    t.rect(0, 0, 15, 15, frame)
    t.noise(0, 0, 15, 15, 6)
    t.rect(0, 0, 15, 0, lit(frame, 18))
    t.rect(0, 15, 15, 15, lit(frame, -22))
    cork = (176, 128, 82)
    t.rect(1, 2, 14, 12, cork)
    for _ in range(40):                                               # cork speckle
        x, y = t.rng.randint(1, 14), t.rng.randint(2, 12)
        t.set(x, y, lit(cork, t.rng.choice((-26, -14, 16))))
    notes = [(2, 3, 6, 8, (240, 234, 214), (200, 50, 46)), (8, 2, 13, 6, (236, 226, 170), (60, 110, 200)),
             (7, 8, 12, 12, (236, 236, 228), (200, 50, 46)), (2, 9, 5, 12, (214, 232, 214), (230, 180, 40))]
    for x0, y0, x1, y1, paper, pin in notes:
        t.rect(x0 + 1, y0 + 1, x1 + 1, y1 + 1, lit(cork, -34))           # shadow
        t.rect(x0, y0, x1, y1, paper)
        t.rect(x0, y1, x1, y1, lit(paper, -18))
        for y in range(y0 + 2, y1, 2):                                # writing
            t.rect(x0 + 1, y, x1 - 1 - (y % 3 == 0), y, (90, 84, 96))
        t.set((x0 + x1) // 2, y0, pin)
        t.set((x0 + x1) // 2 + 1, y0, lit(pin, -40))
    t.save('block/notice_board_front.png')


def notice_board_side():
    t = Tex(seed=2102)
    plank_panel(t, 0, 0, 15, 15, base=(124, 88, 56))
    t.save('block/notice_board_side.png')


def notice_board_post():
    t = Tex(seed=2103)
    shaded_panel(t, 0, 0, 15, 15, (92, 62, 40), noise=4, grad=6, bevel=False)
    for x in range(0, 16, 2):
        t.rect(x, 0, x, 15, lit((92, 62, 40), -14))
    t.rect(0, 8, 15, 12, (104, 72, 46))                               # the little roof's planks
    t.rect(0, 8, 15, 8, lit((104, 72, 46), 20))
    t.save('block/notice_board_post.png')


def village_guard_entity():
    """Round 21: the village watch. Same build as company security, but a villager's guard: an iron kettle helmet,
    chainmail, a red-and-gold tabard with the bell on it, leather gloves, belt and boots."""
    p = Person(2104)
    skin, hair = (186, 134, 100), (90, 60, 36)
    iron, mail, tabard, trim, leather = (186, 190, 196), (132, 136, 142), (160, 40, 36), (214, 176, 64), (104, 70, 44)
    draw_head(p, skin, hair, 'short', eyes='normal', mouth='neutral', stubble=(80, 56, 36))
    # The helmet on the hat layer: a crown and a brim all round.
    p.vol('hat', 'top', iron, 'metal')
    for f in SIDES:
        p.vol('hat', f, iron, 'metal', rows=(0, 2))
        p.row('hat', 2, c=lit(iron, -26), faces=(f,))
    p.px('hat', 'front', 3, 0, lit(iron, 30)); p.px('hat', 'front', 4, 0, lit(iron, 30))
    # Chainmail under the tabard, tabard on top with the bell.
    p.fill('body', mail, 'metal')
    for j in range(12):
        for i in range(8):
            if (i + j) % 2 == 0:
                p.adj('body', 'front', i, j, -14)
                p.adj('body', 'back', i, j, -14)
    for f in ('front', 'back'):
        p.vol('body', f, tabard, 'wool', cols=(1, 6), rows=(1, 11))
        for j in range(1, 12):
            p.px('body', f, 1, j, trim)
            p.px('body', f, 6, j, trim)
    for i, j in ((3, 4), (4, 4), (2, 5), (3, 5), (4, 5), (5, 5), (2, 6), (5, 6), (2, 7), (3, 7), (4, 7), (5, 7)):
        p.px('body', 'front', i, j, trim)                                  # the bell
    p.px('body', 'front', 3, 8, lit(trim, -30)); p.px('body', 'front', 4, 8, lit(trim, -30))
    p.row('body', 9, c=leather)                                           # belt
    p.px('body', 'front', 3, 9, (200, 200, 206)); p.px('body', 'front', 4, 9, (200, 200, 206))
    for part in ('rarm', 'larm'):
        p.fill(part, mail, 'metal')
        for j in range(12):
            for f in SIDES:
                for i in range(4):
                    if (i + j) % 2 == 0:
                        p.adj(part, f, i, j, -14)
        p.row(part, 0, c=lit(tabard, -10))
        p.row(part, 1, c=lit(tabard, -18))
        draw_hands(p, part, skin, glove=leather)
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, (78, 62, 46))
        draw_shoes(p, part, leather, shine=False)
        p.row(part, 8, c=lit(leather, 8))
        p.row(part, 9, c=leather)
    p.save('entity/village_guard.png')


def round21():
    for f in (notice_board_front, notice_board_side, notice_board_post, village_guard_entity):
        f()

# ------------------------------------------------------------------ round 22: polish pass before the server launch
def synthesizer_top():
    """A sealed fabrication port: a steel iris round a teal glass lens, four power couplings, a copper ring."""
    t = casing(17, DARK_STEEL, brushed=True)
    copper = (196, 118, 62)
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if 5.2 <= d < 6.4:
                t.set(x, y, lit(copper, round(18 - 36 * ((x + y) / 30))))     # copper ring, lit top left
            elif 3.2 <= d < 5.2:
                a = math.atan2(y - cy, x - cx)
                blade = int((a + math.pi) / (math.pi / 4)) % 2
                t.set(x, y, lit(STEEL, (8 if blade else -18) + round(10 - 20 * ((x + y) / 30))))
            elif d < 3.2:
                t.set(x, y, mix(TEAL, (10, 60, 70), d / 3.2))
    t.set(6, 6, (230, 255, 255)); t.set(7, 6, (190, 250, 250))
    t.glow(7.5, 7.5, 4.0, TEAL, 0.35)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.rect(x, y, x, y, (24, 26, 30))
        t.adjust(x + (1 if x < 8 else -1), y, 26)
    for x, y in ((7, 0), (8, 0), (7, 15), (8, 15), (0, 7), (0, 8), (15, 7), (15, 8)):
        t.set(x, y, HAZARD)
    t.save('block/synthesizer_top.png')


def territory_terminal_front():
    """An amber map screen: a coast, a river, roads joining the claimed villages, and the tower's blip."""
    t = casing(48)
    t.rect(1, 1, 14, 11, lit(BEIGE, -28))
    t.bevel(1, 1, 14, 11, hi=-18, lo=20, inner=False)
    t.vgrad(2, 2, 13, 10, (36, 26, 8), (18, 12, 4))
    land, coast, road = (104, 76, 20), (170, 124, 36), (236, 196, 96)
    sea = {(2, y) for y in range(2, 11)} | {(3, y) for y in range(6, 11)} | {(4, 10), (4, 9)}
    for y in range(2, 11):
        for x in range(2, 14):
            if (x, y) in sea:
                continue
            t.set(x, y, land)
            if (x - 1, y) in sea or (x, y + 1) in sea:
                t.set(x, y, coast)
    for x, y in ((8, 2), (8, 3), (9, 4), (9, 5), (10, 6), (10, 7), (11, 8), (11, 9), (12, 10)):
        t.set(x, y, (60, 50, 20))                                          # river
    for x, y in ((5, 4), (6, 5), (7, 6), (8, 7), (9, 7), (10, 4), (11, 4), (12, 4), (6, 8), (6, 9)):
        t.set(x, y, road)
    for x, y in ((5, 4), (12, 4), (6, 9)):
        t.set(x, y, (255, 240, 170))
        t.glow(x, y, 1.3, (255, 210, 120), 0.3)
    t.set(8, 7, (120, 236, 255))                                           # the tower, in company blue
    t.glow(8, 7, 1.6, (120, 236, 255), 0.35)
    t.inset(2, 2, 13, 10, hi=18, lo=-40)
    t.scanlines(2, 2, 13, 10)
    t.glare(2, 2, 3)
    t.rect(1, 13, 14, 14, lit(BEIGE, -10))
    t.rect(2, 13, 6, 13, COMPANY)
    t.adjust(2, 13, 30)
    t.set(12, 13, (255, 200, 80))
    t.glow(12, 13, 1.4, (255, 200, 80), 0.3)
    t.save('block/territory_terminal_front.png')


def guard_post_side():
    """A security booth panel: navy with a steel kick plate, a reflective stripe and the company's shield."""
    navy = (44, 62, 104)
    t = casing(51, navy)
    shaded_panel(t, 0, 12, 15, 15, STEEL, noise=3, grad=6, brushed=True)
    for x in range(0, 16):
        t.set(x, 11, (230, 232, 236) if x % 4 < 2 else (200, 40, 40))     # reflective stripe
    shield = (226, 232, 240)
    for y in range(2, 10):
        half = 4 if y < 6 else 4 - (y - 5)
        for x in range(8 - half, 8 + half):
            t.set(x, y, lit(shield, -10 if x >= 8 else 6))
    for x, y in ((7, 3), (8, 3), (6, 4), (7, 4), (8, 4), (9, 4), (7, 5), (8, 5), (6, 6), (9, 6)):
        t.set(x, y, HAZARD)                                                # a gold star
    t.adjust(7, 3, 30)
    t.light_from_top_left(14, -20)
    for x, y in ((1, 1), (14, 1), (1, 13), (14, 13)):
        t.screw(x, y)
    t.save('block/guard_post_side.png')


def guard_post_top():
    """The booth's roof: a rotating amber beacon in a hazard collar on ribbed steel."""
    t = casing(52, DARK_STEEL, brushed=True)
    for y in range(0, 16, 3):
        t.rect(0, y, 15, y, lit(DARK_STEEL, -16))
        t.rect(0, y + 1, 15, y + 1, lit(DARK_STEEL, 10))
    hazard_ring(t, 3, 3, 12, 12)
    amber = (255, 176, 40)
    for y in range(5, 11):
        for x in range(5, 11):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 3.3:
                t.set(x, y, lit(amber, round(26 - 16 * d - 8 * ((x + y - 15) / 3))))
    t.set(6, 6, (255, 246, 210)); t.set(7, 6, (255, 230, 160))
    t.glow(7.5, 7.5, 6, (255, 200, 90), 0.35)
    t.save('block/guard_post_top.png')


def drop_box_front():
    """A company drop box: painted steel, a deposit slot with a hinged lip, a specimen label and a tally counter."""
    body = lit(COMPANY_DARK, 8)
    t = casing(73, base=body)
    t.rect(1, 1, 14, 2, lit(body, 22))
    t.rect(2, 3, 13, 5, lit(body, 14))                    # the lip over the slot
    t.bevel(2, 3, 13, 5, hi=22, lo=-26, inner=False)
    t.rect(3, 5, 12, 5, (16, 18, 22))                     # the slot
    t.rect(4, 7, 11, 12, (236, 234, 222))                 # label card in a frame
    t.inset(4, 7, 11, 12, hi=10, lo=-24)
    t.rect(4, 7, 11, 7, COMPANY)
    green = (70, 170, 80)
    for x, y in ((8, 8), (7, 9), (8, 9), (9, 9), (6, 10), (7, 10), (8, 10), (7, 11)):
        t.set(x, y, green)
    t.set(8, 8, lit(green, 30)); t.set(6, 11, lit(green, -40))
    t.rect(10, 13, 13, 14, (20, 22, 24))                  # counter
    t.set(11, 13, (90, 255, 120)); t.set(12, 13, (90, 255, 120))
    t.glow(11.5, 13, 1.4, (90, 255, 120), 0.25)
    for x, y in ((1, 13), (1, 1), (14, 1)):
        t.screw(x, y)
    t.save('block/drop_box_front.png')


def drop_box_side():
    body = lit(COMPANY_DARK, 8)
    t = casing(74, base=body)
    for y in (4, 10):                                     # two pressed ribs
        t.rect(1, y, 14, y, lit(body, 22))
        t.rect(1, y + 1, 14, y + 1, lit(body, -26))
    t.rect(3, 6, 12, 8, (236, 234, 222))                  # stencilled band
    t.inset(3, 6, 12, 8, hi=8, lo=-18)
    for x in (4, 5, 7, 9, 10):
        t.set(x, 7, COMPANY_DARK)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.screw(x, y)
    t.save('block/drop_box_side.png')


def drop_box_top():
    body = lit(COMPANY_DARK, 12)
    t = casing(75, base=body)
    t.rect(2, 4, 13, 11, (22, 24, 28))                    # hopper mouth with a grate
    t.inset(2, 4, 13, 11, hi=-16, lo=18)
    for x in range(3, 13, 2):
        t.rect(x, 5, x, 10, lit(STEEL, -20))
        t.adjust(x, 5, 30)
    t.save('block/drop_box_top.png')


def company_alloy_block():
    """Four plates of pale alloy, brushed, with recessed seams, corner rivets and a cool blue sheen across them."""
    t = Tex(seed=1501)
    for x0, y0 in ((0, 0), (8, 0), (0, 8), (8, 8)):
        shaded_panel(t, x0, y0, x0 + 7, y0 + 7, ALLOY, noise=3, grad=10, bevel=True, brushed=True)
        t.set(x0 + 1, y0 + 1, lit(ALLOY, 40)); t.set(x0 + 6, y0 + 6, lit(ALLOY, -40))
    for i in range(16):
        x = i
        y = 15 - i
        t.blend(x, y, ALLOY_SHEEN, 0.35)
        if y - 1 >= 0:
            t.blend(x, y - 1, ALLOY_SHEEN, 0.18)
    t.save('block/company_alloy_block.png')


def produce_stand_top():
    """Four open crates seen from above: apples, oranges, greens and lemons, each fruit a little rounded lump."""
    t = Tex(seed=2006)
    wood = (120, 84, 50)
    shaded_panel(t, 0, 0, 15, 15, lit(wood, -20), noise=3, grad=3, bevel=False)
    produce = [((206, 48, 40), 2), ((236, 146, 40), 2), ((104, 176, 64), 1), ((232, 208, 76), 2)]
    for (x0, y0), (c, step) in zip(((0, 0), (8, 0), (0, 8), (8, 8)), produce):
        t.rect(x0, y0, x0 + 7, y0 + 7, wood)
        t.bevel(x0, y0, x0 + 7, y0 + 7, hi=20, lo=-30, inner=False)
        t.rect(x0 + 1, y0 + 1, x0 + 6, y0 + 6, lit(c, -60))
        for j in range(0, 6, 2):
            for i in range(0, 6, 2):
                ox = (j // 2) % 2
                px, py = x0 + 1 + i + ox if i + ox < 6 else x0 + 1 + i, y0 + 1 + j
                t.set(px, py, lit(c, 26))
                if px + 1 <= x0 + 6:
                    t.set(px + 1, py, c)
                if py + 1 <= y0 + 6:
                    t.set(px, py + 1, lit(c, -24))
        if step == 1:                                                     # leafy greens: a frilly top
            for i in range(1, 7, 2):
                t.set(x0 + i, y0 + 1, lit(c, 40))
    t.save('block/produce_stand_top.png')


def staff_directory_frame():
    """Oak trim round the directory board: a moulded edge with a lit top bead and a shadowed groove."""
    t = Tex(seed=1972)
    oak = (150, 108, 64)
    shaded_panel(t, 0, 0, 15, 15, oak, noise=4, grad=6, bevel=False)
    for y in range(16):
        for x in range(16):
            if (x * 3 + y * 7) % 11 == 0:
                t.adjust(x, y, -10)                                          # grain flecks
    for y in range(0, 16, 4):
        t.rect(0, y, 15, y, lit(oak, 16))
        t.rect(0, y + 2, 15, y + 2, lit(oak, -22))
    t.save('block/staff_directory_frame.png')


def goop_portal_bottom():
    """The portal's base plate: a heavy power bus with four sockets and a faint goop glow leaking from the seam."""
    t = Tex(seed=1604)
    shaded_panel(t, 0, 0, 15, 15, DARK_STEEL, noise=3, grad=6)
    t.rect(3, 3, 12, 12, lit(DARK_STEEL, -18))
    t.inset(3, 3, 12, 12, hi=14, lo=-26)
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        t.rect(x - 1, y - 1, x, y, (20, 22, 26))
        t.set(x - 1, y - 1, (90, 170, 230))
        t.glow(x - 0.5, y - 0.5, 1.4, (120, 200, 255), 0.25)
    for i in range(4, 12):
        t.blend(i, 7, (200, 230, 255), 0.25)
        t.blend(7, i, (200, 230, 255), 0.25)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.screw(x, y)
    t.save('block/goop_portal_bottom.png')


def uplink_top():
    """The uplink's roof: a dish mount with a cable grommet and blinking status lights."""
    t = Tex(seed=1505)
    shaded_panel(t, 0, 0, 15, 15, DARK_STEEL, noise=3, grad=4)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if 4.0 <= d < 5.2:
                t.set(x, y, lit(STEEL, round(16 - 30 * ((x + y) / 30))))
    t.rect(6, 6, 9, 9, PLASTIC)
    t.inset(6, 6, 9, 9)
    t.set(7, 7, (60, 120, 170)); t.set(8, 8, (200, 180, 60))
    t.set(2, 2, (90, 255, 120)); t.glow(2, 2, 1.3, (90, 255, 120), 0.3)
    t.set(13, 2, (255, 90, 70))
    t.save('block/uplink_top.png')


def bucket(name, liquid):
    """A steel pail full to the brim: rolled rim, banded sides, a wire handle, and the goop domed and glossy on top."""
    t = Tex(seed=133 + len(name))
    metal, metal_dark = (188, 192, 200), (96, 100, 110)
    for y in range(6, 15):
        half = 5.5 - (y - 6) * 0.28
        for x in range(16):
            if abs(x - 7.5) <= half:
                k = (x - (7.5 - half)) / (2 * half)
                t.set(x, y, mix(lit(metal, 18), metal_dark, k ** 0.8))
    for y in (9, 12):                                                      # pressed bands
        for x in range(16):
            if t.opaque(x, y):
                t.adjust(x, y, -22)
                if t.opaque(x, y - 1):
                    t.adjust(x, y - 1, 14)
    for x in range(2, 14):                                                  # rolled rim
        t.set(x, 5, lit(metal, 36) if x < 9 else lit(metal, 6))
    t.set(2, 6, lit(metal, 10)); t.set(13, 6, metal_dark)
    for x in range(3, 13):                                                  # the goop, heaped above the rim
        t.set(x, 4, lit(liquid, -6))
        t.set(x, 6, lit(liquid, -30))
    for x in range(4, 12):
        t.set(x, 3, lit(liquid, 6))
    for x in range(5, 11):
        t.set(x, 2, lit(liquid, 12))
    t.set(6, 2, (255, 255, 255)); t.set(5, 3, lit(liquid, 34)); t.set(4, 4, lit(liquid, 20))
    for x, y in ((1, 5), (1, 4), (1, 3), (2, 2), (3, 1), (4, 0), (5, 0), (6, 0), (7, 0), (8, 0), (9, 0), (10, 0), (11, 0), (12, 1), (13, 2), (14, 3), (14, 4), (14, 5)):
        if not t.opaque(x, y):
            t.set(x, y, metal_dark)                                         # handle
    t.set(4, 7, liquid); t.set(4, 8, lit(liquid, -12)); t.set(4, 9, lit(liquid, -26))   # a drip
    t.light_from_top_left(14, -20)
    t.outline(-70)
    t.save('item/%s.png' % name)


def thruster_box(t, name, x, y, w, h, hull):
    """A thruster pod: company-blue cowling with a steel intake ring at the front and cooling slots along the sides."""
    base = COMPANY_DARK if name not in ('front', 'back') else lit(STEEL, -20)
    shaded_panel(t, x, y, x + w - 1, y + h - 1, base, noise=4)
    if name in ('left', 'right', 'top', 'bottom'):
        for xx in range(x + 2, x + w - 2, 3):
            t.rect(xx, y + 1, xx, y + h - 2, lit(base, -34))
            if xx + 1 < x + w:
                t.rect(xx + 1, y + 1, xx + 1, y + h - 2, lit(base, 16))
        if name in ('left', 'right'):
            t.rect(x, y + h - 1, x + w - 1, y + h - 1, HAZARD)
    if name == 'front' and w >= 4 and h >= 4:
        t.rect(x + 1, y + 1, x + w - 2, y + h - 2, (26, 28, 32))
        t.inset(x + 1, y + 1, x + w - 2, y + h - 2, hi=-16, lo=20)


def nozzle_box(t, name, x, y, w, h):
    """The thruster's exhaust: white-hot in the middle fading to the company's teal at the rim."""
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            k = max(abs(xx - (x + (w - 1) / 2)) / max(1, w / 2), abs(yy - (y + (h - 1) / 2)) / max(1, h / 2))
            t.set(xx, yy, mix((235, 255, 255), (60, 220, 230), min(1, k)))


def vehicle_thrusters(t, hull, u=186, v=14):
    """The twin pods VehicleModels.thrusters() adds to the carrier and the freighter: pod at (u, v), nozzle at
    (u, v + 20), fin at (u + 38, v)."""
    box(t, u, v, 6, 6, 12, lambda n, x, y, w, h: thruster_box(t, n, x, y, w, h, hull))
    box(t, u, v + 20, 4, 4, 1, lambda n, x, y, w, h: nozzle_box(t, n, x, y, w, h))
    box(t, u + 38, v, 1, 7, 8, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, lit(hull, -10), noise=3, bevel=w > 2)
        or (t.rect(x, y + h - 3, x + w - 1, y + h - 2, COMPANY) if n in ('left', 'right') else None))


def round22_models():
    speeder_entity()
    carrier_entity()
    freighter_entity()


def creative_tab():
    """Round 22: the creative tab's background, same layout as the vanilla item tab (195 x 136: a 9 x 5 grid, the
    hotbar row, the scroll track) but drawn as a company terminal: beige casing, slots as little green screens."""
    t = Tex(256, 256, seed=2201)
    for y in range(256):
        for x in range(256):
            t.set(x, y, (0, 0, 0), 0)
    shaded_panel(t, 0, 0, 194, 135, BEIGE, noise=4, grad=8)
    t.outline(-90)
    for x in range(1, 194):
        t.set(x, 1, lit(BEIGE, 30))
    t.rect(1, 2, 193, 3, COMPANY)                        # company stripe under the top edge
    t.rect(1, 4, 193, 4, COMPANY_DARK)
    for x0, y0 in ((3, 7), (189, 7), (3, 130), (189, 130)):
        t.screw(x0, y0)

    def well(x0, y0, x1, y1):
        t.rect(x0, y0, x1, y1, lit(BEIGE, -70))           # shadowed top/left lip
        t.rect(x0 + 1, y0 + 1, x1, y1, lit(BEIGE, 34))    # lit bottom/right lip
        t.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, (12, 18, 14))

    def slot(x0, y0):
        well(x0, y0, x0 + 17, y0 + 17)
        t.vgrad(x0 + 1, y0 + 1, x0 + 16, y0 + 16, (18, 46, 26), (8, 26, 14))
        t.scanlines(x0 + 1, y0 + 1, x0 + 16, y0 + 16, d=-6)
        t.adjust(x0 + 1, y0 + 1, 18); t.adjust(x0 + 2, y0 + 1, 10)
    for row in range(5):
        for col in range(9):
            slot(8 + col * 18, 17 + row * 18)
    t.rect(8, 108, 169, 108, lit(BEIGE, -30))             # divider above the hotbar
    t.rect(8, 109, 169, 109, lit(BEIGE, 20))
    for col in range(9):
        slot(8 + col * 18, 111)
    well(174, 17, 187, 128)                               # scroll track
    t.vgrad(175, 18, 186, 127, (40, 44, 50), (24, 26, 30))
    t.save('gui/creative_tab.png')


def dosimeter_badge():
    """A film-badge dosimeter: a steel clip, a cream plastic holder, the filter window's strip of coloured bands, and a
    small radiation trefoil on a yellow label."""
    t = Tex(seed=2210)
    t.rect(6, 0, 9, 2, STEEL)                                   # clip
    t.rect(7, 1, 8, 1, lit(STEEL, 40))
    shaded_panel(t, 3, 2, 12, 15, (226, 222, 206), noise=3, grad=8)
    t.rect(4, 4, 11, 7, (40, 44, 52))                           # filter window
    for i, c in enumerate(((200, 90, 60), (90, 160, 210), (210, 200, 120), (130, 130, 140))):
        t.rect(4 + 2 * i, 5, 5 + 2 * i, 6, c)
    t.inset(4, 4, 11, 7, hi=-14, lo=20)
    t.rect(4, 8, 11, 14, HAZARD)                                # label
    for x, y in ((6, 9), (7, 9), (8, 9), (9, 9), (7, 10), (8, 10), (7, 11), (8, 11),
                 (6, 12), (5, 12), (4, 13), (5, 13), (9, 12), (10, 12), (10, 13), (11, 13)):
        t.set(x, y, BLACK)                                      # trefoil
    t.light_from_top_left(20, -26)
    t.outline(-75)
    t.save('item/dosimeter_badge.png')


def round22_blocks():
    for f in (synthesizer_top, territory_terminal_front, guard_post_side, guard_post_top, drop_box_front, drop_box_side,
              drop_box_top, company_alloy_block, produce_stand_top, staff_directory_frame, goop_portal_bottom, uplink_top):
        f()
    bucket('goop_bucket', GOOP)
    bucket('enriched_goop_bucket', mix(GOOP, ENRICHED, 0.6))
    creative_tab()
    dosimeter_badge()


# ------------------------------------------------------------------ round 23: Goop-Forged tools, Energy Siphon, Severance Pulse
GOOP_PEARL = (226, 232, 238)
GOOP_SHAFT = (44, 48, 58)

GOOP_TOOL_MASKS = {
    'pickaxe': ["...hhhhhhhhh....", ".hheeeeeeeeehh..", "hhevvvhhhhvvvehh", "hev..hhhshh..veh", "hv....hsgh....vh",
                "hh....sg.h....hh", "h....sg........h", "....sg..........", "...sg...........", "..sg............",
                ".sg.............", "sc..............", "cc..............", "................", "................",
                "................"],
    'axe': [".....hhhh.......", "....heeeehh.....", "...hevvvvehh....", "...hevccvvhh....", "...hevvvvhshh...",
            "....heehhsghh...", ".....hhhsg.hh...", ".......sg.......", "......sg........", ".....sg.........",
            "....sg..........", "...sg...........", "..sg............", ".sc.............", "cc..............",
            "................"],
    'shovel': ["..........hhh...", ".........heeeh..", "........hevvveh.", "........hvcvvh..", ".........hvvh...",
               "........sghh....", ".......sg.......", "......sg........", ".....sg.........", "....sg..........",
               "...sg...........", "..sg............", ".sc.............", "sc..............", "................",
               "................"],
    'sword': [".............eh.", "............ehh.", "...........ehv..", "..........ehv...", ".........ehv....",
              "........ehv.....", ".......ehv......", "......ehv.......", "..g..ehv........", "...gehv.........",
              "....gs..........", "...sgg..........", "..sc..g.........", ".sc.............", "cc..............",
              "................"],
}


def goop_tool(name):
    """Goop-Forged tools: pearly goop-alloy heads with glowing teal veins, graphite shafts with teal grip bands and a
    glowing goop pommel, so they read as alien-high-tech next to netherite."""
    t = Tex(seed=2300 + len(name))
    rows = GOOP_TOOL_MASKS[name]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == '.':
                continue
            c = {'h': lit(GOOP_PEARL, 6 - y * 3 + t.rng.choice((0, 2, -2))), 'e': lit(ALLOY_SHEEN, 34 - y * 2),
                 'v': lit(TEAL, 8 - y), 's': lit(GOOP_SHAFT, 10 - (x + y) // 3), 'g': lit(TEAL, -40),
                 'c': (200, 255, 250)}[ch]
            t.set(x, y, c)
    t.light_from_top_left(18, -22)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in 'vc':
                t.glow(x + 0.5, y + 0.5, 1.6, TEAL, 0.18)
    t.outline(-80)
    t.save('item/goop_forged_%s.png' % name)


def energy_siphon():
    """A pocket vacuum: graphite body, a flared intake nozzle at the top right, a glass charge tube full of glowing
    goop-teal power, and a grip."""
    t = Tex(seed=2311)
    mask = ["...........nnn..", "..........nNNNn.", ".........nNooNn.", "........bnNooNn.", ".......bbbnNNn..",
            "......bttttbn...", ".....bttttttb...", "....bttttttb....", "...bbttttbb.....", "...bbbbbbb......",
            "...gg.b.........", "..ggg...........", ".ggg............", ".gg.............", "................",
            "................"]
    for y, row in enumerate(mask):
        for x, ch in enumerate(row):
            if ch == '.':
                continue
            t.set(x, y, {'n': lit(GOOP_PEARL, -10), 'N': lit(ALLOY_SHEEN, 10), 'o': (20, 24, 30), 'b': lit(GOOP_SHAFT, 8),
                         't': lit(TEAL, 10 - (x - y)), 'g': lit(GOOP_SHAFT, -6)}[ch])
    t.light_from_top_left(20, -24)
    t.glow(8.0, 6.5, 2.4, (200, 255, 250), 0.35)
    for x, y in ((6, 5), (7, 6)):
        t.set(x, y, (230, 255, 252))                                     # glare on the tube
    t.outline(-80)
    t.save('item/energy_siphon.png')


def severance_pulse():
    """The EMP block: a heavy graphite drum banded with hazard stripes, an emitter dish on top (teal idle, red while
    counting down) and a warning label on the sides."""
    side = casing(2320, GOOP_SHAFT, brushed=True)
    for x in range(16):
        for y in (1, 14):
            side.set(x, y, HAZARD if (x + y) % 4 < 2 else (26, 26, 30))
    side.rect(4, 4, 11, 11, (236, 230, 200))                             # label
    side.inset(4, 4, 11, 11, hi=14, lo=-20)
    for x, y in ((8, 5), (7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (7, 8), (8, 8), (7, 9), (6, 10)):
        side.set(x, y, (40, 40, 44))                                     # lightning bolt
    for x in (2, 13):
        for y in range(4, 12):
            side.set(x, y, lit(TEAL, -30 - y * 2))                       # coolant lines
    side.save('block/severance_pulse_side.png')
    bottom = casing(2321, GOOP_SHAFT, brushed=True)
    bottom.save('block/severance_pulse_bottom.png')
    for name, core in (('severance_pulse_top', TEAL), ('severance_pulse_top_armed', (240, 60, 50))):
        t = casing(2322, GOOP_SHAFT, brushed=True)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 6.5:
                    t.set(x, y, lit(GOOP_PEARL, -int(d * 9)))            # the dish
                if d < 3.0:
                    t.set(x, y, lit(core, 30 - int(d * 18)))             # the emitter
        t.glow(7.5, 7.5, 5.0, core, 0.4)
        for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
            t.screw(x, y)
        t.save('block/%s.png' % name)


def round23():
    for name in GOOP_TOOL_MASKS:
        goop_tool(name)
    energy_siphon()
    severance_pulse()


# ------------------------------------------------------------------ round 23b: ornithopter, Deflector Belt, Prescience Goop
def wing_box(t, name, x, y, w, h):
    """Ornithopter wing: a pale, slightly see-through membrane stretched over dark ribs."""
    membrane = (214, 222, 214)
    t.vgrad(x, y, x + w - 1, y + h - 1, lit(membrane, 10), lit(membrane, -18))
    t.noise(x, y, x + w - 1, y + h - 1, 5)
    if h >= 3:
        for xx in range(x, x + w, 5):
            for yy in range(y, y + h):
                t.set(xx, yy, (60, 64, 72))
        t.rect(x, y, x + w - 1, y, (60, 64, 72))


def thopter_canopy(t, name, x, y, w, h, frame=COMPANY_DARK):
    """Ribbed cockpit glass: only the frame is drawn, so the crew shows through the panes. The back face opens into
    the cabin and the floor sits on the hull, so both stay clear."""
    if name in ('back', 'bottom'):
        return
    for xx in range(x, x + w):
        t.set(xx, y, frame); t.set(xx, y + h - 1, lit(frame, 10))
    for yy in range(y, y + h):
        t.set(x, yy, frame); t.set(x + w - 1, yy, lit(frame, 10))
    if name == 'front':
        return      # the windscreen stays clear: no bars across the pilot's view
    step = 4 if name != 'top' else 5
    for xx in range(x + step, x + w - 1, step):
        for yy in range(y, y + h):
            t.set(xx, yy, lit(frame, 6))
    if name in ('right', 'left'):
        for xx in range(x, x + w):
            t.set(xx, y + h // 2, lit(frame, 4))


def thopter_cabin(t, name, x, y, w, h, hull):
    """The closed crew compartment: carrier plating, a framed gun window in each side, open to the cockpit in front."""
    if name == 'front':
        return
    vehicle_hull(t, name, x, y, w, h, hull, lights=False)
    if name in ('left', 'right'):
        x0, x1, y0, y1 = x + 4, x + w - 5, y + 2, y + 7
        for yy in range(y0, y1 + 1):
            for xx in range(x0, x1 + 1):
                t.set(xx, yy, (0, 0, 0), 0)
        for xx in range(x0 - 1, x1 + 2):
            t.set(xx, y0 - 1, COMPANY_DARK); t.set(xx, y1 + 1, lit(COMPANY_DARK, 12))
        for yy in range(y0 - 1, y1 + 2):
            t.set(x0 - 1, yy, COMPANY_DARK); t.set(x1 + 1, yy, COMPANY_DARK)


def ornithopter_entity():
    t = Tex(256, 128, seed=2330)
    hull = (226, 232, 240)      # the carrier's white and company blue
    plain = lambda base, lights=False: (lambda n, x, y, w, h: vehicle_hull(t, n, x, y, w, h, base, lights=lights))
    small = lambda base: (lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, base, noise=3, bevel=w > 2 and h > 2))
    box(t, 0, 0, 20, 8, 30, plain(hull, True))                                 # hull
    box(t, 100, 0, 20, 12, 22, lambda n, x, y, w, h: thopter_cabin(t, n, x, y, w, h, hull))
    box(t, 184, 0, 16, 12, 18, lambda n, x, y, w, h: thopter_canopy(t, n, x, y, w, h))
    box(t, 0, 40, 16, 8, 10, plain(lit(hull, -6)))                             # chin
    box(t, 56, 40, 10, 6, 4, lambda n, x, y, w, h: nose_box(t, n, x, y, w, h))
    box(t, 88, 40, 8, 7, 18, plain(hull))                                      # tail
    box(t, 144, 40, 5, 5, 18, plain(lit(hull, -8)))
    box(t, 192, 40, 1, 8, 6, small(COMPANY))                                   # fin
    box(t, 0, 60, 6, 4, 22, plain(lit(hull, -10)))                             # wing spine
    def engine(n, x, y, w, h):
        thruster_box(t, n, x, y, w, h, hull)
        if n == 'back':
            t.rect(x, y, x + w - 1, y + h - 1, (90, 250, 240)); t.set(x + 1, y + 1, (220, 255, 250))
    box(t, 60, 60, 4, 4, 10, engine)
    def gun(n, x, y, w, h):
        t.rect(x, y, x + w - 1, y + h - 1, (60, 64, 72))
        t.rect(x, y, x + w - 1, y, (96, 100, 110))
    box(t, 60, 76, 8, 2, 2, gun)
    box(t, 84, 76, 1, 3, 1, small((60, 64, 72)))                               # legs
    box(t, 90, 76, 3, 1, 5, small((60, 64, 72)))                               # feet
    box(t, 0, 90, 44, 1, 8, lambda n, x, y, w, h: wing_box(t, n, x, y, w, h))
    t.save('entity/ornithopter.png')


def ornithopter_item():
    """Side-on: long white body with the company stripe, ribbed glass nose, segmented tail, a fan of wings above."""
    t = Tex(seed=2331)
    hull = (226, 232, 240)
    t.rect(4, 7, 10, 11, hull)                           # cabin
    t.rect(4, 9, 10, 9, COMPANY)                         # stripe
    t.rect(7, 8, 8, 8, (60, 64, 72))                     # gun window
    t.rect(1, 7, 4, 11, COMPANY_DARK)                    # cockpit frame
    t.rect(2, 8, 3, 10, (140, 200, 235))                 # glass
    t.set(0, 10, lit(hull, -10))                         # nose
    t.rect(11, 8, 15, 10, lit(hull, -10))                # tail
    t.set(15, 7, COMPANY)                                # fin
    for i, (x0, y0) in enumerate(((7, 6), (6, 5), (8, 5), (7, 4))):
        for k in range(8):
            xx, yy = (x0 - k, y0 - k // 3) if i % 2 == 0 else (x0 + k, y0 - k // 3)
            if 0 <= xx < 16 and 0 <= yy < 16:
                t.set(xx, yy, (60, 64, 72) if k % 3 == 0 else (214, 222, 214))
    t.rect(4, 12, 4, 13, (60, 64, 72)); t.rect(9, 12, 9, 13, (60, 64, 72))   # legs
    t.set(12, 11, (90, 250, 240))                        # engine glow
    t.light_from_top_left(20, -28)
    t.outline(-80)
    t.save('item/ornithopter.png')


def deflector_belt():
    """A broad belt with a glowing shield emitter for a buckle and charge cells along it."""
    t = Tex(seed=2332)
    leather = (78, 62, 48)
    for x in range(1, 15):
        for y in range(6, 11):
            t.set(x, y, lit(leather, 8 - (y - 6) * 5))
    for x in (2, 4, 11, 13):
        t.rect(x, 7, x, 9, lit(ALLOY_SHEEN, -10))          # charge cells
        t.set(x, 7, lit(ALLOY_SHEEN, 30))
    t.rect(6, 5, 9, 11, (190, 196, 204))                 # buckle housing
    t.rect(7, 7, 8, 9, (120, 210, 250))                  # emitter
    t.set(7, 7, (230, 250, 255))
    t.glow(7.5, 8.0, 3.5, (120, 210, 250), 0.35)
    t.light_from_top_left(18, -24)
    t.outline(-80)
    t.save('item/deflector_belt.png')


def prescience_goop():
    """A small glass vial of deep-blue goop with a gold eye glinting in it."""
    t = Tex(seed=2333)
    glass = (200, 220, 230)
    for y in range(3, 14):
        for x in range(5, 11):
            if y < 6 and x in (5, 10):
                continue
            t.set(x, y, glass)
    t.rect(6, 1, 9, 2, (120, 90, 60))                     # cork
    for y in range(6, 13):
        for x in range(6, 10):
            t.set(x, y, lit((40, 60, 170), 10 - (y - 6) * 4))
    t.set(7, 9, (240, 200, 80)); t.set(8, 9, (250, 230, 140))   # the eye
    t.glow(7.5, 9.0, 2.5, (110, 140, 255), 0.4)
    t.set(6, 7, (230, 240, 255))
    t.light_from_top_left(16, -22)
    t.outline(-80)
    t.save('item/prescience_goop.png')
    e = Tex(18, 18, seed=2334)
    for y in range(18):
        for x in range(18):
            dx, dy = (x - 8.5) / 8.0, (y - 8.5) / 4.5
            if dx * dx + dy * dy <= 1.0:
                e.set(x, y, (40, 60, 170) if dx * dx + dy * dy > 0.35 else (240, 200, 80))
    e.rect(8, 7, 9, 10, (20, 20, 30))
    e.outline(-70)
    e.save('mob_effect/prescience.png')


def round23b():
    carrier_entity()
    ornithopter_entity()
    ornithopter_item()
    deflector_belt()
    prescience_goop()


HIDE = (150, 112, 78)         # the Elder Worm's sun-baked hide (darker than sandstone so it reads as skin)
FLESH = (150, 52, 48)


def worm_hide(t, name, x, y, w, h, base=HIDE, ring=4):
    """Ringed, cracked desert hide: darker bands every few pixels across the length, dry cracks, sand in the folds."""
    shaded_panel(t, x, y, x + w - 1, y + h - 1, base, noise=6, grad=8, bevel=False)
    along_x = name in ('top', 'bottom')
    if name in ('front', 'back'):
        return
    for i in range(0, (h if along_x else w), ring):
        for j in range(w if along_x else h):
            xx, yy = (x + j, y + i) if along_x else (x + i, y + j)
            t.adjust(xx, yy, -30)
            if along_x and i + 1 < h:
                t.adjust(xx, yy + 1, 12)
            elif not along_x and i + 1 < w:
                t.adjust(xx + 1, yy, 12)
    for _ in range(w * h // 40):
        xx, yy = x + t.rng.randrange(w), y + t.rng.randrange(h)
        t.adjust(xx, yy, -18)


def worm_teeth(t, x, y, w, h):
    """Inside of a jaw petal: wet red flesh with rows of pale crystalline teeth."""
    t.vgrad(x, y, x + w - 1, y + h - 1, lit(FLESH, 10), lit(FLESH, -30))
    t.noise(x, y, x + w - 1, y + h - 1, 6)
    for row in range(y + 1, y + h - 1, 3):
        for xx in range(x + (row % 2), x + w, 2):
            t.set(xx, row, (236, 232, 214))
            t.set(xx, row + 1, (200, 196, 180))


def elder_worm_entity():
    t = Tex(128, 64, seed=2401)
    box(t, 0, 0, 16, 16, 12, lambda n, x, y, w, h: worm_hide(t, n, x, y, w, h, lit(HIDE, -6), ring=3))
    # Throat: a dark gullet ringed with teeth.
    def throat(n, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                d = max(abs(xx - (x + w / 2 - 0.5)), abs(yy - (y + h / 2 - 0.5))) / (w / 2)
                t.set(xx, yy, lit((40, 10, 12), int(-20 + 40 * d)))
        if w > 4 and h > 4:
            for xx in range(x, x + w, 2):
                t.set(xx, y, (236, 232, 214)); t.set(xx, y + h - 1, (236, 232, 214))
            for yy in range(y, y + h, 2):
                t.set(x, yy, (236, 232, 214)); t.set(x + w - 1, yy, (236, 232, 214))
    box(t, 56, 12, 14, 14, 1, throat)
    def jaw(n, x, y, w, h):
        if n == 'bottom':
            worm_teeth(t, x, y, w, h)
        else:
            worm_hide(t, n, x, y, w, h, lit(HIDE, 6), ring=3)
    box(t, 56, 0, 16, 2, 8, jaw)
    box(t, 0, 28, 14, 14, 12, lambda n, x, y, w, h: worm_hide(t, n, x, y, w, h))
    # Raised armour ring round every segment: darker, scarred plates.
    box(t, 56, 28, 18, 18, 2, lambda n, x, y, w, h: worm_hide(t, n, x, y, w, h, lit(HIDE, -34), ring=2))
    # A tooth: crystal white, darker at the root.
    def tooth(n, x, y, w, h):
        t.vgrad(x, y, x + w - 1, y + h - 1, (244, 240, 222), (176, 160, 136))
    box(t, 104, 0, 1, 3, 1, tooth)
    t.save('entity/elder_worm.png')


def sandbiter_entity():
    t = Tex(64, 32, seed=2402)
    base = (214, 184, 128)
    def head(n, x, y, w, h):
        worm_hide(t, n, x, y, w, h, base, ring=2)
        if n == 'front':
            t.rect(x, y, x + w - 1, y + h - 1, lit(FLESH, -20))
            t.rect(x + 1, y + 1, x + w - 2, y + h - 2, (40, 10, 12))
            for xx in range(x, x + w, 2):
                t.set(xx, y, (236, 232, 214)); t.set(xx, y + h - 1, (236, 232, 214))
            for yy in range(y + 1, y + h - 1, 2):
                t.set(x, yy, (236, 232, 214)); t.set(x + w - 1, yy, (236, 232, 214))
    box(t, 0, 0, 6, 6, 5, head)
    box(t, 24, 0, 5, 5, 5, lambda n, x, y, w, h: worm_hide(t, n, x, y, w, h, lit(base, -4), ring=2))
    box(t, 0, 12, 4, 4, 5, lambda n, x, y, w, h: worm_hide(t, n, x, y, w, h, lit(base, -8), ring=2))
    box(t, 20, 12, 3, 3, 4, lambda n, x, y, w, h: worm_hide(t, n, x, y, w, h, lit(base, -12), ring=2))
    t.save('entity/sandbiter.png')


def elder_worm_tooth():
    """A long curved crystal-white tooth, milky at the root."""
    t = Tex(seed=2403)
    pts = [(4, 13), (5, 12), (5, 11), (6, 10), (6, 9), (7, 8), (8, 7), (8, 6), (9, 5), (10, 4), (11, 3), (12, 2)]
    for i, (x, y) in enumerate(pts):
        w = 3 if i < 4 else 2 if i < 9 else 1
        for k in range(w):
            t.set(x + k, y, lit((232, 228, 210), 10 - i * 2 - k * 8))
    t.rect(3, 13, 6, 14, (200, 170, 140))                 # root
    t.light_from_top_left(18, -24)
    t.outline(-90)
    t.save('item/elder_worm_tooth.png')


def wormtooth_blade():
    """A milky-white curved blade on a wrapped grip, diagonal like a sword icon."""
    t = Tex(seed=2404)
    for i in range(9):
        x, y = 5 + i, 10 - i
        t.set(x, y, lit((236, 232, 216), 12 - i * 2))
        t.set(x - 1, y, lit((210, 204, 186), 4 - i * 2))
        if i > 1:
            t.set(x, y + 1, lit((190, 184, 168), -i * 2))
    t.set(14, 1, (250, 248, 240))
    t.rect(3, 11, 5, 11, (120, 90, 60))                   # guard
    for i in range(3):
        t.set(2 + i - 0, 13 - i, (90, 62, 40))            # wrapped grip
        t.set(3 + i - 0, 13 - i, (70, 48, 30))
    t.light_from_top_left(18, -24)
    t.outline(-90)
    t.save('item/wormtooth_blade.png')


def sandwalker_charm():
    """A round sand-coloured disc on a cord, a tiny worm coiled in the centre."""
    t = Tex(seed=2405)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 8.5) ** 2) ** 0.5
            if d < 5.5:
                t.set(x, y, lit((214, 182, 120), int(10 - d * 3)))
    for x, y in ((6, 7), (7, 6), (8, 6), (9, 7), (9, 8), (8, 9), (7, 9), (7, 8)):
        t.set(x, y, (130, 70, 50))
    t.set(6, 8, (236, 232, 214))
    for x in range(3, 13):
        t.set(x, 2 + abs(x - 7) // 3, (90, 62, 40))        # cord
    t.light_from_top_left(18, -24)
    t.outline(-90)
    t.save('item/sandwalker_charm.png')


def thumper_textures():
    t = Tex(seed=2406)
    shaded_panel(t, 0, 0, 15, 15, (120, 124, 132), noise=5)
    for y in range(0, 16, 4):
        t.rect(0, y, 15, y, (80, 84, 92))
    t.rect(6, 0, 9, 15, (150, 154, 162))
    t.rect(0, 5, 15, 6, COMPANY)                          # company stripe
    t.save('block/thumper_side.png')
    t = Tex(seed=2407)
    shaded_panel(t, 0, 0, 15, 15, (100, 104, 112), noise=5)
    t.rect(5, 5, 10, 10, (60, 64, 72))
    t.save('block/thumper_top.png')


def prescience_crystal():
    """A crystal ball: a glass orb full of swirling blue prescience goop, a gold eye at its heart, on a brass stand."""
    t = Tex(seed=2408)
    cx, cy, r = 7.5, 6.5, 5.6
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= r:
                swirl = (x * 3 + y * 5 + int(d * 4)) % 7
                base = (40, 70, 190) if swirl < 4 else (80, 120, 235)
                t.set(x, y, lit(base, int(16 - d * 4)))
    for x, y in ((4, 3), (5, 2), (4, 4)):
        t.set(x, y, (235, 245, 255))                      # glare on the glass
    t.set(7, 6, (240, 200, 80)); t.set(8, 6, (250, 230, 140)); t.set(7, 7, (200, 150, 60))   # the eye
    t.glow(7.5, 6.5, 4.0, (110, 140, 255), 0.3)
    brass = (196, 150, 70)
    t.rect(5, 12, 10, 12, lit(brass, 14))                 # stand: collar, neck, foot
    t.rect(6, 13, 9, 13, brass)
    t.rect(3, 14, 12, 14, lit(brass, -10))
    t.rect(4, 15, 11, 15, lit(brass, -30))
    t.light_from_top_left(16, -22)
    t.outline(-80)
    t.save('item/prescience_crystal.png')


def crystal_ball_block():
    """The placed ball: swirling blue glass with a glint, and brass for the stand."""
    t = Tex(seed=2409)
    for y in range(16):
        for x in range(16):
            swirl = (x * 3 + y * 5 + (x * y) % 5) % 7
            t.set(x, y, lit((40, 70, 190) if swirl < 4 else (80, 120, 235), 10 - (y // 2)))
    t.rect(6, 6, 9, 9, (240, 200, 80)); t.rect(7, 7, 8, 8, (250, 230, 140))   # the eye
    t.set(3, 3, (235, 245, 255)); t.set(4, 2, (235, 245, 255))
    t.save('block/crystal_ball_glass.png')
    t = Tex(seed=2410)
    shaded_panel(t, 0, 0, 15, 15, (196, 150, 70), noise=5)
    t.save('block/crystal_ball_brass.png')


def veinworm_entity():
    """The Veinworm: the Sandbiter's shape, rust-dark, with blue Lifeblood veins showing through the hide."""
    t = Tex(64, 32, seed=2411)
    base = (150, 92, 66)
    vein = (40, 110, 235)
    def veins(n, x, y, w, h, shade):
        worm_hide(t, n, x, y, w, h, lit(base, shade), ring=2)
        for xx in range(x, x + w):
            yy = y + (xx * 3 + shade) % max(1, h)
            t.set(xx, yy, lit(vein, -(xx % 3) * 12))
    def head(n, x, y, w, h):
        veins(n, x, y, w, h, 0)
        if n == 'front':
            t.rect(x, y, x + w - 1, y + h - 1, lit(vein, -40))
            t.rect(x + 1, y + 1, x + w - 2, y + h - 2, (30, 6, 8))
            for xx in range(x, x + w, 2):
                t.set(xx, y, (236, 232, 214)); t.set(xx, y + h - 1, (236, 232, 214))
            for yy in range(y + 1, y + h - 1, 2):
                t.set(x, yy, (236, 232, 214)); t.set(x + w - 1, yy, (236, 232, 214))
    box(t, 0, 0, 6, 6, 5, head)
    box(t, 24, 0, 5, 5, 5, lambda n, x, y, w, h: veins(n, x, y, w, h, -6))
    box(t, 0, 12, 4, 4, 5, lambda n, x, y, w, h: veins(n, x, y, w, h, -12))
    box(t, 20, 12, 3, 3, 4, lambda n, x, y, w, h: veins(n, x, y, w, h, -18))
    t.save('entity/veinworm.png')


def lifeblood_vial(path='item/lifeblood_vial.png', fill=9, seed=2412):
    """A stoppered glass vial; the Lifeblood is a deep Water-of-Life blue with a pale cyan shimmer. fill = rows of liquid."""
    t = Tex(seed=seed)
    glass = (200, 220, 230)
    for y in range(4, 15):
        for x in range(5, 11):
            t.set(x, y, lit(glass, 10 - x), 150)
    for y in range(15 - fill, 15):
        for x in range(6, 10):
            gold = (x * 2 + y) % 9 == 0
            t.set(x, y, (150, 230, 255) if gold else lit((24, 64, 200), 12 - (y - (15 - fill)) * 3))
    t.rect(6, 2, 9, 3, (130, 90, 60))                     # cork
    t.rect(5, 4, 10, 4, lit(glass, 20))                   # lip
    t.set(6, 6, (245, 250, 255)); t.set(6, 7, (245, 250, 255))   # glare
    if fill >= 6:
        t.glow(7.5, 11, 3.5, (60, 170, 255), 0.25)
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save(path)


def lifeblood_serum():
    """A round flask: Lifeblood thinned with something clear and bright, a blue-cyan glow, wax seal."""
    t = Tex(seed=2414)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 10) ** 2) ** 0.5
            if d < 4.8:
                t.set(x, y, lit((30, 80, 215) if y > 8 else (90, 170, 245), int(14 - d * 3)))
    t.rect(6, 3, 9, 5, (200, 220, 230))                   # neck
    t.rect(6, 2, 9, 2, (30, 40, 120))                     # wax seal
    t.set(5, 8, (250, 250, 255)); t.set(5, 9, (250, 250, 255))
    t.glow(7.5, 10, 4.0, (140, 220, 255), 0.3)
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/lifeblood_serum.png')
    e = Tex(18, 18, seed=2415)
    for y in range(18):
        for x in range(18):
            d = ((x - 8.5) ** 2 + (y - 10) ** 2) ** 0.5
            if d < 5.5 or (abs(x - 8.5) < 2 and 2 <= y < 8):
                e.set(x, y, lit((30, 80, 215), int(10 - d * 3)))
    e.set(8, 9, (160, 230, 255)); e.set(9, 9, (160, 230, 255)); e.set(8, 10, (160, 230, 255))
    e.outline(-70)
    e.save('mob_effect/lifeblood.png')


def lifeblood_purifier():
    """A brass-framed glass tank of Lifeblood: blue core with cyan veins, a vent grille on top."""
    t = Tex(seed=2416)
    shaded_panel(t, 0, 0, 15, 15, (196, 150, 70), noise=4)
    for y in range(3, 13):
        for x in range(3, 13):
            t.set(x, y, lit((24, 64, 200), 10 - (y - 3) * 2 + (6 if (x + y * 2) % 9 == 0 else 0)))
    t.rect(3, 3, 12, 3, (210, 230, 240))                 # liquid line under the glass
    t.set(4, 5, (245, 250, 255)); t.set(4, 6, (245, 250, 255))
    t.save('block/lifeblood_purifier_side.png')
    t = Tex(seed=2417)
    shaded_panel(t, 0, 0, 15, 15, (196, 150, 70), noise=4)
    for y in range(4, 12, 2):
        t.rect(4, y, 11, y, (60, 30, 24))
    t.rect(7, 7, 8, 8, (60, 150, 255))
    t.save('block/lifeblood_purifier_top.png')


def dune_strider_entity():
    """Sandy hide with darker dune stripes, rust-red plates on the hump, dark hooves and a pale muzzle."""
    t = Tex(128, 64, seed=2501)
    hide = (206, 170, 112)
    def striped(n, x, y, w, h, base=hide):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, base, noise=6, grad=10, bevel=False)
        for xx in range(x, x + w):
            for yy in range(y, y + h):
                if (xx * 2 + yy * 3) % 11 == 0:
                    t.adjust(xx, yy, -26)
    box(t, 0, 0, 10, 9, 20, striped)
    def plates(n, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, (150, 74, 52), noise=5, grad=10, bevel=False)
        for yy in range(y, y + h, 3):
            t.rect(x, yy, x + w - 1, yy, (110, 50, 36))
    box(t, 32, 32, 6, 3, 12, plates)
    def leg(n, x, y, w, h):
        striped(n, x, y, w, h, lit(hide, -10))
        if n not in ('top', 'bottom'):
            t.rect(x, y + h - 3, x + w - 1, y + h - 1, (70, 52, 40))
        elif n == 'bottom':
            t.rect(x, y, x + w - 1, y + h - 1, (60, 44, 34))
    box(t, 64, 0, 3, 18, 3, leg)
    box(t, 80, 0, 4, 14, 4, lambda n, x, y, w, h: striped(n, x, y, w, h, lit(hide, 6)))
    def head(n, x, y, w, h):
        striped(n, x, y, w, h, lit(hide, 8))
        if n == 'front':
            t.rect(x, y + h - 2, x + w - 1, y + h - 1, (232, 214, 180))
            t.set(x + 1, y + h - 2, (60, 40, 30)); t.set(x + w - 2, y + h - 2, (60, 40, 30))
        if n in ('left', 'right'):
            t.set(x + 1, y + 1, (20, 20, 24)); t.set(x + 2, y + 1, (240, 230, 200))
    box(t, 0, 32, 5, 5, 8, head)
    box(t, 72, 32, 2, 2, 6, lambda n, x, y, w, h: striped(n, x, y, w, h, lit(hide, -16)))
    t.save('entity/dune_strider.png')


def goop_moth_entity():
    """Pale goop-white fuzz, wings dusted blue with two dark eye-spots each."""
    t = Tex(32, 32, seed=2502)
    box(t, 0, 0, 2, 2, 4, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, (236, 232, 222), noise=6, grad=6, bevel=False))
    t.rect(12, 0, 13, 2, (200, 220, 236))                 # feelers
    for v in (8, 14):
        for y in range(v, v + 12):
            for x in range(0, 18):
                d = abs(x - 9) / 9 + abs(y - (v + 6)) / 8
                if d < 1.2:
                    t.set(x, y, lit((214, 230, 244), int(10 - d * 24)))
        t.set(4, v + 6, (40, 50, 70)); t.set(14, v + 6, (40, 50, 70))
        t.set(5, v + 5, (150, 190, 230)); t.set(13, v + 5, (150, 190, 230))
    t.save('entity/goop_moth.png')


def company_parcel():
    """A cardboard box with company-blue tape and a white address label."""
    t = Tex(seed=2503)
    shaded_panel(t, 2, 4, 13, 13, (184, 140, 92), noise=5, grad=8)
    t.rect(2, 4, 13, 6, (204, 160, 108))                  # lid
    t.rect(7, 4, 8, 13, COMPANY)                          # tape
    t.rect(3, 8, 6, 10, (240, 236, 226))                  # label
    t.rect(4, 9, 5, 9, (90, 90, 100))
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/company_parcel.png')


GOOP_WHITE = (236, 232, 222)


def nest_queen_entity():
    """Bloated goop-white abdomen veined lilac, a darker chitin thorax and head, black mandibles."""
    t = Tex(128, 64, seed=2504)
    def abdomen(n, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, GOOP_WHITE, noise=7, grad=12, bevel=False)
        for xx in range(x, x + w):
            yy = y + (xx * 5 + (xx // 3)) % max(1, h)
            t.set(xx, yy, (190, 160, 214))
        for xx in range(x + 2, x + w - 2, 5):
            for yy in range(y + 2, y + h - 2, 6):
                t.set(xx, yy, (250, 248, 240)); t.set(xx + 1, yy, (214, 200, 230))
    box(t, 0, 0, 18, 14, 20, abdomen)
    box(t, 76, 0, 10, 3, 12, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, (210, 190, 226), noise=6, grad=6, bevel=False))
    chitin = (120, 104, 132)
    box(t, 0, 34, 12, 9, 10, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, chitin, noise=6, grad=10, bevel=False))
    def head(n, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, lit(chitin, -10), noise=6, grad=10, bevel=False)
        if n == 'front':
            for ex in (x + 1, x + w - 3):
                t.rect(ex, y + 2, ex + 1, y + 3, (240, 220, 120))
    box(t, 44, 34, 9, 8, 7, head)
    box(t, 76, 16, 2, 2, 6, lambda n, x, y, w, h: t.rect(x, y, x + w - 1, y + h - 1, (40, 34, 44)))
    box(t, 96, 16, 8, 2, 2, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, lit(chitin, -20), noise=4, grad=4, bevel=False))
    t.save('entity/nest_queen.png')


def egg_sac_entity():
    """A translucent-looking goop lump with a dark shape curled inside."""
    t = Tex(64, 64, seed=2505)
    def sac(n, x, y, w, h):
        shaded_panel(t, x, y, x + w - 1, y + h - 1, (226, 220, 236), noise=8, grad=10, bevel=False)
        if n in ('front', 'back', 'left', 'right'):
            cx, cy = x + w // 2, y + h // 2
            for yy in range(cy - 2, cy + 2):
                for xx in range(cx - 3, cx + 2):
                    t.set(xx, yy, (150, 130, 170))
    box(t, 0, 0, 12, 11, 12, sac)
    box(t, 0, 24, 8, 3, 8, lambda n, x, y, w, h: shaded_panel(t, x, y, x + w - 1, y + h - 1, (240, 236, 246), noise=6, grad=6, bevel=False))
    t.save('entity/egg_sac.png')


def nest_queen_items():
    t = Tex(seed=2506)                                    # Nest Bait: a goop ball with an egg pressed in
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 8.5) ** 2) ** 0.5
            if d < 5.5:
                t.set(x, y, lit(GOOP_WHITE, int(10 - d * 3)))
    t.rect(6, 6, 9, 10, (226, 206, 160)); t.rect(7, 5, 8, 5, (226, 206, 160))
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/nest_bait.png')
    t = Tex(seed=2507)                                    # Queen's Jelly: a lilac jelly blob, glossy
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) / 6) ** 2 + ((y - 9.5) / 4.5) ** 2
            if d < 1:
                t.set(x, y, lit((200, 160, 230), int(16 - d * 30)))
    t.set(5, 7, (250, 245, 255)); t.set(6, 7, (250, 245, 255))
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/queens_jelly.png')
    t = Tex(seed=2508)                                    # Hive Heart: a gold-set lilac heart
    heart = ["..XX..XX..", ".XXXXXXXX.", "XXXXXXXXXX", "XXXXXXXXXX", ".XXXXXXXX.", "..XXXXXX..", "...XXXX...", "....XX...."]
    for j, row in enumerate(heart):
        for i, c in enumerate(row):
            if c == 'X':
                t.set(3 + i, 4 + j, lit((200, 150, 230), 12 - j * 3))
    t.rect(7, 1, 8, 3, (220, 180, 70))
    t.set(6, 6, (250, 245, 255))
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/hive_heart.png')


def chairman_entity():
    """The Chairman: navy pinstripe three-piece, gold tie and signet, silver hair swept back, a red pocket square."""
    p = Person(2509)
    skin, hair, suit, shirt, tie = (214, 172, 140), (196, 196, 204), (30, 38, 64), (244, 244, 240), (212, 170, 60)
    draw_head(p, skin, hair, 'slick', eyes='normal', iris=(60, 70, 90), mouth='thin')
    F = 'front'
    p.fill('body', suit, 'wool')
    for j in range(0, 12):
        for i in (1, 6):
            p.adj('body', F, i, j, 14)                       # pinstripes
    for j in range(0, 6):
        for i in (3, 4):
            p.px('body', F, i, j, lit(shirt, -j * 2))
    for j in range(1, 9):
        p.px('body', F, 3, j, lit(tie, 6 - j)); p.px('body', F, 4, j, lit(tie, -j))
    for j in range(0, 12):
        p.adj('body', F, 2, j, 10 if j < 6 else -4); p.adj('body', F, 5, j, 6 if j < 6 else -8)
    p.px('body', F, 6, 2, (200, 40, 40)); p.px('body', F, 6, 3, (170, 30, 30))   # pocket square
    for part in ('rarm', 'larm'):
        p.fill(part, suit, 'wool')
        draw_hands(p, part, skin, cuff=lit(shirt, -4), cuff_row=9)
    p.px('rarm', 'front', 1, 10, (230, 190, 70))             # the signet
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, lit(suit, -4))
        draw_shoes(p, part, (20, 18, 18))
    p.save('entity/chairman.png')
    t = Tex(seed=2510)                                        # the signet ring icon
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 9.5) ** 2) ** 0.5
            if 3.0 <= d < 5.0:
                t.set(x, y, lit((220, 178, 64), int(14 - (y - 4) * 3)))
    t.rect(5, 3, 10, 6, (220, 178, 64)); t.rect(6, 4, 9, 5, (30, 38, 64))     # the seal
    t.set(7, 4, (220, 178, 64))
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/chairmans_signet.png')


def auditor_general_entity():
    """The Auditor General: charcoal suit, red armband, grey hair in a severe part, half-moon glasses."""
    p = Person(2520)
    skin, hair, suit, shirt, red = (200, 160, 130), (120, 120, 126), (46, 46, 50), (236, 236, 230), (190, 30, 30)
    draw_head(p, skin, hair, 'slick', eyes='normal', iris=(50, 50, 50), mouth='thin')
    F = 'front'
    for i in (1, 2, 5, 6):
        p.px('head', F, i, 4, (30, 30, 30))                 # glasses rims
    p.fill('body', suit, 'wool')
    for j in range(0, 6):
        for i in (3, 4):
            p.px('body', F, i, j, lit(shirt, -j * 2))
    for j in range(1, 8):
        p.px('body', F, 3, j, (24, 24, 28)); p.px('body', F, 4, j, (18, 18, 22))   # black tie
    for part in ('rarm', 'larm'):
        p.fill(part, suit, 'wool')
        draw_hands(p, part, skin, cuff=lit(shirt, -4), cuff_row=9)
    for side in ('front', 'back', 'left', 'right'):
        for i in range(4):
            p.px('larm', side, i, 3, red); p.px('larm', side, i, 4, lit(red, -14))   # the armband
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, lit(suit, -6))
        draw_shoes(p, part, (16, 14, 14))
    p.save('entity/auditor_general.png')
    t = Tex(seed=2521)                                        # Falsified Expense Report: a form with a red stamp
    t.rect(3, 1, 12, 14, (236, 232, 218))
    for y in (4, 6, 8, 10):
        t.rect(5, y, 10, y, (150, 150, 160))
    t.rect(8, 10, 12, 13, (196, 40, 40)); t.rect(9, 11, 11, 12, (236, 232, 218))
    t.light_from_top_left(10, -16)
    t.outline(-90)
    t.save('item/falsified_expense_report.png')


def lifeblood_textures():
    veinworm_entity()
    lifeblood_vial()
    lifeblood_vial('item/partial_lifeblood_vial.png', 3, 2413)
    lifeblood_serum()
    lifeblood_purifier()
    dune_strider_entity()
    goop_moth_entity()
    company_parcel()
    nest_queen_entity()
    egg_sac_entity()
    nest_queen_items()
    chairman_entity()
    auditor_general_entity()


def round24():
    crystal_ball_block()
    prescience_crystal()
    elder_worm_entity()
    sandbiter_entity()
    elder_worm_tooth()
    wormtooth_blade()
    sandwalker_charm()
    thumper_textures()


def main():
    for f in (terminal_side, terminal_top, desk_computer_front, hiring_terminal_front, goop_dispenser_front,
              goop_block, filing_cabinet_front, filing_cabinet_side, filing_cabinet_top, elevator_top,
              elevator_side, inbox_chute_front, reclamation_unit_front, reclamation_unit_top, synthesizer_front, synthesizer_front_on,
              synthesizer_top, company_scanner_front, company_scanner_top,
              company_goop, goop_blob, company_pager, keycard_item, guard_bolt, speeder_item, pocket_computer,
              pocket_scanner, speeder_entity, cargo_ship_entity, guard_entity):
        f()
    keycard_reader(False)
    keycard_reader(True)
    pad_top('transit_pad_top', TEAL, transit_icon)
    pad_top('desk_pad_top', COMPANY, desk_icon)
    pad_top('transit_pad_private_top', PRIVATE_BLUE, private_icon)
    for fill in range(5):
        goop_canister_side(fill)
    goop_canister_top()
    privacy_module()
    temporal_reassembler()
    signal_jammer_side(False)
    signal_jammer_side(True)
    signal_jammer_top(False)
    signal_jammer_top(True)
    signal_jammer_bottom()
    for f in (detector_module, enriched_goop, company_camera_front, company_camera_side, company_camera_top,
              company_bookshelf, company_bookshelf_top, goop_enricher_side, goop_enricher_top,
              territory_terminal_front, partnership_charter, key_to_the_village, guard_post_side, guard_post_top,
              vending_machine_front, vending_machine_side, guard_contract, branch_charter, eotm_plaque, energy_bar,
              goop_gummies, mystery_meat, goop_sushi, goop_smoothie, goop_pie, field_drone_parts):
        f()
    goop_enricher_front(False)
    goop_enricher_front(True)
    cup(58, 'coffee', (40, 40, 44))
    cup(59, 'decaf', (60, 160, 90))
    for f in (access_terminal_front, access_terminal_side, carrier_entity, freighter_entity, carrier_item, freighter_item):
        f()
    for f in (maintenance_desk_front, maintenance_desk_side, maintenance_desk_top, drop_box_front, drop_box_side,
              drop_box_top, tenure_goop):
        f()
    for f in (employee_handbook, round10, round11, round12, round12b, round13, round14, round15, round15_union, round16, round17, round18, round19, round20, round21, round22_blocks, round22_models, round23, round23b, round24, lifeblood_textures):
        f()
    print('textures written to', os.path.normpath(ROOT))



# ------------------------------------------------------------------ round 26: base security, Hostile Takeover
ENRICHED_ALLOY = (150, 182, 214)
LIFE_BLUE = (30, 80, 215)


def alloy_plates(t, base, sheen, seed_off=0):
    for x0, y0 in ((0, 0), (8, 0), (0, 8), (8, 8)):
        shaded_panel(t, x0, y0, x0 + 7, y0 + 7, base, noise=3, grad=10, bevel=True, brushed=True)
        t.set(x0 + 1, y0 + 1, lit(base, 40)); t.set(x0 + 6, y0 + 6, lit(base, -40))
    for i in range(16):
        t.blend(i, 15 - i, sheen, 0.35)
        if 15 - i - 1 >= 0:
            t.blend(i, 14 - i, sheen, 0.18)


def enriched_alloy_block():
    """Alloy plates gone blue-steel from enriched goop, with glowing seams where the plates meet."""
    t = Tex(seed=2601)
    alloy_plates(t, ENRICHED_ALLOY, (120, 220, 255))
    for i in range(16):
        for x, y in ((7, i), (8, i), (i, 7), (i, 8)):
            t.set(x, y, lit(TEAL, -10 - (i % 4) * 6))
    t.glow(7.5, 7.5, 3.0, (160, 255, 250), 0.3)
    t.save('block/enriched_company_alloy_block.png')


def alloy_glass(name, frame, tint):
    """Armoured glass: a riveted alloy frame round a thick, faintly tinted pane with a diagonal glare."""
    t = Tex(seed=2602 + len(name))
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            t.set(x, y, lit(frame, 10 - (x + y) // 3) if edge else tint, 255 if edge else 70)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.set(x, y, lit(frame, -30))
    for i in range(3, 9):
        t.set(i, 11 - i, (240, 250, 255), 150)
        t.set(i + 1, 11 - i, (240, 250, 255), 90)
    t.save('block/%s.png' % name)


def company_door():
    """A heavy alloy door: four plates on the bottom half, a slit of armoured glass and a card reader up top."""
    for half in ('bottom', 'top'):
        t = Tex(seed=2610 + len(half))
        for y in range(16):
            for x in range(16):
                t.set(x, y, lit(ALLOY, 8 - y // 2 + t.rng.choice((0, 1, -1))))
        t.inset(1, 1, 14, 14, hi=14, lo=-24)
        if half == 'top':
            t.rect(4, 3, 11, 9, (150, 190, 215))
            t.inset(4, 3, 11, 9, hi=-20, lo=20)
            t.set(5, 4, (240, 250, 255)); t.set(6, 5, (240, 250, 255))
            t.rect(12, 11, 13, 14, (40, 44, 52)); t.set(12, 12, (80, 220, 120))      # reader
        else:
            t.rect(3, 3, 12, 6, lit(ALLOY, -12)); t.rect(3, 9, 12, 12, lit(ALLOY, -12))
            t.rect(12, 0, 13, 2, (40, 44, 52))
        for y in range(16):
            t.set(0, y, lit(COMPANY_DARK, -10)); t.set(15, y, lit(COMPANY_DARK, 0))
        t.save('block/company_door_%s.png' % half)
    i = Tex(seed=2612)
    for y in range(1, 16):
        for x in range(4, 12):
            i.set(x, y, lit(ALLOY, 10 - y))
    i.rect(5, 2, 10, 5, (150, 190, 215)); i.set(5, 2, (240, 250, 255))
    i.rect(5, 8, 10, 9, lit(ALLOY, -14)); i.rect(5, 11, 10, 13, lit(ALLOY, -14))
    i.set(10, 7, (80, 220, 120))
    i.light_from_top_left(14, -18)
    i.outline(-80)
    i.save('item/company_door.png')


def harmony_projector():
    """A squat alloy pylon with a lens on top that glows Lifeblood blue while the field is up."""
    side = casing(2620, ALLOY, brushed=True)
    for y in range(3, 13):
        side.set(7, y, lit(LIFE_BLUE, 20 - y * 2)); side.set(8, y, lit(LIFE_BLUE, 10 - y * 2))
    side.rect(3, 12, 12, 13, (40, 44, 52))
    side.save('block/harmony_projector_side.png')
    for name, on in (('harmony_projector_top', False), ('harmony_projector_top_on', True)):
        t = casing(2621, ALLOY, brushed=True)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 6:
                    t.set(x, y, lit((90, 170, 255) if on else (60, 70, 90), 30 - int(d * 8)))
        if on:
            t.glow(7.5, 7.5, 4, (200, 240, 255), 0.4)
        t.save('block/%s.png' % name)


def demolition_charge():
    """A red demolition block: banded charge cylinders, hazard tape and a timer face on top."""
    side = Tex(seed=2630)
    for x in range(16):
        for y in range(16):
            side.set(x, y, lit((180, 40, 36), 10 - (x % 4) * 6))
    for x in range(16):
        for y in (2, 13):
            side.set(x, y, HAZARD if (x + y) % 4 < 2 else (26, 26, 30))
    side.save('block/demolition_charge_side.png')
    for name, digits in (('demolition_charge_top', (60, 70, 60)), ('demolition_charge_top_armed', (255, 70, 50))):
        t = casing(2631, GOOP_SHAFT)
        t.rect(3, 5, 12, 10, (20, 20, 22))
        for x in (4, 5, 7, 8, 10, 11):
            t.set(x, 7, digits); t.set(x, 8, digits)
        t.save('block/%s.png' % name)


def access_card():
    """A plain white door card with a company-blue stripe and a magnetic strip."""
    t = Tex(seed=2640)
    for y in range(4, 13):
        for x in range(1, 15):
            if (x, y) in ((1, 4), (14, 4), (1, 12), (14, 12)):
                continue
            t.set(x, y, lit((236, 238, 242), 6 - (y - 4) * 2))
    for x in range(1, 15):
        t.set(x, 9, (30, 30, 34)); t.set(x, 10, (44, 44, 50))
    t.rect(2, 5, 6, 6, COMPANY)
    t.light_from_top_left(14, -18)
    t.outline(-90)
    t.save('item/access_card.png')


def override_tablet():
    """A ruggedised tablet: graphite bumpers, a green terminal screen scrolling code, a cable jack."""
    t = Tex(seed=2641)
    t.rect(2, 1, 13, 14, lit(GOOP_SHAFT, 6))
    t.rect(3, 2, 12, 12, (14, 30, 18))
    for y in range(3, 12, 2):
        for x in range(4, 4 + t.rng.randint(3, 8)):
            t.set(x, y, (80, 230, 110))
    t.set(7, 13, (90, 96, 110)); t.set(8, 13, (90, 96, 110))
    t.rect(13, 6, 14, 8, HAZARD)
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/override_tablet.png')


def alloy_solvent():
    """A stoppered hazard flask of bubbling acid-green solvent."""
    t = Tex(seed=2642)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 10)
            if d < 4.8:
                t.set(x, y, lit((150, 235, 60) if y > 8 else (200, 220, 230), int(14 - d * 3)))
    t.rect(6, 3, 9, 5, (200, 220, 230)); t.rect(6, 2, 9, 2, HAZARD)
    for x, y in ((6, 11), (9, 10), (8, 12)):
        t.set(x, y, (230, 255, 170))
    t.glow(7.5, 10, 4.0, (180, 255, 90), 0.25)
    t.light_from_top_left(14, -20)
    t.outline(-90)
    t.save('item/alloy_solvent.png')


def hostile_takeover():
    """A long straight blade of blue-steel alloy with a Lifeblood-blue core, a wide guard and a graphite grip."""
    t = Tex(seed=2643)
    for i in range(11):
        x, y = 4 + i, 11 - i
        t.set(x, y, lit(ENRICHED_ALLOY, 14 - i))
        t.set(x - 1, y, lit(LIFE_BLUE, 10 - i))
        t.set(x, y + 1, lit(ENRICHED_ALLOY, -10 - i))
    t.set(14, 0, (240, 250, 255)); t.set(15, 0, (200, 230, 255))
    for i in range(-2, 3):
        t.set(4 + i, 11 + i, lit(GOOP_PEARL, -abs(i) * 10))              # guard
    for i in range(3):
        t.set(2 - i + 1, 13 + i - 1, lit(GOOP_SHAFT, 10 - i * 4))
        t.set(3 - i + 1, 13 + i - 1, lit(GOOP_SHAFT, -i * 4))
    t.set(1, 14, (90, 170, 255))                                         # pommel
    t.light_from_top_left(18, -22)
    for i in range(0, 11, 2):
        t.glow(3.5 + i, 11.5 - i, 1.4, (90, 170, 255), 0.12)
    t.outline(-80)
    t.save('item/hostile_takeover.png')



def worn_gear():
    """Worn-on-body layer: Deflector Belt (graphite with a teal emitter line), its glowing buckle, the Pedometer, and
    the chest pins (ID Badge, Community Liaison Pin, Dosimeter, Hazmat)."""
    t = Tex(32, 32, seed=2650)
    for y in range(0, 6):
        for x in range(0, 24):
            t.set(x, y, lit(GOOP_SHAFT, 10 - y * 3 + t.rng.choice((0, 2, -2))))
    for x in range(0, 24):
        t.set(x, 4 if x < 12 else 3, lit(TEAL, -10))                     # emitter line round the waist
    for y in range(8, 12):
        for x in range(0, 8):
            t.set(x, y, lit(TEAL, 30 - (y - 8) * 10))
    t.set(2, 9, (230, 255, 252)); t.set(3, 9, (230, 255, 252))
    for y in range(8, 12):
        for x in range(10, 16):
            t.set(x, y, (60, 64, 72))
    t.set(12, 9, (120, 230, 140)); t.set(13, 9, (120, 230, 140))
    for y in range(12, 16):
        for x in range(0, 5):
            t.set(x, y, (236, 238, 242) if y > 12 else COMPANY)
        for x in range(6, 10):
            t.set(x, y, lit((220, 184, 74), 10 - (y - 12) * 6))
        for x in range(12, 17):
            t.set(x, y, HAZARD if (x + y) % 3 else (26, 26, 30))
        for x in range(18, 22):
            t.set(x, y, lit((90, 200, 80), 10 - (y - 12) * 6))
    t.save('entity/worn_gear.png')

def round26():
    enriched_alloy_block()
    alloy_glass('company_alloy_glass', ALLOY, (190, 220, 235))
    alloy_glass('enriched_company_alloy_glass', ENRICHED_ALLOY, (120, 190, 240))
    company_door()
    harmony_projector()
    demolition_charge()
    access_card()
    override_tablet()
    alloy_solvent()
    hostile_takeover()
    worn_gear()


# ---------------------------------------------------------------------------------------------- round 27: the two places

WALLPAPER = (206, 186, 110)


def overtime_blocks():
    """The Overtime's own blocks: mustard wallpaper, damp carpet, ceiling tiles, a humming light panel."""
    t = Tex(seed=2701)                                        # wallpaper: faint vertical stripes, water stains
    for y in range(16):
        for x in range(16):
            d = 6 if x % 4 == 0 else (-3 if x % 4 == 2 else 0)
            t.set(x, y, lit(WALLPAPER, d + t.rng.choice((0, 0, 1, -1, -2))))
    for x in range(16):
        for y in range(12 + t.rng.randint(0, 2), 16):
            t.adjust(x, y, -10 - (y - 12) * 2)                # the damp rising from the carpet
    for _ in range(3):
        cx, cy = t.rng.randint(1, 14), t.rng.randint(1, 9)
        t.adjust(cx, cy, -14); t.adjust(cx + 1 if cx < 15 else cx, cy, -8)
    t.save('block/overtime_wallpaper.png')
    c = Tex(seed=2702)                                        # carpet: tight loops, darker wet patches
    base = (150, 132, 78)
    for y in range(16):
        for x in range(16):
            c.set(x, y, lit(base, (4 if (x + y) % 2 == 0 else -3) + c.rng.choice((0, 0, 2, -2, -4))))
    for _ in range(2):
        cx, cy, r = c.rng.randint(2, 13), c.rng.randint(2, 13), c.rng.randint(2, 4)
        for y in range(16):
            for x in range(16):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                    c.adjust(x, y, -16)
    c.save('block/damp_carpet.png')
    k = Tex(seed=2703)                                        # ceiling tile: speckled, a recessed grid
    for y in range(16):
        for x in range(16):
            k.set(x, y, lit((214, 208, 190), k.rng.choice((0, 0, 0, -6, -10, 3))))
    for i in range(16):
        k.set(i, 0, (160, 156, 146)); k.set(0, i, (160, 156, 146))
        k.set(i, 15, (190, 186, 174)); k.set(15, i, (190, 186, 174))
    k.save('block/acoustic_ceiling_tile.png')
    f = Tex(seed=2704)                                        # light panel: a prismatic diffuser in a metal frame
    for y in range(16):
        for x in range(16):
            f.set(x, y, (252, 252, 238) if (x + y) % 3 else (236, 238, 226))
    for i in range(16):
        f.set(i, 0, (180, 180, 176)); f.set(0, i, (180, 180, 176)); f.set(i, 15, (150, 150, 146)); f.set(15, i, (150, 150, 146))
    for i in range(1, 15):
        f.set(i, 7, (226, 228, 214)); f.set(i, 8, (226, 228, 214))
    f.save('block/fluorescent_panel.png')


def exit_door():
    """A plain grey fire door; up top, a wired-glass panel under a red EXIT sign."""
    grey = (128, 132, 136)
    for half in ('bottom', 'top'):
        t = Tex(seed=2710 + len(half))
        for y in range(16):
            for x in range(16):
                t.set(x, y, lit(grey, 6 - y // 3 + t.rng.choice((0, 1, -1))))
        t.inset(1, 1, 14, 14, hi=10, lo=-20)
        if half == 'top':
            t.rect(2, 1, 13, 4, (150, 20, 20))                # EXIT
            for x, y in ((3, 2), (3, 3), (4, 2), (6, 2), (7, 3), (6, 3), (7, 2), (9, 2), (9, 3), (11, 2), (12, 2), (11, 3)):
                t.set(x, y, (255, 120, 110))
            t.rect(4, 7, 11, 13, (170, 190, 196))
            for x in range(4, 12):
                for y in range(7, 14):
                    if (x + y) % 3 == 0:
                        t.set(x, y, (140, 150, 154))      # wired glass
        else:
            t.rect(2, 3, 13, 4, (90, 92, 96)); t.rect(11, 2, 12, 5, (60, 62, 66))   # push bar
        for y in range(16):
            t.set(0, y, (70, 72, 76)); t.set(15, y, (90, 92, 96))
        t.save('block/exit_door_%s.png' % half)
    i = Tex(seed=2712)
    for y in range(2, 16):
        for x in range(4, 12):
            i.set(x, y, lit(grey, 8 - y))
    i.rect(4, 0, 11, 2, (190, 30, 30)); i.set(5, 1, (255, 140, 130)); i.set(7, 1, (255, 140, 130)); i.set(9, 1, (255, 140, 130))
    i.rect(5, 4, 10, 7, (170, 190, 196))
    i.rect(5, 10, 10, 10, (80, 82, 86))
    i.light_from_top_left(12, -16)
    i.outline(-80)
    i.save('item/exit_door.png')


def place_items():
    """Overtime Slip, Custodian's Keyring, Floor Plan, Home Office Transfer Request, Bond and Record."""
    t = Tex(seed=2720)                                        # a yellow carbon-copy slip, signed
    t.rect(3, 2, 12, 13, (236, 214, 120))
    for y in (4, 6, 8):
        t.rect(5, y, 10, y, (170, 150, 80))
    for x in range(5, 11):
        t.set(x, 11 - (x % 2), (40, 50, 110))
    t.light_from_top_left(10, -16); t.outline(-90)
    t.save('item/overtime_slip.png')
    k = Tex(seed=2721)                                        # a ring of keys
    for a in range(0, 360, 20):
        x, y = 6 + round(3.2 * math.cos(math.radians(a))), 5 + round(3.2 * math.sin(math.radians(a)))
        k.set(x, y, (170, 170, 176))
    for n, (x0, c) in enumerate(((5, (200, 170, 60)), (8, (176, 176, 182)), (10, (150, 120, 60)))):
        for y in range(8, 14 - n):
            k.set(x0, y, lit(c, 10 - y)); k.set(x0 + 1, y, lit(c, -y))
        k.set(x0 + 1, 13 - n, lit(c, -10)); k.set(x0 + 2, 12 - n, lit(c, -14))
    k.light_from_top_left(12, -18); k.outline(-90)
    k.save('item/custodians_keyring.png')
    f = Tex(seed=2722)                                        # a blueprint folded in thirds
    f.rect(2, 3, 13, 12, (60, 96, 170))
    for x in range(3, 13, 3):
        for y in range(4, 12):
            f.set(x, y, (180, 206, 240))
    for y in range(4, 12, 3):
        for x in range(3, 13):
            f.set(x, y, (180, 206, 240))
    f.set(11, 5, (230, 60, 50)); f.set(6, 6, (230, 60, 50))
    f.light_from_top_left(10, -16); f.outline(-90)
    f.save('item/floor_plan.png')
    h = Tex(seed=2723)                                        # a sealed transfer request: red wax, a goop-white ribbon
    h.rect(3, 1, 12, 14, (226, 220, 204))
    for y in (3, 5, 7):
        h.rect(5, y, 10, y, (120, 110, 100))
    for y in range(1, 15):
        h.set(7, y, (250, 250, 244)); h.set(8, y, (232, 232, 226))
    h.rect(6, 10, 9, 13, (150, 20, 24)); h.set(7, 11, (200, 60, 60))
    h.light_from_top_left(12, -16); h.outline(-90)
    h.save('item/home_transfer.png')
    b = Tex(seed=2724)                                        # an old engraved bond certificate
    b.rect(1, 3, 14, 12, (214, 200, 160))
    for i in range(1, 15):
        b.set(i, 3, (120, 96, 60)); b.set(i, 12, (120, 96, 60))
    for j in range(3, 13):
        b.set(1, j, (120, 96, 60)); b.set(14, j, (120, 96, 60))
    for x in range(5, 11):
        for y in range(5, 10):
            if (x - 7.5) ** 2 + (y - 7) ** 2 <= 6:
                b.set(x, y, (150, 120, 70))
    b.set(7, 7, (226, 210, 160)); b.set(8, 7, (226, 210, 160))
    b.light_from_top_left(10, -14); b.outline(-90)
    b.save('item/home_office_bond.png')
    r = Tex(seed=2725)                                        # a scorched page
    r.rect(3, 1, 12, 14, (200, 192, 170))
    for y in (3, 5, 7, 9, 11):
        r.rect(4, y, 4 + r.rng.randint(4, 7), y, (90, 84, 76))
    for x in range(3, 13):
        r.adjust(x, 14, -50); r.adjust(x, 13, -20 if x % 2 else -34)
    r.set(12, 1, (0, 0, 0), 0); r.set(11, 1, (120, 100, 80))
    r.light_from_top_left(10, -14); r.outline(-90)
    r.save('item/home_record.png')


def night_custodian_entity():
    """The Night Custodian: grey coveralls, a tool belt, a cap, and no face at all."""
    p = Person(2730)
    skin, hair, overall = (206, 204, 198), (60, 60, 64), (92, 98, 104)
    draw_head(p, skin, hair, 'short', eyes='normal', iris=(206, 204, 198), mouth='thin')
    for i in range(8):
        for j in range(2, 8):
            p.px('head', 'front', i, j, lit(skin, -j))        # smooth it over: nothing there
    for f in ('front', 'left', 'right', 'back'):
        for i in range(8):
            p.px('head', f, i, 0, (54, 64, 80)); p.px('head', f, i, 1, (44, 54, 70))   # cap
    for i in range(1, 7):
        p.px('head', 'front', i, 2, (38, 46, 60))             # the brim
    p.fill('body', overall, 'denim')
    for side in ('front', 'back', 'left', 'right'):
        for i in range(8 if side in ('front', 'back') else 4):
            p.px('body', side, i, 8, (60, 46, 30)); p.px('body', side, i, 9, (50, 38, 24))  # tool belt
    p.px('body', 'front', 2, 8, (200, 170, 60)); p.px('body', 'front', 5, 9, (170, 170, 176))   # keys
    for part in ('rarm', 'larm'):
        p.fill(part, overall, 'denim')
        draw_hands(p, part, skin, glove=(150, 150, 150))
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, lit(overall, -6), mat='denim')
        draw_shoes(p, part, (30, 28, 26))
    p.save('entity/night_custodian.png')


def last_shareholder_entity():
    """The Last Shareholder: a pinstripe suit gone grey, goop through and through, white goop eyes, a dead red tie."""
    p = Person(2731)
    skin, hair, suit, shirt, tie = (226, 222, 210), (236, 234, 226), (70, 72, 78), (210, 206, 196), (110, 40, 40)
    draw_head(p, skin, hair, 'slick', eyes='goop', mouth='thin', sunken=True)
    F = 'front'
    p.fill('body', suit, 'wool')
    for j in range(12):
        for i in (1, 6):
            p.adj('body', F, i, j, 12)
    for j in range(0, 6):
        for i in (3, 4):
            p.px('body', F, i, j, lit(shirt, -j * 2))
    for j in range(1, 9):
        p.px('body', F, 3, j, lit(tie, 6 - j)); p.px('body', F, 4, j, lit(tie, -j))
    for j in range(6, 12):                                    # goop seeping through the jacket
        for i in range(8):
            if p.rng.random() < 0.25 + (j - 6) * 0.08:
                p.px('body', F, i, j, lit((240, 238, 230), p.rng.choice((0, -6, -12))))
    for part in ('rarm', 'larm'):
        p.fill(part, suit, 'wool')
        draw_hands(p, part, skin, cuff=lit(shirt, -8), cuff_row=9)
    for part in ('rleg', 'lleg'):
        draw_trousers(p, part, lit(suit, -6))
        draw_shoes(p, part, (40, 36, 34))
    p.save('entity/last_shareholder.png')


def round27():
    overtime_blocks()
    exit_door()
    place_items()
    night_custodian_entity()
    last_shareholder_entity()

# ------------------------------------------------------------------ round 28: Home's goop villagers
GOOP_VILLAGER_BOXES = [('head', 0, 0, 8, 10, 8), ('nose', 24, 0, 2, 4, 2), ('body', 16, 20, 8, 12, 6),
                       ('robe', 0, 38, 8, 20, 6), ('arms', 44, 22, 4, 8, 4), ('armbar', 40, 38, 8, 4, 4),
                       ('shin', 0, 22, 4, 12, 4)]


def goop_villager():
    """A villager the goop took slowly: the brown robe still shows in torn places, the face is gone smooth."""
    skin, robe = (150, 118, 92), (104, 82, 62)

    def extra(t, rng):
        _face(t, 0, 0, 8, [(1, 3), (2, 3), (5, 3), (6, 3)], (60, 58, 66))          # a heavy brow
        _face(t, 0, 0, 8, [(1, 4), (2, 4), (5, 4), (6, 4)], SOCKET)
        _face(t, 0, 0, 8, [(1, 5), (6, 5)], lit(GOOP, -36))
        _face(t, 0, 0, 8, [(3, 8), (4, 8)], lit(GOOP, -30))                        # a mouth that doesn't open
    goop_coat('goop_villager', GOOP_VILLAGER_BOXES, skin, 2801, cover=0.66, holes_n=100, extra=extra, size=(64, 64),
              parts_under={'body': robe, 'robe': robe, 'shin': robe, 'arms': robe, 'armbar': robe})
    _goopified_eyes('goop_villager_eyes', (64, 64), 0, 0, 8, [(2, 4), (5, 4)], [(1, 4), (6, 4)])


def round28():
    goop_villager()



def pale_crops():
    """Round 28b: pale wheat (four growth stages), its seeds and bulbs, and the Company Credit Card."""
    stalk, bulb = (214, 218, 222), (246, 246, 242)
    for stage in range(4):
        t = Tex(seed=2850 + stage)
        height = 4 + stage * 3
        for x in (2, 5, 8, 11, 14):
            top = 16 - height - t.rng.randint(0, 2)
            for y in range(top, 16):
                t.set(x, y, lit(stalk, -(y - top) * 3 + t.rng.randint(-4, 4)))
                if t.rng.random() < 0.25 and y < 14:
                    t.set(x + (1 if x < 14 else -1), y, lit(stalk, -20))         # a limp leaf
            if stage >= 2:                                                       # the bulbs that came instead of grain
                for dy in range(stage - 1):
                    t.set(x, top + dy, lit(bulb, -dy * 6))
                    if x < 15: t.set(x + 1, top + dy, lit(bulb, -10 - dy * 6))
                for vy in range(top, top + stage - 1):
                    if t.rng.random() < 0.4: t.set(x, vy, (150, 172, 200))          # a blue-grey vein
        t.save('block/pale_wheat_stage%d.png' % stage)
    sd = Tex(seed=2860)                                                          # pale seeds: white, slightly glossy
    for (x, y) in ((5, 6), (9, 5), (7, 9), (10, 10), (4, 11), (12, 8)):
        sd.set(x, y, (236, 238, 240)); sd.set(x + 1, y, (206, 212, 222)); sd.set(x, y + 1, (190, 198, 212))
    sd.outline(-90)
    sd.save('item/pale_seeds.png')
    bl = Tex(seed=2861)                                                          # a soft white bulb with a vein, on a stub
    for y in range(3, 14):
        for x in range(3, 13):
            if (x - 7.5) ** 2 / 20 + (y - 8.5) ** 2 / 28 <= 1:
                bl.set(x, y, lit(bulb, -int((x - 4) * 2.2 + (y - 3) * 1.6)))
    for y in range(5, 12):
        bl.set(6 + (y % 2), y, (160, 182, 210))
    bl.rect(7, 1, 8, 3, (150, 156, 150))
    bl.light_from_top_left(12, -14); bl.outline(-90)
    bl.save('item/pale_bulb.png')
    c = Tex(seed=2862)                                                           # a black company card, gold chip, worn
    c.rect(1, 4, 14, 12, (34, 36, 44))
    c.rect(3, 6, 5, 8, (220, 180, 70)); c.set(4, 7, (170, 130, 40))
    c.rect(3, 10, 12, 10, (120, 124, 136))
    c.rect(10, 5, 13, 6, GOOP)
    c.set(13, 11, (250, 250, 244)); c.set(12, 11, (210, 220, 236))               # goop on a corner
    c.light_from_top_left(14, -14); c.outline(-110)
    c.save('item/company_card.png')


def round28b():
    pale_crops()


# ------------------------------------------------------------------ round 29: the dark rooms, Mother Goop, the lab
def grinner_entity():
    """A Grinner: nothing at all, except a wide white grin and two eyes, which glow."""
    Tex(64, 64, seed=2901).save('entity/grinner.png')                 # the body: not there
    e = Tex(64, 64, seed=2902)
    hx, hy = 8, 8                                                      # the head's front face
    for (x, y) in ((1, 3), (2, 3), (5, 3), (6, 3)):
        e.set(hx + x, hy + y, (250, 250, 236))
    e.set(hx + 2, hy + 3, (255, 255, 255)); e.set(hx + 5, hy + 3, (255, 255, 255))
    for x in range(0, 8):                                              # the grin: ear to ear, teeth in it
        y = 6 if x in (0, 7) else 7
        e.set(hx + x, hy + y, (246, 244, 232))
        if 1 <= x <= 6:
            e.set(hx + x, hy + 6, (255, 255, 248) if x % 2 else (200, 198, 190))
    e.save('entity/grinner_eyes.png')


def stray_entity():
    """A Stray, on the ocelot's frame: pale, hairless, ribs showing, black pits for eyes."""
    t = Tex(64, 32, seed=2903)
    skin = (214, 206, 198)
    for y in range(32):
        for x in range(64):
            t.set(x, y, lit(skin, t.rng.choice((0, -4, 4, -8, 2)) - (y % 6 == 5) * 10))
    for x in (5, 8):                                                   # head front is at (5, 5), 5 x 4
        t.set(x, 6, (16, 14, 14)); t.set(x + 1, 6, (30, 26, 26))
    for x in range(5, 10):
        t.set(x, 8, (90, 60, 60))                                      # a lipless mouth
    for y in range(8, 22, 2):                                          # ribs along the body
        for x in range(26, 30):
            t.set(x, y, lit(skin, -26))
    t.save('entity/stray.png')


def team_builder_entity():
    """A Team Builder: a yellow balloon of a person with a drawn-on smile and a party hat that won't come off."""
    p = Person(2904)
    yellow, hat_a, hat_b = (236, 206, 64), (220, 70, 90), (70, 140, 220)
    for part in ('head', 'body', 'rarm', 'larm', 'rleg', 'lleg'):
        p.fill(part, yellow, 'plastic')
    F = 'front'
    for (i, j) in ((2, 2), (2, 3), (5, 2), (5, 3)):
        p.px('head', F, i, j, (24, 22, 20))                            # =
    for (i, j) in ((1, 5), (2, 6), (3, 6), (4, 6), (5, 6), (6, 5)):
        p.px('head', F, i, j, (24, 22, 20))                            # )
    for f in ('front', 'left', 'right', 'back'):                       # the hat, striped, on the hat layer
        for i in range(8):
            for j in range(0, 3):
                p.px('hat', f, i, j, hat_a if (i + j) % 3 else hat_b)
    p.px('hat', 'top', 3, 3, (250, 250, 250)); p.px('hat', 'top', 4, 4, (250, 250, 250))
    p.save('entity/team_builder.png')


def round29_items():
    gl, deep = (232, 228, 240), (190, 170, 220)
    b = Tex(seed=2905)                                                 # a bucket of Mother Goop: pearly, faintly violet
    for y in range(4, 15):
        w = 5 - (y - 4) // 4
        for x in range(8 - w - 1, 8 + w + 1):
            b.set(x, y, lit((160, 164, 172), -((x - 3) * 3)))
    for x in range(4, 12):
        b.set(x, 4, mix(gl, deep, (x % 3) / 3)); b.set(x, 5, lit(gl, -10))
    b.set(6, 4, (255, 255, 255))
    b.rect(3, 2, 12, 2, (120, 124, 130))
    b.light_from_top_left(10, -14); b.outline(-90)
    b.save('item/mother_goop_bucket.png')
    m = Tex(seed=2906)                                                 # Mother Goop: a glossy blob with a violet core
    for y in range(3, 14):
        for x in range(3, 13):
            d = ((x - 7.5) ** 2 + (y - 8.5) ** 2 * 1.2) ** 0.5
            if d <= 5.2:
                m.set(x, y, mix(gl, deep, max(0, 1 - d / 3.2)))
    m.set(6, 5, (255, 255, 255)); m.set(5, 6, (250, 250, 255))
    m.light_from_top_left(12, -16); m.outline(-100)
    m.save('item/mother_goop.png')
    c = Tex(seed=2907)                                                 # a cracked ender pearl
    for y in range(3, 13):
        for x in range(3, 13):
            if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 20:
                c.set(x, y, lit((24, 96, 82), -int(((x - 4) + (y - 4)) * 2)))
    for (x, y) in ((6, 5), (7, 6), (7, 7), (8, 8), (9, 9), (8, 10), (6, 8), (5, 9)):
        c.set(x, y, (200, 255, 236))                                   # the crack, glowing
    c.set(6, 5, (240, 255, 250))
    c.outline(-80)
    c.save('item/cracked_ender_pearl.png')
    a = Tex(seed=2908)                                                 # almond water: a clear bottle, faintly milky
    for y in range(6, 15):
        for x in range(4, 12):
            if (x - 7.5) ** 2 / 14 + (y - 10.5) ** 2 / 18 <= 1:
                a.set(x, y, lit((236, 230, 212), -(y - 6) * 2), 220)
    a.rect(7, 2, 8, 5, (200, 214, 224)); a.rect(6, 1, 9, 1, (150, 110, 70))
    a.set(6, 8, (255, 255, 255))
    a.outline(-70)
    a.save('item/almond_water.png')
    o = Tex(seed=2909)                                                 # an observation log page: graph paper, a sketch
    o.rect(3, 1, 12, 14, (226, 232, 228))
    for y in range(2, 14, 2):
        for x in range(3, 13):
            o.set(x, y, (196, 214, 214))
    for x in range(4, 12):
        o.set(x, 10 - (x - 4) // 2, (40, 60, 120))
    o.set(9, 4, (180, 40, 40)); o.set(10, 4, (180, 40, 40))
    o.light_from_top_left(8, -10); o.outline(-90)
    o.save('item/observation_log.png')


def after_hours_terminal_front():
    t = casing(29)
    t.rect(1, 1, 14, 11, lit(BEIGE, -40))
    t.bevel(1, 1, 14, 11, hi=-18, lo=20, inner=False)
    crt(t, 2, 2, 13, 10, (52, 40, 10), (26, 18, 4), (255, 190, 80), [(3, 7), (5, 9), (7, 5), (9, 3)])
    t.rect(1, 13, 14, 14, lit(BEIGE, -22))
    for x in range(1, 15):
        if t.rng.random() < 0.3: t.adjust(x, 12, -30)              # grime: nobody's cleaned it in years
    t.save('block/after_hours_terminal_front.png')


def round29():
    grinner_entity()
    stray_entity()
    team_builder_entity()
    round29_items()
    after_hours_terminal_front()

if __name__ == '__main__':
    import sys
    if len(sys.argv) > 1:
        for name in sys.argv[1:]:
            globals()[name]()   # e.g. python3 tools/textures.py round15 (just that round's textures)
    else:
        main()

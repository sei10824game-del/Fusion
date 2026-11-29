#!/usr/bin/env python3
"""Generates Mutant Beast model (Java LayerDefinition) + textures, and the
creeper_ender_zombie 64x32 zombie-layout skin. Run: python3 tools/gen_models.py"""
import os
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX_DIR = os.path.join(ROOT, "src/main/resources/assets/fusion/textures/entity")
JAVA_OUT = os.path.join(ROOT, "src/main/java/com/fusion/client/model/BeastLayers.java")
SHEET_W, SHEET_H = 512, 256


def hx(s):
    s = s.lstrip("#")
    return [int(s[i:i + 2], 16) for i in (0, 2, 4)]


# name -> (palette dark..light, noise weights (1px, 2px, 4px))
MATS = {
    "zombie_skin": (["#2F4E22", "#3E6A2C", "#4A7A3A", "#5B8A3C", "#6E9E4A", "#7FAE58"], (0.25, 0.3, 0.45)),
    "leg_skin": (["#284A1E", "#3A6A2A", "#4C8238", "#5B8A3C", "#6FA84A", "#8CC060"], (0.4, 0.35, 0.25)),
    "creeper_skin": (["#1E5E1C", "#2E7D2A", "#3FA83A", "#56C04E", "#7AD670", "#A8E8A0"], (0.45, 0.35, 0.2)),
    "flesh": (["#33401E", "#4E5A2A", "#5E6A32", "#6B7A3A", "#7E7040", "#8A8050"], (0.3, 0.3, 0.4)),
    "shirt_teal": (["#0D5C5C", "#137A7A", "#1A9090", "#1FA6A6", "#2BB8B8", "#3CC8C8"], (0.3, 0.4, 0.3)),
    "bone": (["#9C9078", "#B5AA92", "#C8BDA6", "#D8CDB8", "#E6DDCB", "#F2EBDD"], (0.35, 0.35, 0.3)),
    "ender": (["#07040A", "#0E0814", "#140B1C", "#1A0F24", "#24152F", "#2E1C3C"], (0.35, 0.35, 0.3)),
    "wood": (["#3E2612", "#4F3119", "#5C3A1E", "#6B4423", "#7C5230", "#8C6038"], (0.2, 0.5, 0.3)),
    "wood_dark": (["#22141E", "#2E1C28", "#3A2432", "#462C3E", "#52344A"], (0.2, 0.5, 0.3)),
    "claw": (["#060606", "#0C0C0C", "#141414", "#1C1C1C", "#262626"], (0.5, 0.3, 0.2)),
    "cavity": (["#0E0514", "#160A20", "#1E0C2A", "#2A1238", "#361848"], (0.4, 0.3, 0.3)),
    "string": (["#A8A8A8", "#C4C4C4", "#DADADA", "#ECECEC"], (0.6, 0.2, 0.2)),
    "feather": (["#8A8A8A", "#B4B4B4", "#D2D2D2", "#ECECEC"], (0.4, 0.4, 0.2)),
    "tip": (["#6A1A8A", "#8A2AB0", "#B040E0", "#D060FF", "#F090FF"], (0.5, 0.3, 0.2)),
    "pants": (["#22185A", "#2C2070", "#3A2A8A", "#46359C", "#5242AE"], (0.3, 0.4, 0.3)),
    "shoe": (["#18181C", "#202026", "#2A2A30", "#34343C"], (0.5, 0.3, 0.2)),
}
MAT_PAL = {k: np.array([hx(c) for c in v[0]], float) for k, v in MATS.items()}
FACE_SHADE = {"up": 1.12, "down": 0.66, "north": 1.0, "south": 0.84, "west": 0.92, "east": 0.92}
GLOW = hx("#D040FF")
GLOW_CORE = hx("#FF80FF")
VEIN = hx("#C040FF")


class Canvas:
    def __init__(self, w, h, seed):
        self.w, self.h = w, h
        self.rgba = np.zeros((h, w, 4), np.uint8)
        self.glow = np.zeros((h, w, 4), np.uint8)
        self.rng = np.random.default_rng(seed)
        r = self.rng
        self.n1 = r.random((h, w))
        self.n2 = np.kron(r.random((h // 2, w // 2)), np.ones((2, 2)))
        n4 = np.kron(r.random((h // 4, w // 4)), np.ones((4, 4)))
        # soften 4px blocks into blobs, then requantize to 2px so it stays chunky
        n4 = (n4 + np.roll(n4, 2, 0) + np.roll(n4, 2, 1) + np.roll(n4, -2, 0) + np.roll(n4, -2, 1)) / 5
        self.n4 = np.kron(n4[::2, ::2], np.ones((2, 2)))
        for a in ("n1", "n2", "n4"):  # normalise to mean .5 std ~.29
            f = getattr(self, a)
            setattr(self, a, (f - f.mean()) / (f.std() + 1e-9) * 0.29 + 0.5)

    def put(self, x, y, col, glow=None):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.rgba[y, x] = (*col, 255)
            if glow is not None:
                self.glow[y, x] = (*glow, 255)

    def face(self, x0, y0, w, h, mat, shade, side):
        if w <= 0 or h <= 0:
            return
        pal = MAT_PAL[mat]
        w1, w2, w4 = MATS[mat][1]
        sl = (slice(y0, y0 + h), slice(x0, x0 + w))
        v = w1 * self.n1[sl] + w2 * self.n2[sl] + w4 * self.n4[sl]
        k = len(pal)
        idx = np.clip(((v - 0.5) * k * 1.7 + k / 2).astype(int), 0, k - 1)
        col = pal[idx] * shade
        if side and h > 3:  # gentle top-to-bottom darkening
            col *= (1.0 - 0.14 * np.arange(h) / (h - 1))[:, None, None]
        if w > 2 and h > 2:  # edge darkening
            m = np.ones((h, w))
            m[0, :] = m[-1, :] = m[:, 0] = m[:, -1] = 0.84
            col *= m[:, :, None]
        self.rgba[sl[0], sl[1], :3] = np.clip(col, 0, 255).astype(np.uint8)
        self.rgba[sl[0], sl[1], 3] = 255

    def box(self, u, v, w, h, d, mat):
        f = box_faces(u, v, w, h, d)
        for name, (x, y, fw, fh) in f.items():
            self.face(x, y, fw, fh, mat, FACE_SHADE[name], name not in ("up", "down"))
        return f


def box_faces(u, v, w, h, d):
    """Vanilla box net. 'up' is the visual top (vanilla's first top-strip rect)."""
    return {
        "up": (u + d, v, w, d), "down": (u + d + w, v, w, d),
        "west": (u, v + d, d, h), "north": (u + d, v + d, w, h),
        "east": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h),
    }


SIDES = ("north", "south", "east", "west")


# ---------------------------------------------------------------- decorations
def shade_of(mat, i, s=1.0):
    p = MAT_PAL[mat]
    return [int(min(255, c * s)) for c in p[min(i, len(p) - 1)]]


def deco_torn_hem(cv, faces, lo=3, hi=9, skin="flesh"):
    r = cv.rng
    for n in SIDES:
        x0, y0, w, h = faces[n]
        hem = lo + r.integers(0, hi - lo + 1)
        for x in range(w):
            hem = int(np.clip(hem + r.integers(-2, 3), lo, hi))
            for y in range(h - hem, h):
                c = 2 + int(cv.n2[y0 + y, x0 + x] * 3)
                cv.put(x0 + x, y0 + y, shade_of(skin, c, FACE_SHADE[n] * 0.95))
            cv.put(x0 + x, y0 + h - hem - 1, shade_of("shirt_teal", 0, 0.8))  # frayed dark edge


def deco_rot_patches(cv, faces, count=4):
    r = cv.rng
    for n in SIDES + ("up",):
        x0, y0, w, h = faces[n]
        if w < 6 or h < 6:
            continue
        for _ in range(count):
            cx, cy, rad = r.integers(1, w - 1), r.integers(1, h - 1), r.integers(1, 4)
            for y in range(max(0, cy - rad), min(h, cy + rad + 1)):
                for x in range(max(0, cx - rad), min(w, cx + rad + 1)):
                    if (x - cx) ** 2 + (y - cy) ** 2 <= rad * rad + r.integers(0, 2):
                        cv.put(x0 + x, y0 + y, shade_of("flesh", int(r.integers(0, 3)), FACE_SHADE[n]))
        for _ in range(count // 2):  # small dark tears
            x, y = r.integers(0, w), r.integers(0, h - 3)
            for t in range(int(r.integers(2, 5))):
                cv.put(x0 + x, y0 + min(h - 1, y + t), shade_of("ender", 3))


def deco_sleeve(cv, faces, lo=8, hi=12):
    r = cv.rng
    x0, y0, w, h = faces["up"]
    cv.face(x0, y0, w, h, "shirt_teal", FACE_SHADE["up"], False)
    for n in SIDES:
        x0, y0, w, h = faces[n]
        s = lo + 2
        for x in range(w):
            s = int(np.clip(s + r.integers(-2, 3), lo, hi))
            for y in range(s):
                c = int(np.clip((cv.n2[y0 + y, x0 + x] - 0.5) * 7 + 3, 0, 5))
                cv.put(x0 + x, y0 + y, shade_of("shirt_teal", c, FACE_SHADE[n] * (1 - 0.1 * y / h)))
            cv.put(x0 + x, y0 + s, shade_of("shirt_teal", 0, 0.75))


def deco_ender_cracks(cv, faces, veins=2):
    r = cv.rng
    for n in SIDES + ("up",):
        x0, y0, w, h = faces[n]
        if w < 2 or h < 2:
            continue
        for _ in range(veins if n != "up" else 1):
            x, y = int(r.integers(0, w)), int(r.integers(0, max(1, h // 3)))
            for _ in range(int(r.integers(h // 3 + 2, h + 2))):
                core = r.random() < 0.15
                cv.put(x0 + x, y0 + y, hx("#7A2AA0") if not core else hx("#A050D0"),
                       GLOW_CORE if core else VEIN)
                y += 1 if r.random() < 0.75 else 0
                x = int(np.clip(x + r.integers(-1, 2), 0, w - 1))
                if y >= h:
                    break
        for _ in range(max(1, w * h // 60)):  # faint specks, main texture only
            cv.put(x0 + int(r.integers(0, w)), y0 + int(r.integers(0, h)), hx("#9A40D0"))


def deco_cavity(cv, faces):
    r = cv.rng
    for n, (x0, y0, w, h) in faces.items():
        for y in range(h):
            for x in range(w):
                if r.random() < 0.05:
                    cv.put(x0 + x, y0 + y, hx("#8A30C0"), GLOW if r.random() < 0.7 else GLOW_CORE)


def deco_glow_all(cv, faces):
    for x0, y0, w, h in faces.values():
        cv.glow[y0:y0 + h, x0:x0 + w, :3] = cv.rgba[y0:y0 + h, x0:x0 + w, :3]
        cv.glow[y0:y0 + h, x0:x0 + w, 3] = 255


def deco_beast_face(cv, faces):
    x0, y0, w, h = faces["north"]  # 18x18
    dark, sock = hx("#1A2410"), hx("#0C0A08")
    for x in range(2, 16):  # heavy brow
        if x not in (8, 9):
            cv.put(x0 + x, y0 + 6, shade_of("zombie_skin", 0, 0.9))
    for ex in (2, 11):
        for y in range(7, 11):
            for x in range(ex, ex + 5):
                cv.put(x0 + x, y0 + y, sock)
        for y in (8, 9):
            for x in range(ex + 1, ex + 4):
                core = (x == ex + 2 and y == 8)
                cv.put(x0 + x, y0 + y, hx("#7A28A0") if core else hx("#4A1068"),
                       GLOW_CORE if core else GLOW)
    for y in (11, 12):  # nose
        for x in (8, 9):
            cv.put(x0 + x, y0 + y, dark)
    for x in range(5, 13):  # mouth
        cv.put(x0 + x, y0 + 14, sock)
        cv.put(x0 + x, y0 + 15, dark if x in (5, 12) else sock)
    for x in (6, 9, 11):  # rotten teeth
        cv.put(x0 + x, y0 + 14, shade_of("bone", 1))


DECOS = {
    "torn_hem": deco_torn_hem, "rot": deco_rot_patches, "sleeve": deco_sleeve,
    "cracks": deco_ender_cracks, "cavity": deco_cavity, "glow_all": deco_glow_all,
    "face": deco_beast_face,
}


# ---------------------------------------------------------------- model DSL
class Cube:
    def __init__(self, x, y, z, w, h, d, mat, *deco):
        self.pos, self.size, self.mat, self.deco = (x, y, z), (w, h, d), mat, deco
        self.uv = None

    @property
    def net(self):
        w, h, d = self.size
        return 2 * (d + w), d + h


class Part:
    def __init__(self, name, pivot=(0, 0, 0), cubes=(), children=(), rot=(0, 0, 0)):
        self.name, self.pivot, self.rot = name, pivot, rot
        self.cubes, self.children = list(cubes), list(children)

    def walk(self):
        yield self
        for c in self.children:
            yield from c.walk()


def C(*a):
    return Cube(*a)


def bow_limb(name, pivot, sign):
    # sign -1: upper (extends -y), +1: lower. Tip ends 28 units from limb pivot, at z=-6.
    cubes = []
    for i, zc in enumerate((0.0, -1.0, -2.5, -4.5)):
        s = 5 if i < 2 else 4
        y0 = sign * 7 * i if sign > 0 else -7 * (i + 1)
        cubes.append(C(-s / 2, y0, zc - s / 2, s, 7, s, "wood" if i % 2 == 0 else "bone"))
        if i:  # bone joint band
            yj = sign * 7 * i - 1
            cubes.append(C(-(s + 1) / 2, yj, zc - (s + 1) / 2 + 0.5, s + 1, 2, s + 1, "bone"))
    yt = -30 if sign < 0 else 26
    cubes.append(C(-2, yt, -8, 4, 4, 4, "bone"))
    return Part(name, pivot, cubes)


def ender_bow(i):
    cubes = [C(-1.5, -3, -1.5, 3, 6, 3, "wood_dark"), C(-2, -1, -2, 4, 2, 4, "bone")]
    for sign in (-1, 1):
        for j, zc in enumerate((0.0, -1.0, -2.5)):
            y0 = 3 + 5 * j if sign > 0 else -3 - 5 * (j + 1)
            cubes.append(C(-1.5, y0, zc - 1.5, 3, 5, 3, "wood_dark" if j % 2 == 0 else "bone"))
        cubes.append(C(-1.5, 18 if sign > 0 else -21, -5.5, 3, 3, 3, "bone"))
    return Part(f"ebow{i}", (0, 5, 0), cubes, [
        Part(f"ebstr_u{i}", (0, -20, -4), [C(-0.5, 0, -0.5, 1, 18, 1, "string")]),
        Part(f"ebstr_l{i}", (0, 20, -4), [C(-0.5, -18, -0.5, 1, 18, 1, "string")]),
    ])


def ender_hand_children(i):
    claws = [Part(f"claw{k}", (x, 5, z), [C(-1, 0, -1, 2, 12, 2, "claw")], rot=(rx, 0, rz))
             for k, (x, z, rx, rz) in enumerate(((-2.5, -1.5, -0.15, 0.18), (0, -2.5, -0.25, 0),
                                                  (2.5, -1.5, -0.15, -0.18)))]
    return claws


def ender_arm(i, pivot, with_bow=True, names=("earm{}", "eforearm{}", "ehand{}")):
    n_arm, n_fore, n_hand = (n.format(i) for n in names)
    hand = Part(n_hand, (0, 32, 0), [C(-4, 0, -4, 8, 6, 8, "ender", "cracks")],
                ender_hand_children(i) + ([ender_bow(i)] if with_bow else []))
    fore = Part(n_fore, (0, 30, 0), [C(-2.5, 0, -2.5, 5, 32, 5, "ender", "cracks")], [hand])
    return Part(n_arm, pivot, [C(-3, 0, -3, 6, 30, 6, "ender", "cracks")], [fore])


def human_arm(side):
    s = -1 if side == "r" else 1
    fore = Part(f"fore_{side}", (0, 24, 0), [
        C(-8, -2, -8, 16, 24, 16, "zombie_skin", "rot"),
        C(-6, 22, -7, 12, 3, 12, "zombie_skin"),  # knuckles underside
    ])
    if side == "r":
        fore.children.append(Part("bow", (0, 20, 0), [
            C(-2.5, -5, -2.5, 5, 10, 5, "wood"), C(-3, -2, -3, 6, 4, 6, "bone"),
        ], [
            bow_limb("bow_up", (0, -4, 0), -1), bow_limb("bow_low", (0, 4, 0), 1),
            Part("bstr_u", (0, -32, -6), [C(-0.5, 0, -0.5, 1, 28, 1, "string")]),
            Part("bstr_l", (0, 32, -6), [C(-0.5, -28, -0.5, 1, 28, 1, "string")]),
            Part("nock_arrow", (0, 0, 4), [
                C(-1, -1, -38, 2, 2, 40, "wood"),
                C(-0.5, -3, -4, 1, 6, 6, "feather"), C(-3, -0.5, -4, 6, 1, 6, "feather"),
                C(-2, -2, -44, 4, 4, 6, "tip", "glow_all"),
            ]),
        ]))
    return Part(f"arm_{side}", (s * 26, -38, 0), [
        C(-7.5, -3, -7.5, 15, 26, 15, "zombie_skin", "sleeve"),
        C(-8.5, -4, -8.5, 17, 5, 17, "shirt_teal", "rot"),  # shoulder pad of shirt
    ], [fore])


def leg(tag, pivot):
    toes = [C(x, 0, -13, 3, 4, 7, "claw") for x in (-7.5, -3.5, 0.5, 4.5)]
    return Part(f"leg_{tag}", pivot, [C(-8, 0, -8, 16, 32, 16, "leg_skin")], [
        Part(f"foot_{tag}", (0, 32, 0), [C(-8, 0, -8, 16, 4, 16, "leg_skin")] + toes)])


def ribs(side):
    s = 1 if side == "l" else -1
    cubes = []
    for k, (cy, w) in enumerate(zip((-14, -7, 0, 7, 14), (13, 13, 12, 11, 10))):
        x = 0 if s > 0 else -w
        cubes.append(C(x, cy - 1.5, -3, w, 3, 9, "bone"))
        hx_ = w - 3 if s > 0 else -w  # curved hook bending back toward the body
        cubes.append(C(hx_, cy - 1.5, 6, 3, 3, 5, "bone"))
    return Part(f"ribs_{side}", (s * 3, 0, 0), cubes)


def build_beast():
    body = Part("body", (0, -36, 0), [
        C(-19, -44, -6, 38, 26, 20, "shirt_teal", "torn_hem", "rot"),   # chest
        C(-15, -50, 0, 30, 8, 14, "shirt_teal", "rot"),                  # hunched shoulders
        C(-14, -18, -4, 28, 18, 16, "flesh", "rot"),                     # abdomen
        C(-20, -8, -20, 40, 10, 40, "leg_skin"),                         # creeper hip slab
    ], [
        Part("head", (0, -44, -2), [C(-9, -18, -9, 18, 18, 18, "zombie_skin", "face")]),
        Part("ribcage", (0, -20, -9), [
            C(-2, -18, -3, 4, 36, 4, "bone"),
            C(-10, -17, 1, 20, 34, 3, "cavity", "cavity"),
        ], [ribs("l"), ribs("r")]),
        human_arm("r"), human_arm("l"),
        ender_arm(0, (-12, -40, 12)), ender_arm(1, (12, -40, 12)),
        ender_arm(2, (-24, -28, 12)), ender_arm(3, (24, -28, 12)),
    ])
    legs = [leg("fr", (-15, -36, -15)), leg("fl", (15, -36, -15)),
            leg("br", (-15, -36, 15)), leg("bl", (15, -36, 15))]
    return Part("<mesh>", children=[Part("root", (0, 24, 0), children=[body] + legs)])


def build_ender_arm(beast):
    """Standalone arm reusing earm0's cubes (same UVs) with renamed parts and no bow."""
    earm0 = next(p for p in beast.walk() if p.name == "earm0")
    fore0, hand0 = earm0.children[0], earm0.children[0].children[0]
    claws = [c for c in hand0.children if c.name.startswith("claw")]
    hand = Part("hand", hand0.pivot, hand0.cubes, claws)
    fore = Part("fore", fore0.pivot, fore0.cubes, [hand])
    return Part("<mesh>", children=[Part("arm", (0, 0, 0), earm0.cubes, [fore])])


# ---------------------------------------------------------------- packing
def pack(cubes, W, H):
    order = sorted(cubes, key=lambda c: (-c.net[1], -c.net[0]))
    x = y = row_h = 0
    for c in order:
        w, h = c.net
        if x + w > W:
            x, y, row_h = 0, y + row_h, 0
        c.uv = (x, y)
        x += w
        row_h = max(row_h, h)
    assert y + row_h <= H, f"sheet overflow: need {y + row_h} rows"
    rects = [(c.uv[0], c.uv[1], c.net[0], c.net[1]) for c in cubes]
    for i, a in enumerate(rects):  # O(n^2) overlap check, n ~ 200
        for b in rects[i + 1:]:
            assert a[0] + a[2] <= b[0] or b[0] + b[2] <= a[0] or a[1] + a[3] <= b[1] or b[1] + b[3] <= a[1], (a, b)


# ---------------------------------------------------------------- java
def f(v):
    s = ("%.4f" % v).rstrip("0").rstrip(".")
    return ("0" if s in ("-0", "") else s) + "F"


def emit_part(p, parent_var, lines, counter):
    seen = set()
    for ch in p.children:
        assert ch.name not in seen, f"duplicate child {ch.name} in {p.name}"
        seen.add(ch.name)
        counter[0] += 1
        var = f"p{counter[0]}"
        cl = "CubeListBuilder.create()"
        for c in ch.cubes:
            (x, y, z), (w, h, d) = c.pos, c.size
            cl += f"\n                .texOffs({c.uv[0]}, {c.uv[1]}).addBox({f(x)}, {f(y)}, {f(z)}, {f(w)}, {f(h)}, {f(d)})"
        px, py, pz = ch.pivot
        if any(ch.rot):
            pose = f"PartPose.offsetAndRotation({f(px)}, {f(py)}, {f(pz)}, {f(ch.rot[0])}, {f(ch.rot[1])}, {f(ch.rot[2])})"
        else:
            pose = f"PartPose.offset({f(px)}, {f(py)}, {f(pz)})"
        decl = f"PartDefinition {var} = " if ch.children else ""
        lines.append(f"        {decl}{parent_var}.addOrReplaceChild(\"{ch.name}\", {cl}, {pose});")
        if ch.children:
            emit_part(ch, var, lines, counter)


def java_method(name, mesh):
    lines = [f"    public static LayerDefinition {name}() {{",
             "        MeshDefinition mesh = new MeshDefinition();",
             "        PartDefinition m = mesh.getRoot();"]
    emit_part(mesh, "m", lines, [0])
    lines += [f"        return LayerDefinition.create(mesh, {SHEET_W}, {SHEET_H});", "    }"]
    return "\n".join(lines)


def write_java(beast, arm):
    src = "\n".join([
        "// GENERATED by tools/gen_models.py - do not edit by hand.",
        "package com.fusion.client.model;", "",
        "import net.minecraft.client.model.geom.PartPose;",
        "import net.minecraft.client.model.geom.builders.CubeListBuilder;",
        "import net.minecraft.client.model.geom.builders.LayerDefinition;",
        "import net.minecraft.client.model.geom.builders.MeshDefinition;",
        "import net.minecraft.client.model.geom.builders.PartDefinition;", "",
        "public final class BeastLayers {",
        "    private BeastLayers() {}", "",
        java_method("beast", beast), "",
        java_method("enderArm", arm),
        "}", ""])
    assert src.count("(") == src.count(")") and src.count("{") == src.count("}")
    os.makedirs(os.path.dirname(JAVA_OUT), exist_ok=True)
    with open(JAVA_OUT, "w") as fh:
        fh.write(src)


# ---------------------------------------------------------------- contract check
CONTRACT = {
    "root": (0, 24, 0), "body": (0, -36, 0), "head": (0, -44, -2), "ribcage": (0, -20, -9),
    "ribs_l": (3, 0, 0), "ribs_r": (-3, 0, 0), "arm_r": (-26, -38, 0), "arm_l": (26, -38, 0),
    "fore_r": (0, 24, 0), "fore_l": (0, 24, 0), "bow": (0, 20, 0), "bow_up": (0, -4, 0),
    "bow_low": (0, 4, 0), "bstr_u": (0, -32, -6), "bstr_l": (0, 32, -6), "nock_arrow": (0, 0, 4),
    "earm0": (-12, -40, 12), "earm1": (12, -40, 12), "earm2": (-24, -28, 12), "earm3": (24, -28, 12),
    "leg_fr": (-15, -36, -15), "leg_fl": (15, -36, -15), "leg_br": (-15, -36, 15), "leg_bl": (15, -36, 15),
}
for _i in range(4):
    CONTRACT.update({f"eforearm{_i}": (0, 30, 0), f"ehand{_i}": (0, 32, 0), f"ebow{_i}": (0, 5, 0),
                     f"ebstr_u{_i}": (0, -20, -4), f"ebstr_l{_i}": (0, 20, -4)})
for _t in ("fr", "fl", "br", "bl"):
    CONTRACT[f"foot_{_t}"] = (0, 32, 0)


def check_contract(beast):
    parts = {p.name: p for p in beast.walk()}
    for n, piv in CONTRACT.items():
        assert n in parts and tuple(parts[n].pivot) == piv, n
    assert not any(parts[n].rot != (0, 0, 0) for n in CONTRACT)


# ---------------------------------------------------------------- textures
def paint_sheet(cubes):
    cv = Canvas(SHEET_W, SHEET_H, seed=1337)
    for c in cubes:
        faces = cv.box(c.uv[0], c.uv[1], *c.size, c.mat)
        for d in c.deco:
            DECOS[d](cv, faces)
    return cv


def paint_creeper_ender_zombie():
    cv = Canvas(64, 32, seed=42)
    head = cv.box(0, 0, 8, 8, 8, "creeper_skin")
    fx, fy, _, _ = head["north"]
    face = ["........", "........", ".EE..EE.", ".EE..EE.", "...XX...", "..XXXX..", "..XXXX..", "..X..X.."]
    for y, row in enumerate(face):
        for x, ch in enumerate(row):
            if ch == "X":
                cv.put(fx + x, fy + y, hx("#0A1A08"))
            elif ch == "E":
                core = (y == 2 and x in (2, 5))  # inner-top pixel of each eye
                cv.put(fx + x, fy + y, hx("#FF90FF") if core else hx("#E040FF"),
                       hx("#FFB0FF") if core else hx("#E040FF"))
    body = cv.box(16, 16, 8, 12, 4, "shirt_teal")
    deco_torn_hem(cv, body, lo=1, hi=3, skin="zombie_skin")
    for x0, y0, w, h in (body[n] for n in SIDES):  # ender-purple speckles on shirt
        for _ in range(max(1, w * h // 14)):
            cv.put(x0 + int(cv.rng.integers(0, w)), y0 + int(cv.rng.integers(0, h - 3)), hx("#8A30B8"))
    cv.box(40, 16, 4, 12, 4, "zombie_skin")
    legf = cv.box(0, 16, 4, 12, 4, "pants")
    for n in SIDES:
        x0, y0, w, h = legf[n]
        for y in range(h - 2, h):
            for x in range(w):
                cv.put(x0 + x, y0 + y, shade_of("shoe", int(cv.n1[y0 + y, x0 + x] * 3), FACE_SHADE[n]))
    x0, y0, w, h = legf["down"]
    cv.face(x0, y0, w, h, "shoe", 0.8, False)
    return cv


def save(cv, path, glow_path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(cv.rgba, "RGBA").save(path)
    Image.fromarray(cv.glow, "RGBA").save(glow_path)


def main():
    beast = build_beast()
    check_contract(beast)
    arm = build_ender_arm(beast)
    cubes = [c for p in beast.walk() for c in p.cubes]
    pack(cubes, SHEET_W, SHEET_H)
    write_java(beast, arm)
    save(paint_sheet(cubes), os.path.join(TEX_DIR, "mutant_beast.png"), os.path.join(TEX_DIR, "mutant_beast_glow.png"))
    save(paint_creeper_ender_zombie(), os.path.join(TEX_DIR, "creeper_ender_zombie.png"),
         os.path.join(TEX_DIR, "creeper_ender_zombie_glow.png"))
    print(f"ok: {len(cubes)} cubes, sheet {SHEET_W}x{SHEET_H}, max v used {max(c.uv[1] + c.net[1] for c in cubes)}")


if __name__ == "__main__":
    main()

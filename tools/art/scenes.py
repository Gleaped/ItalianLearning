#!/usr/bin/env python3
"""Draws the pictures of the oral exam's photo tasks: flat scenes in the app's colours, as SVG.

    python3 tools/art/scenes.py OUT_DIR          # writes one .svg per scene
    node tools/art/render.js OUT_DIR ASSETS_DIR  # renders them with Chromium (needs playwright)

Everything is drawn here from simple shapes, so there is no photo to license. A picture must show what its
task's model answer mentions; when an answer changes, change the scene with it.
"""
import math
import sys
from pathlib import Path

W, H = 1200, 800
NAVY, BLUE, SKY, CREAM, SAND = "#0F3A63", "#3E6E9E", "#CFE0F0", "#F6EEDD", "#E4D9BF"
TERRA, PEACH, LEMON, OLIVE, LEAF, DARKLEAF = "#C8643A", "#F2B08C", "#F2C14E", "#8A9A4B", "#6E9A5B", "#4C7747"
WOOD, DARKWOOD, STONE, GREY, WHITE, RED = "#B98552", "#8C5F38", "#D8CDB8", "#9AA5AE", "#FFFDF8", "#B8402F"
SKINS = ["#F3C9A5", "#E2AC82", "#C98C5F", "#8F5D3B"]
HAIRS = {"black": "#2B2320", "brown": "#5E3B25", "blond": "#D9A94E", "grey": "#C9C7C2", "red": "#A4502B"}


def rect(x, y, w, h, fill, r=0, extra=""):
    return f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{r}" fill="{fill}" {extra}/>'


def circle(x, y, r, fill, extra=""):
    return f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{r:.1f}" fill="{fill}" {extra}/>'


def ellipse(x, y, rx, ry, fill, extra=""):
    return f'<ellipse cx="{x:.1f}" cy="{y:.1f}" rx="{rx:.1f}" ry="{ry:.1f}" fill="{fill}" {extra}/>'


def path(d, fill="none", extra=""):
    return f'<path d="{d}" fill="{fill}" {extra}/>'


def poly(points, fill, extra=""):
    return f'<polygon points="{" ".join(f"{x:.1f},{y:.1f}" for x, y in points)}" fill="{fill}" {extra}/>'


def line(points, color, width, extra=""):
    pts = " ".join(f"{x:.1f},{y:.1f}" for x, y in points)
    return f'<polyline points="{pts}" fill="none" stroke="{color}" stroke-width="{width}" stroke-linecap="round" stroke-linejoin="round" {extra}/>'


def text(x, y, s, size, fill, anchor="middle", extra=""):
    return f'<text x="{x}" y="{y}" font-family="DejaVu Sans, Arial, sans-serif" font-weight="700" font-size="{size}" fill="{fill}" text-anchor="{anchor}" {extra}>{s}</text>'


def group(items, x=0, y=0, s=1.0, flip=False):
    return f'<g transform="translate({x} {y}) scale({-s if flip else s} {s})">{"".join(items)}</g>'


def joint(a, b, l1, l2, side):
    """The elbow or knee between a and b, bent to [side] (1 or -1)."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    d = max(1e-3, min(math.hypot(dx, dy), l1 + l2 - 0.5))
    base = math.atan2(dy, dx)
    turn = math.acos(max(-1, min(1, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d))))
    return a[0] + l1 * math.cos(base + side * turn), a[1] + l1 * math.sin(base + side * turn)


def hair_of(style, color):
    """(behind the head, in front of it), around a head of radius 27 centred on 0,0."""
    cap = path("M-28 2 C-32 -40 32 -40 28 2 C22 -14 6 -17 -6 -15 C-16 -13 -24 -8 -28 2 Z", color)
    if style == "long":
        return path("M-30 -4 C-34 -42 34 -42 30 -4 L33 38 C20 46 -20 46 -33 38 Z", color), cap
    if style == "bun":
        return circle(0, -33, 13, color), cap
    if style == "tail":
        return path("M14 -22 C48 -26 46 20 34 40 C32 18 26 2 14 -6 Z", color), cap
    if style == "curly":
        balls = "".join(circle(29 * math.cos(a), -7 + 25 * math.sin(a), 12, color) for a in [math.pi + i * math.pi / 6 for i in range(7)])
        return balls, cap
    if style == "bald":
        return ellipse(0, 2, 30, 15, color), ""
    return "", cap


def person(x, y, s=1.0, skin=0, hair="brown", style="short", top=TERRA, bottom=NAVY, shoes="#3B2F2A", lh=(-34, -128), rh=(34, -128),
           lb=1, rb=-1, lf=(-14, 0), rf=(14, 0), lk=-1, rk=1, hip=-118, skirt=False, apron=None, look=0, mouth="smile", glasses=False,
           beard=False, phones=False, held=(), over=(), behind=(), flip=False, lean=0, eyes=True, front_arms=True, hat=None):
    """A figure 300 units tall with its feet at (x, y). Hands and feet are given as points; joints follow."""
    sk = SKINS[skin]
    lift = hip + 118
    sh = -226 + lift
    out = list(behind)
    back, front = hair_of(style, HAIRS[hair])
    head_y = -266 + lift
    legs = []
    for hx, foot, bend in ((-13, lf, lk), (13, rf, rk)):
        knee = joint((hx, hip), foot, 62, 62, bend)
        legs.append(line([(hx, hip), knee, foot], sk if skirt else bottom, 22 if skirt else 27))
        legs.append(ellipse(foot[0] + (4 if look >= 0 else -4), foot[1] - 3, 17, 9, shoes))
    body = path(f"M-34 {sh + 6} C-36 {sh - 12} 36 {sh - 12} 34 {sh + 6} L30 {hip + 8} C20 {hip + 16} -20 {hip + 16} -30 {hip + 8} Z", top)
    out += legs
    if skirt:
        out.append(path(f"M-28 {hip - 14} L28 {hip - 14} L42 {hip + 56} L-42 {hip + 56} Z", bottom))
    head = [group([back], 0, head_y), rect(-9, head_y + 18, 18, 26, sk), body]
    if apron:
        head.append(path(f"M-20 {sh + 26} L20 {sh + 26} L30 {hip + 48} L-30 {hip + 48} Z", apron))
    face = [circle(0, 0, 27, sk)]
    if beard:
        face.append(path("M-26 4 C-24 34 24 34 26 4 C14 12 -14 12 -26 4 Z", HAIRS[hair]))
    dx = look * 8
    if eyes:
        face += [circle(dx - 9, -1, 2.9, "#2B2320"), circle(dx + 9, -1, 2.9, "#2B2320")]
        lip = "#7A3B2E" if not beard else "#F3D9C5"
        face.append(line([(dx - 6, 12), (dx, 13), (dx + 6, 12)], lip, 2.6) if mouth == "flat" else
                    path(f"M{dx - 8} 10 Q{dx} 19 {dx + 8} 10", "none", f'stroke="{lip}" stroke-width="2.8" stroke-linecap="round"'))
        face.append(ellipse(dx - 15, 8, 4, 2.6, PEACH, 'opacity=".55"') + ellipse(dx + 15, 8, 4, 2.6, PEACH, 'opacity=".55"'))
    face.append(front)
    if glasses:
        face.append("".join(circle(dx + k, -1, 7.5, "none", 'stroke="#3B4A57" stroke-width="2.4"') for k in (-9, 9)) + line([(dx - 2, -1), (dx + 2, -1)], "#3B4A57", 2.4))
    if phones:
        face.append(path("M-28 -2 C-30 -44 30 -44 28 -2", "none", f'stroke="{NAVY}" stroke-width="6"') + rect(-34, -10, 12, 22, TERRA, 5) + rect(22, -10, 12, 22, TERRA, 5))
    if hat:
        face.append(ellipse(0, -16, 42, 8, hat) + path("M-24 -17 C-24 -46 24 -46 24 -17 Z", hat))
    head.append(group(face, 0, head_y))
    arms = []
    for sx, hand, bend in ((-31, lh, lb), (31, rh, rb)):
        if hand is None:
            continue
        a = (sx, sh + 9)
        elbow = joint(a, hand, 54, 52, bend)
        arms.append(line([a, elbow, hand], shade(top), 19) + circle(hand[0], hand[1], 10, sk))
    out += (head + list(held) + arms) if front_arms else (arms + head + list(held))
    out += list(over)
    return group([f'<g transform="rotate({lean})">'] + out + ["</g>"], x, y, s, flip)


def shade(color, k=0.88):
    r, g, b = (int(color[i:i + 2], 16) for i in (1, 3, 5))
    return f"#{int(r * k):02X}{int(g * k):02X}{int(b * k):02X}"


def tree(x, y, s=1.0, leaf=LEAF):
    return group([rect(-11, -110, 22, 112, DARKWOOD, 5), circle(-38, -140, 48, shade(leaf)), circle(38, -146, 50, leaf), circle(0, -190, 56, leaf), circle(-8, -146, 44, leaf)], x, y, s)


def cypress(x, y, s=1.0):
    return group([rect(-5, -20, 10, 22, DARKWOOD), path("M0 -210 C34 -120 30 -30 0 -14 C-30 -30 -34 -120 0 -210 Z", DARKLEAF)], x, y, s)


def cloud(x, y, s=1.0, o=0.9):
    return group([f'<g opacity="{o}">', ellipse(0, 0, 62, 22, WHITE), circle(-22, -14, 24, WHITE), circle(16, -20, 30, WHITE), "</g>"], x, y, s)


def phone(x, y):
    return rect(x - 8, y - 16, 16, 28, "#26323D", 4) + rect(x - 6, y - 13, 12, 21, "#8FC1EA", 2)


def cup(x, y, color=WHITE):
    return rect(x - 11, y - 20, 22, 20, color, 4) + path(f"M{x + 10} {y - 16} q12 5 0 11", "none", f'stroke="{color}" stroke-width="4"')


def laptop(x, y, s=1.0, back=True):
    return group([rect(-42, -56, 84, 54, "#5C6B78", 6), circle(0, -30, 5, "#AEBBC6") if back else rect(-37, -51, 74, 43, "#BFE0F7", 2), rect(-52, -5, 104, 8, "#44515C", 4)], x, y, s)


def book(x, y, color, w=46, open_=False):
    if open_:
        return path(f"M{x} {y} C{x - 12} {y - 10} {x - w / 2} {y - 8} {x - w / 2 - 4} {y - 4} L{x - w / 2 - 4} {y - 34} C{x - w / 2} {y - 38} {x - 12} {y - 40} {x} {y - 30} C{x + 12} {y - 40} {x + w / 2} {y - 38} {x + w / 2 + 4} {y - 34} L{x + w / 2 + 4} {y - 4} C{x + w / 2} {y - 8} {x + 12} {y - 10} {x} {y} Z", color) + line([(x, y - 30), (x, y - 1)], shade(color, .75), 2)
    return rect(x - w / 2, y - 10, w, 10, color, 2)


def crate(x, y, w, color, n=6, rows=2, r=13, extra=None):
    out = []
    for row in range(rows):
        k = n - row
        for i in range(k):
            out.append(circle(x + w * (i + 0.5 + row * 0.5) / n, y - 4 - row * r * 1.35, r, color if (i + row) % 3 else shade(color, .92)))
            out.append(line([(x + w * (i + 0.5 + row * 0.5) / n, y - 4 - row * r * 1.35 - r), (x + w * (i + 0.5 + row * 0.5) / n + 3, y - 8 - row * r * 1.35 - r)], DARKLEAF, 3))
    out.append(rect(x, y, w, 34, WOOD, 3) + rect(x, y + 12, w, 4, DARKWOOD))
    return "".join(out)


def awning(x, y, w, colors, n=10, drop=34):
    k = w / n
    return "".join(path(f"M{x + i * k:.1f} {y} h{k:.1f} v{drop} a{k / 2:.1f} {k / 2.6:.1f} 0 0 1 -{k:.1f} 0 Z", colors[i % 2]) for i in range(n))


def umbrella(x, y, s, color):
    return group([rect(-4, -170, 8, 172, DARKWOOD), path("M-95 -150 C-60 -215 60 -215 95 -150 Z", color), path("M-32 -150 C-24 -205 24 -205 32 -150 Z", shade(color, 1.0 if color == WHITE else .9))], x, y, s)


def church(x, y, s, wall="#EAD9B8", roof=TERRA):
    return group([rect(-130, -210, 180, 210, wall), poly([(-145, -205), (-40, -290), (65, -205)], roof), circle(-40, -165, 24, BLUE), rect(-64, -90, 48, 90, DARKWOOD, 22), rect(-64, -40, 48, 40, DARKWOOD),
                  rect(62, -330, 66, 330, shade(wall, .95)), poly([(54, -328), (95, -400), (136, -328)], roof), rect(80, -300, 30, 46, NAVY, 14), circle(95, -215, 17, WHITE), line([(95, -215), (95, -226)], NAVY, 3), line([(95, -215), (103, -212)], NAVY, 3),
                  rect(92, -428, 6, 32, NAVY), rect(85, -418, 20, 5, NAVY)], x, y, s)


def house(x, y, w, h, wall, shutters=DARKLEAF, door=False, cols=2, rows=2):
    out = [rect(x, y - h, w, h, wall), poly([(x - 10, y - h), (x + w + 10, y - h), (x + w - 6, y - h - 26), (x + 6, y - h - 26)], TERRA)]
    for r in range(rows):
        for c in range(cols):
            cx, cy = x + w * (c + .5) / cols, y - h + 34 + r * 78
            out.append(rect(cx - 13, cy, 26, 42, "#6C8CA8") + rect(cx - 25, cy - 1, 12, 44, shutters) + rect(cx + 13, cy - 1, 12, 44, shutters))
    return "".join(out)


def svg(items, defs=""):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}"><defs>{defs}</defs>' + "".join(items) + "</svg>"


def picnic():
    o = [rect(0, 0, W, H, "#BFDDF2"), circle(1010, 110, 52, LEMON), cloud(230, 120, 1.3), cloud(620, 80, 1.0), cloud(820, 165, .8),
         path("M0 330 C200 250 380 300 560 270 C760 235 980 290 1200 250 V480 H0 Z", "#9DBF8A"),
         ellipse(720, 372, 420, 48, "#7FB4DA"), ellipse(700, 366, 330, 26, "#9CC8E8"),
         path("M0 395 C240 350 420 410 640 405 C880 400 1040 360 1200 392 V800 H0 Z", "#8DBB6B"), path("M0 560 C300 510 800 600 1200 540 V800 H0 Z", "#7FAF5E"),
         tree(110, 455, 1.35), tree(1105, 440, 1.25), tree(330, 392, .6, DARKLEAF), tree(905, 372, .55, DARKLEAF), tree(1000, 380, .5)]
    # The children and the ball.
    o += [person(885, 520, .62, 1, "brown", "short", LEMON, BLUE, lh=(-58, -190), rh=(56, -165), lf=(-22, 0), rf=(44, -26), rk=-1, look=1),
          circle(960, 498, 17, WHITE) + path("M950 486 l9 6 -3 10 -10 1 -4 -9 Z", NAVY) + path("M966 500 l9 -2 M961 505 l3 9", "none", f'stroke="{NAVY}" stroke-width="2"'),
          person(1050, 535, .6, 1, "blond", "tail", TERRA, NAVY, lh=(-52, -210), rh=(50, -205), lf=(-26, 0), rf=(22, -4), look=-1)]
    # The blanket, with everything on it.
    o += [poly([(190, 640), (900, 620), (1010, 770), (110, 785)], "#E9E0CC")]
    for i in range(1, 9):
        t = i / 9
        o.append(line([(190 + 710 * t, 640 - 20 * t), (110 + 900 * t, 785 - 15 * t)], TERRA, 5, 'opacity=".55"'))
    for t in (.2, .45, .72):
        o.append(line([(190 - 80 * t, 640 + 145 * t), (900 + 110 * t, 620 + 150 * t)], TERRA, 5, 'opacity=".55"'))
    # Grandmother reading on the blanket, father with the watermelon, mother, grandfather.
    o += [person(290, 708, 1.02, 0, "grey", "bun", "#8E7BB0", "#5E5387", hip=-34, lf=(66, 0), rf=(88, 2), lk=-1, rk=-1, lh=(24, -84), rh=(66, -84), lb=-1, rb=1, look=1, glasses=True,
                 over=[book(47, -72, WHITE, 66, True), circle(20, -82, 9, SKINS[0]), circle(74, -82, 9, SKINS[0])]),
          person(700, 712, 1.05, 1, "brown", "short", BLUE, SAND, hip=-52, lf=(-44, 0), rf=(40, 0), lk=1, rk=-1, lh=(-46, -46), rh=(8, -62), look=-1, beard=True),
          person(480, 668, .98, 0, "red", "long", WHITE, TERRA, hip=-34, lf=(60, 2), rf=(76, 6), lk=-1, rk=-1, lh=(-22, -30), rh=(40, -78), rb=1, look=1, held=[cup(48, -72, LEMON)]),
          person(872, 690, .98, 0, "grey", "bald", OLIVE, DARKWOOD, hip=-34, lf=(-62, 6), rf=(-46, 10), lk=1, rk=1, lh=(-40, -60), rh=(36, -28), look=-1, glasses=True)]
    o += [ellipse(610, 742, 88, 14, WHITE), path("M540 738 A70 62 0 0 1 680 738 Z", "#3F7A3C"), path("M620 738 L610 678 A70 62 0 0 1 680 738 Z", "#D9463C"), path("M548 738 A62 54 0 0 1 612 684", "none", 'stroke="#79B26A" stroke-width="7"'),
          "".join(circle(a, b, 2.8, "#2B2320") for a, b in ((636, 712), (650, 724), (632, 728), (660, 712))), line([(706, 652), (672, 700)], GREY, 8), line([(712, 644), (704, 656)], DARKWOOD, 11),
          rect(380, 700, 92, 52, WOOD, 8), rect(380, 716, 92, 6, DARKWOOD), path("M392 702 C396 650 456 650 460 702", "none", f'stroke="{DARKWOOD}" stroke-width="8"'),
          ellipse(780, 752, 44, 9, WHITE), "".join(circle(a, 746 - b, 10, c) for a, b, c in ((760, 0, RED), (780, 0, LEMON), (800, 0, RED), (770, 14, OLIVE), (790, 14, RED)))]
    return svg(o)


def metro():
    o = [rect(0, 0, W, H, "#E7E0D0")]
    for y in range(0, 470, 44):
        o.append(line([(0, y), (W, y)], "#D5CBB5", 2))
        for x in range(0 if (y // 44) % 2 else 44, W, 88):
            o.append(line([(x, y), (x, y + 44)], "#D5CBB5", 2))
    o += [rect(0, 0, W, 40, "#5B6874"), "".join(rect(x, 14, 130, 12, "#FFF6D8", 6) for x in range(40, W, 200))]
    # The train, with one door open.
    o += [rect(-20, 210, 800, 380, WHITE, 26), rect(-20, 470, 800, 34, TERRA), rect(-20, 210, 800, 26, NAVY, 12)]
    for x in (20, 200, 600):
        o.append(rect(x, 270, 140, 140, "#A9CBE4", 14))
    for x, sk, hr, st, tp in ((60, 1, "black", "short", BLUE), (120, 0, "blond", "long", OLIVE), (250, 2, "black", "curly", LEMON), (305, 0, "grey", "bald", NAVY), (650, 1, "brown", "long", TERRA), (705, 3, "black", "short", SAND)):
        o.append(f'<svg x="0" y="270" width="{W}" height="140" viewBox="0 270 {W} 140">' + person(x, 590, .92, sk, hr, st, tp, NAVY, mouth="flat") + "</svg>")
    o += [rect(388, 262, 164, 328, "#4C5C6A", 8), rect(400, 274, 140, 316, "#FBE9BF")]
    o.append(f'<svg x="400" y="274" width="140" height="316" viewBox="400 274 140 316">' + person(425, 600, .95, 0, "red", "bun", LEAF, NAVY, mouth="flat", look=1) + person(520, 602, .98, 2, "black", "short", "#7C6BA0", NAVY, mouth="flat", look=-1) + "</svg>")
    # The board and the sign.
    o += [rect(820, 74, 340, 132, "#1D2A35", 10), text(840, 112, "METRO  LINEA 2", 24, WHITE, "start"), text(840, 150, "Centrale", 26, LEMON, "start"), text(1140, 150, "18:12", 26, LEMON, "end"),
          text(840, 188, "RITARDO 10 MIN", 26, "#FF9B6B", "start"), rect(900, 40, 8, 36, "#5B6874"), rect(1070, 40, 8, 36, "#5B6874"), circle(1120, 104, 0, RED)]
    # Platform.
    o += [rect(0, 590, W, 210, "#C9BFAA"), rect(0, 590, W, 20, LEMON), "".join(circle(x, 600, 4, "#C99A2E") for x in range(12, W, 24))]
    # The man with the suitcase getting on.
    o += [person(452, 690, 1.12, 0, "brown", "short", NAVY, "#4A4F58", lf=(-20, 2), rf=(30, -48), rk=1, lh=(-62, -120), rh=(56, -190), lean=5, mouth="flat", look=1),
          rect(330, 610, 74, 100, TERRA, 10), rect(340, 625, 54, 6, shade(TERRA)), rect(340, 685, 54, 6, shade(TERRA)), line([(352, 610), (352, 572), (384, 572), (384, 610)], "#3B2F2A", 7), circle(345, 716, 8, "#2B2320"), circle(390, 716, 8, "#2B2320")]
    # The crowd: nearly everyone looks at a phone.
    def reader(x, y, s, sk, hr, st, tp, bt, look, **k):
        d = 26 * look
        return person(x, y, s, sk, hr, st, tp, bt, look=look, mouth="flat", lh=(d - 9, -168), rh=(d + 14, -164), lb=1, rb=-1, over=[phone(d + 3, -180)], **k)
    o += [reader(90, 700, 1.05, 1, "black", "short", OLIVE, NAVY, 1), reader(1130, 690, 1.04, 2, "black", "curly", LEMON, "#5E5387", -1), reader(660, 700, 1.06, 3, "black", "short", "#E8E1D2", BLUE, 1, beard=True),
          reader(215, 755, 1.2, 0, "blond", "long", "#7FA8CC", "#3F4B57", 1), reader(1000, 740, 1.16, 0, "grey", "short", "#6D7D8B", "#3F4B57", -1, glasses=True)]
    # The girl with headphones, smiling, in front.
    o += [person(812, 772, 1.28, 0, "red", "long", TERRA, NAVY, phones=True, lh=(-30, -130), rh=(28, -176), rb=-1, look=0, behind=[rect(-40, -222, 80, 92, LEMON, 16)]),
          reader(560, 782, 1.24, 1, "brown", "tail", LEAF, "#4A4F58", 1)]
    return svg(o)


def library():
    o = [rect(0, 0, W, H, "#EFE4CC")]
    import random
    rnd = random.Random(4)
    for bx in (0, 250, 770, 1000):
        o += [rect(bx, 40, 230, 440, DARKWOOD, 6), rect(bx + 10, 50, 210, 420, "#A87C52")]
        for sy in range(5):
            y = 50 + (sy + 1) * 84
            x = bx + 14
            while x < bx + 206:
                w, h = rnd.randint(10, 20), rnd.randint(48, 70)
                if x + w > bx + 216:
                    break
                o.append(rect(x, y - 8 - h, w, h, rnd.choice([NAVY, TERRA, OLIVE, LEMON, BLUE, RED, CREAM, "#7C6BA0"]), 2))
                x += w + 1.5
            o.append(rect(bx + 6, y - 8, 218, 8, DARKWOOD))
    o += [rect(500, 40, 250, 300, "#BBD9EE", 8), line([(625, 40), (625, 340)], WHITE, 8), line([(500, 190), (750, 190)], WHITE, 8), rect(500, 40, 250, 300, "none", 8, f'stroke="{WHITE}" stroke-width="12"'), rect(0, 480, W, 320, "#C9A172"), rect(0, 480, W, 10, "#AE8558")]
    # The portable whiteboard and the girl who explains.
    o += [line([(830, 620), (850, 250)], GREY, 9), line([(1130, 620), (1110, 250)], GREY, 9), rect(820, 190, 320, 220, WHITE, 8, f'stroke="{GREY}" stroke-width="8"'),
          path("M860 370 C900 250 960 250 1000 330 S1070 340 1100 240", "none", f'stroke="{TERRA}" stroke-width="6"'), line([(856, 222), (856, 380), (1108, 380)], NAVY, 4), text(935, 240, "y = f(x)", 26, NAVY), circle(960, 278, 8, NAVY),
          person(780, 640, 1.18, 1, "black", "tail", TERRA, NAVY, rh=(92, -232), lh=(-30, -140), rb=1, look=-1, mouth="smile", held=[]), line([(888, 366), (900, 356)], NAVY, 7)]
    # Students behind the table.
    o += [person(210, 720, 1.12, 0, "brown", "short", BLUE, NAVY, hip=-92, lh=(-6, -152), rh=(34, -148), look=1, mouth="flat"),
          person(415, 712, 1.1, 3, "black", "curly", LEMON, NAVY, hip=-92, lh=(-26, -148), rh=(30, -196), rb=-1, look=1, held=[cup(34, -192)]),
          person(600, 712, 1.1, 0, "blond", "long", LEAF, NAVY, hip=-92, lh=(-24, -148), rh=(20, -148), look=1, glasses=True, mouth="flat")]
    # The table and its cheerful mess.
    o += [poly([(110, 570), (740, 570), (830, 690), (40, 690)], WOOD), rect(40, 690, 790, 26, DARKWOOD, 4), rect(80, 716, 26, 84, DARKWOOD), rect(764, 716, 26, 84, DARKWOOD)]
    o += [poly([(180, 590), (268, 590), (262, 640), (164, 640)], WHITE), "".join(line([(190 - i, 602 + i * 9), (250 - i, 602 + i * 9)], GREY, 2.5) for i in range(4)), line([(250, 556), (232, 606)], NAVY, 6),
          laptop(600, 610, 1.15), book(330, 640, TERRA, 80), book(334, 630, NAVY, 74), book(326, 620, LEMON, 70), book(465, 668, "#F8F2E2", 96, True), poly([(660, 630), (735, 622), (750, 668), (672, 676)], WHITE), poly([(690, 610), (752, 616), (742, 656), (682, 648)], "#F8F2E2"),
          "".join(line([(690 + i * 2, 640 + i * 9), (730 + i * 2, 635 + i * 9)], GREY, 2.5) for i in range(3)), line([(120, 662), (170, 652)], LEMON, 7), line([(520, 636), (556, 646)], RED, 6), book(110, 680, OLIVE, 70)]
    # One more student, seen from behind, and a bag on the floor.
    o += [rect(905, 690, 100, 90, NAVY, 20), rect(922, 726, 66, 40, BLUE, 10), path("M930 692 C932 660 978 660 980 692", "none", f'stroke="{NAVY}" stroke-width="9"')]
    return svg(o)


def market_square():
    o = [rect(0, 0, W, H, "#BFDDF2"), circle(180, 100, 48, LEMON), cloud(470, 90, 1.1), cloud(900, 70, .9),
         house(-20, 450, 170, 250, "#F0D29A"), house(150, 450, 150, 220, "#E9B48C", BLUE), house(905, 450, 150, 235, "#F3DFB3"), house(1055, 450, 170, 265, "#E4A583", DARKLEAF),
         church(520, 452, 1.0), rect(0, 446, W, 354, "#DCCDB0")]
    for y in (500, 560, 630, 715):
        o.append(line([(0, y), (W, y)], "#CDBD9E", 3))
    # The bar's tables at the back.
    o += [awning(690, 340, 200, [NAVY, WHITE], 8, 20), rect(700, 362, 180, 88, "#B98A62"), rect(716, 372, 60, 78, "#6C8CA8"), rect(800, 372, 64, 50, "#6C8CA8"), text(790, 334, "BAR", 24, NAVY)]
    for x in (700, 790, 880):
        o += [ellipse(x, 470, 30, 7, WHITE), rect(x - 3, 470, 6, 34, "#5B6874"), ellipse(x, 505, 16, 4, "#5B6874"), rect(x - 48, 464, 5, 38, TERRA), rect(x - 48, 482, 18, 5, TERRA), rect(x - 34, 482, 4, 20, TERRA)]
    o += [person(862, 512, .52, 2, "grey", "short", OLIVE, NAVY, hip=-70, lf=(26, 0), rf=(34, 0), lk=-1, rk=-1, look=1), cup(886, 468)]
    # Another stall further back.
    o += [rect(60, 385, 8, 150, DARKWOOD), rect(272, 385, 8, 150, DARKWOOD), awning(44, 356, 252, [OLIVE, WHITE], 9, 24), person(170, 545, .62, 2, "black", "bun", TERRA, NAVY), crate(70, 490, 98, OLIVE, 6, 1, 9), crate(172, 490, 98, RED, 6, 1, 9), rect(66, 520, 210, 24, WOOD)]
    # The fruit stall in the foreground.
    o += [rect(118, 300, 12, 400, DARKWOOD), rect(648, 300, 12, 400, DARKWOOD), person(300, 720, 1.22, 1, "black", "short", WHITE, NAVY, apron=LEAF, lh=(-52, -132), rh=(78, -186), rb=1, look=1, beard=True),
          awning(92, 262, 594, [TERRA, WHITE], 13, 44), rect(120, 610, 540, 170, WOOD, 4), rect(120, 640, 540, 6, DARKWOOD), rect(120, 700, 540, 6, DARKWOOD),
          crate(128, 590, 124, "#E8892F", 6, 2, 13), crate(258, 590, 124, RED, 6, 2, 13), crate(388, 590, 124, LEMON, 6, 2, 13), crate(518, 590, 134, LEAF, 6, 2, 14),
          rect(286, 634, 70, 34, WHITE, 3), text(321, 659, "€ 2", 22, NAVY), rect(546, 634, 78, 34, WHITE, 3), text(585, 659, "€ 1,80", 20, NAVY)]
    # The old lady, chatting.
    o += [person(745, 772, 1.18, 0, "grey", "bun", "#8E7BB0", "#5E5387", skirt=True, lh=(-58, -178), rh=(38, -118), lb=1, look=-1, glasses=True), rect(772, 632, 60, 62, TERRA, 8), path("M784 634 C786 604 820 604 822 634", "none", f'stroke="{DARKWOOD}" stroke-width="6"')]
    # The two young people on the right, with one phone.
    o += [person(985, 768, 1.2, 1, "black", "short", LEMON, BLUE, lh=(-28, -132), rh=(46, -170), look=1), person(1098, 768, 1.16, 0, "brown", "long", TERRA, NAVY, lh=(-34, -176), rh=(32, -126), lb=1, look=-1), group([phone(0, 0)], 1050, 552, 1.3)]
    return svg(o)


def train():
    o = [rect(0, 0, W, H, "#E9E2D2"), rect(0, 0, W, 70, "#C9D3DB"), "".join(rect(x, 24, 180, 14, "#FFF6D8", 7) for x in (90, 510, 930))]
    # Two windows onto the misty hills.
    for x in (70, 640):
        o.append(f'<svg x="{x}" y="130" width="490" height="290" viewBox="0 0 490 290">' + rect(0, 0, 490, 290, "#DDE5E8") + path("M0 150 C90 90 180 130 270 100 S430 90 490 130 V290 H0 Z", "#B9C9BE") + rect(0, 105, 490, 34, "#F0F3F2", 0, 'opacity=".75"')
                 + path("M0 190 C120 150 220 200 330 170 S450 170 490 185 V290 H0 Z", "#9DB593") + cypress(120, 196, .42) + cypress(148, 200, .36) + cypress(400, 186, .4) + rect(0, 178, 490, 26, "#F0F3F2", 0, 'opacity=".6"')
                 + path("M0 226 L490 214 V290 H0 Z", "#B7B66E") + "".join(line([(i * 60 - 60, 290), (i * 40 + 90, 222)], "#A3A25C", 4) for i in range(9)) + "</svg>")
        o.append(rect(x, 130, 490, 290, "none", 26, 'stroke="#8794A0" stroke-width="16"'))
    o += [rect(0, 88, W, 16, "#8794A0"), rect(120, 60, 120, 32, TERRA, 8), rect(280, 52, 90, 40, NAVY, 10), rect(760, 58, 140, 34, OLIVE, 8)]
    # Seats and passengers at the back.
    def seat(x, y, s=1.0, c=BLUE):
        return group([rect(-62, -250, 124, 200, c, 22), rect(-44, -262, 88, 60, shade(c), 18), rect(-70, -70, 140, 40, shade(c), 14)], x, y, s)
    for x, sk, hr, st, tp, gl in ((150, 1, "grey", "bald", OLIVE, True), (300, 0, "blond", "long", "#7C6BA0", False), (900, 2, "black", "curly", LEMON, False), (1060, 0, "brown", "short", LEAF, False)):
        o += [seat(x, 660), person(x, 690, 1.0, sk, hr, st, tp, NAVY, hip=-88, lf=(-16, 0), rf=(16, 0), look=1, mouth="flat", glasses=gl)]
    for x, sk, hr, st, tp in ((470, 3, "black", "short", "#E8E1D2"), (1165, 1, "black", "bun", TERRA)):
        o += [line([(x + 22, 84), (x + 22, 260)], "#8794A0", 6), circle(x + 22, 270, 13, "none", 'stroke="#8794A0" stroke-width="6"'), person(x, 700, 1.18, sk, hr, st, tp, NAVY, rh=(20, -330), rb=1, lh=(-32, -126), mouth="flat", look=-1)]
    o += [rect(0, 690, W, 110, "#8C99A4"), rect(0, 690, W, 8, "#74818C")]
    # In front: the girl at the computer, and the man standing beside her with the newspaper.
    o += [seat(610, 800, 1.35, NAVY), person(610, 812, 1.36, 0, "red", "long", TERRA, "#3F4B57", hip=-96, lf=(-14, 0), rf=(18, 0), lh=(-26, -142), rh=(28, -142), mouth="flat", look=0),
          rect(478, 668, 270, 16, WOOD, 6), rect(604, 684, 14, 116, DARKWOOD), laptop(612, 668, 1.25), cup(712, 668)]
    o += [person(845, 792, 1.42, 1, "brown", "short", "#4A5D70", "#2F3B47", lh=(-44, -166), rh=(46, -166), mouth="flat", look=0, glasses=True,
                 held=[rect(-50, -206, 100, 72, WHITE, 3), line([(0, -206), (0, -134)], "#C9C2B2", 3), text(-25, -190, "GIORNALE", 7.5, NAVY), rect(-44, -182, 36, 20, GREY, 1), "".join(line([(-44, -154 + i * 7), (-10, -154 + i * 7)], GREY, 2) for i in range(3)), "".join(line([(8, -196 + i * 8), (42, -196 + i * 8)], GREY, 2) for i in range(7))])]
    return svg(o)


def kitchen():
    o = [rect(0, 0, W, H, "#F6E7C8")]
    for x in range(0, W, 60):
        for y in range(250, 430, 60):
            o.append(rect(x + 2, y + 2, 56, 56, WHITE if (x // 60 + y // 60) % 2 else "#DCE8F3", 3) + circle(x + 30, y + 31, 8, NAVY if (x // 60 + y // 60) % 2 else TERRA, 'opacity=".55"'))
    o += [rect(420, 40, 260, 200, "#BFDDF2", 6), circle(610, 90, 22, LEMON), path("M420 200 C500 160 600 190 680 170 V240 H420 Z", "#9DBF8A"), line([(550, 40), (550, 240)], WHITE, 8), rect(420, 40, 260, 200, "none", 6, f'stroke="{WHITE}" stroke-width="12"'),
          rect(40, 40, 330, 170, WOOD, 8), rect(52, 52, 148, 146, "#C99A66", 4), rect(210, 52, 148, 146, "#C99A66", 4), circle(188, 128, 6, DARKWOOD), circle(222, 128, 6, DARKWOOD), rect(730, 40, 430, 14, DARKWOOD), "".join(rect(750 + i * 52, 0 + 10, 34, 30, c, 6) for i, c in enumerate([TERRA, WHITE, OLIVE, NAVY, LEMON, WHITE, TERRA]))]
    # Paper garland: they are celebrating something.
    o += [path("M700 74 C820 190 1040 190 1190 84", "none", f'stroke="{NAVY}" stroke-width="3"')]
    for i, c in enumerate([TERRA, LEMON, LEAF, NAVY, TERRA, LEMON, LEAF]):
        t = (i + 1) / 8
        x = (1 - t) ** 3 * 700 + 3 * (1 - t) ** 2 * t * 820 + 3 * (1 - t) * t * t * 1040 + t ** 3 * 1190
        y = (1 - t) ** 3 * 74 + 3 * (1 - t) ** 2 * t * 190 + 3 * (1 - t) * t * t * 190 + t ** 3 * 84
        o.append(poly([(x - 16, y), (x + 16, y), (x, y + 32)], c))
    # Cooks behind the counter.
    o += [person(200, 690, 1.24, 0, "brown", "bun", TERRA, NAVY, apron=WHITE, lh=(-20, -196), rh=(34, -196), look=1),
          person(490, 690, 1.28, 1, "black", "short", BLUE, NAVY, apron=LEMON, lh=(-40, -190), rh=(44, -214), rb=-1, look=1, beard=True),
          rect(0, 446, 700, 26, STONE, 4), rect(0, 472, 700, 328, "#D89A63"), "".join(rect(12 + i * 172, 490, 158, 300, "#C98850", 6) + circle(150 + i * 172, 560, 6, DARKWOOD) for i in range(4))]
    o += [rect(120, 436, 170, 12, WOOD, 5), "".join(circle(a, 430, 9, c) for a, c in ((262, RED), (278, RED), (270, RED))), "".join(ellipse(a, 431, 10, 5, LEAF) for a in (140, 156, 172)), line([(238, 440), (290, 408)], GREY, 8), line([(214, 434), (238, 418)], DARKWOOD, 0),
          rect(60, 414, 44, 34, OLIVE, 8), ellipse(82, 414, 22, 7, LEAF), rect(496, 384, 124, 62, "#5B6874", 10), rect(486, 384, 144, 10, "#44515C", 5), line([(546, 410), (556, 340)], WOOD, 9), "".join(path(f"M{x} 352 c-12 -16 12 -24 0 -42", "none", 'stroke="#FFFFFF" stroke-width="6" stroke-linecap="round" opacity=".8"') for x in (520, 590)), rect(640, 404, 22, 42, "#7FA35B", 6), rect(646, 390, 10, 16, "#7FA35B")]
    # The children laying the table, and grandmother with a cake.
    o += [person(1080, 640, 1.16, 0, "grey", "bun", "#8E7BB0", "#5E5387", skirt=True, lh=(-52, -176), rh=(8, -176), look=-1, glasses=True, held=[rect(-68, -196, 80, 26, "#F4D9C6", 6), rect(-68, -202, 80, 12, WHITE, 6), "".join(rect(-58 + i * 20, -218, 4, 17, TERRA) + circle(-56 + i * 20, -222, 4, LEMON) for i in range(4)), ellipse(-28, -168, 52, 7, GREY)]),
          person(800, 652, .84, 1, "brown", "short", LEAF, NAVY, lh=(-30, -120), rh=(56, -150), rb=1, look=1), person(955, 640, .8, 0, "blond", "tail", LEMON, TERRA, skirt=True, lh=(-46, -142), rh=(34, -130), look=-1)]
    o += [poly([(760, 590), (1150, 590), (1200, 690), (700, 690)], WHITE), rect(700, 690, 500, 40, "#EFE7D4"), "".join(rect(700 + i * 50, 690, 25, 40, "#F2B9A0") for i in range(10)), rect(740, 730, 24, 70, DARKWOOD), rect(1130, 730, 24, 70, DARKWOOD)]
    for x, y in ((800, 652), (930, 656), (1060, 652), (850, 610), (1010, 610)):
        o += [ellipse(x, y, 36, 11, "#D9E5F0"), ellipse(x, y - 1, 24, 7, WHITE), line([(x + 44, y + 6), (x + 40, y - 10)], GREY, 4)]
    o += ["".join(path(f"M{x} {y} v-16 M{x - 10} {y - 38} q10 32 20 0 Z", RED, f'stroke="{GREY}" stroke-width="3"') for x, y in ((870, 640), (990, 644))), rect(912, 566, 40, 50, NAVY, 10), "".join(circle(932 + a, 556 + b, 11, c) for a, b, c in ((-16, 0, TERRA), (0, -12, LEMON), (16, 0, TERRA)))]
    return svg(o)


def market_autumn():
    o = [rect(0, 0, W, H, "#DCE3E6"), cloud(300, 90, 1.3, .7), cloud(760, 70, 1.1, .7),
         house(-20, 430, 190, 250, "#E9C48C"), house(170, 430, 170, 225, "#DDA27C", BLUE), house(340, 430, 160, 250, "#EED9AE"), house(840, 430, 180, 240, "#E3B187", BLUE), house(1020, 430, 200, 262, "#EFD7A6"),
         rect(500, 214, 340, 216, "#F1E0BC"), "".join(path(f"M{516 + i * 82} 430 V340 a30 34 0 0 1 60 0 V430 Z", "#9C7B5B") for i in range(4)), poly([(488, 214), (852, 214), (836, 188), (504, 188)], TERRA), "".join(rect(530 + i * 82, 240, 32, 48, "#6C8CA8") for i in range(4)),
         rect(0, 428, W, 372, "#D3C3A4")]
    for y in (480, 545, 620, 710):
        o.append(line([(0, y), (W, y)], "#C2B190", 3))
    o += [umbrella(560, 520, .95, WHITE), umbrella(720, 508, .85, TERRA), umbrella(860, 526, .95, LEMON), umbrella(430, 505, .8, OLIVE)]
    for x in (560, 720, 860):
        o += [ellipse(x, 500, 34, 8, WOOD), rect(x - 3, 500, 6, 30, DARKWOOD)]
    o += [person(770, 560, .6, 2, "black", "short", NAVY, "#4A4F58", look=1), person(812, 560, .58, 0, "blond", "long", TERRA, NAVY, look=-1)]
    o += [tree(1130, 520, 1.15, "#D08A3A"), tree(60, 500, 1.0, "#C46A35")]
    for x, y, c in ((1010, 560, TERRA), (1060, 600, LEMON), (930, 740, "#D08A3A"), (1150, 640, TERRA), (820, 600, LEMON), (700, 610, TERRA), (1100, 760, LEMON), (60, 560, LEMON)):
        o.append(path(f"M{x} {y} q10 -14 22 -4 q-6 14 -22 4 Z", c))
    # The stall: apples and pumpkins, the seller and the old lady.
    o += [rect(60, 280, 12, 420, DARKWOOD), rect(560, 280, 12, 420, DARKWOOD), person(250, 720, 1.24, 0, "brown", "short", OLIVE, NAVY, apron=NAVY, lh=(-46, -140), rh=(104, -196), rb=1, look=1, beard=True, hat="#6B5A48"),
          awning(36, 244, 562, [LEAF, WHITE], 13, 44), rect(62, 610, 510, 180, WOOD, 4), rect(62, 646, 510, 6, DARKWOOD), rect(62, 706, 510, 6, DARKWOOD), crate(70, 590, 150, RED, 7, 2, 13), crate(394, 590, 170, "#9DB34A", 8, 2, 13)]
    for x, y, s in ((258, 606, 1.0), (330, 606, 1.15), (296, 572, .85)):
        o.append(group([ellipse(-20, -18, 18, 22, "#D9772B"), ellipse(20, -18, 18, 22, "#D9772B"), ellipse(0, -18, 20, 24, "#EB8C38"), rect(-4, -50, 8, 14, DARKLEAF, 3)], x, y, s))
    o += [rect(118, 634, 72, 34, WHITE, 3), text(154, 659, "MELE", 20, NAVY), path("M372 452 h52 l6 62 h-64 Z", "#C9A273"), path("M372 452 l8 -8 8 8 8 -8 8 8 8 -8 8 8", "#C9A273"),
          person(610, 776, 1.2, 0, "grey", "bun", "#A34A3A", "#4A4F58", skirt=True, lh=(-92, -158), rh=(38, -120), lb=1, look=-1, glasses=True), circle(500, 580, 13, RED),
          rect(634, 630, 56, 64, "#D8B36A", 8), path("M644 632 C646 600 680 600 682 632", "none", f'stroke="{DARKWOOD}" stroke-width="6"')]
    # The young man photographing the stalls.
    o += [person(960, 778, 1.24, 1, "black", "curly", BLUE, "#5B4636", lh=(-74, -212), rh=(-46, -190), lb=-1, rb=1, look=-1, over=[rect(-84, -246, 22, 42, "#26323D", 5), rect(-81, -242, 5, 34, "#8FC1EA", 2), circle(-74, -208, 9, SKINS[1])], behind=[rect(-14, -224, 62, 96, TERRA, 16)])]
    return svg(o)


def beach():
    o = [rect(0, 0, W, H, "#BFE0F4"), circle(180, 110, 56, LEMON), cloud(520, 90, 1.1), cloud(900, 130, .9),
         path("M880 300 C960 230 1080 220 1200 240 V330 H880 Z", "#8FB07A"), rect(1078, 130, 34, 120, WHITE, 4), rect(1078, 160, 34, 18, RED), rect(1078, 200, 34, 18, RED), rect(1072, 116, 46, 16, NAVY, 4), circle(1095, 108, 12, LEMON),
         rect(0, 300, W, 200, "#4F9CC9"), rect(0, 300, W, 40, "#3F87B5")]
    for i, (x, y) in enumerate([(80, 350), (330, 380), (560, 345), (820, 372), (1020, 352), (200, 420), (690, 430), (960, 430)]):
        o.append(path(f"M{x} {y} q14 -9 28 0 q14 9 28 0", "none", 'stroke="#DCEFF9" stroke-width="4" stroke-linecap="round"'))
    # The sailing boat and the woman swimming.
    o += [path("M560 322 h110 l-20 26 h-70 Z", TERRA), rect(611, 210, 5, 112, DARKWOOD), poly([(620, 216), (620, 312), (678, 312)], WHITE), poly([(606, 230), (606, 312), (566, 312)], "#F4E3C2"),
          circle(395, 408, 15, SKINS[1]), path("M380 404 C382 386 408 386 410 404 Z", RED), line([(410, 420), (436, 398), (456, 414)], SKINS[1], 9), ellipse(405, 426, 44, 6, "#DCEFF9")]
    o += [path("M0 486 C200 462 420 512 640 488 C860 466 1040 506 1200 480 V800 H0 Z", "#F1DDAE"), path("M0 486 C200 462 420 512 640 488 C860 466 1040 506 1200 480 V494 C1040 520 860 480 640 502 C420 526 200 476 0 500 Z", WHITE, 'opacity=".8"')]
    # Umbrellas further back.
    for x, c in ((700, LEAF), (860, LEMON), (1020, BLUE)):
        o += [umbrella(x, 590, .72, c), rect(x + 22, 572, 62, 10, WHITE, 4), rect(x + 26, 582, 5, 16, DARKWOOD), rect(x + 74, 582, 5, 16, DARKWOOD), line([(x + 82, 574), (x + 104, 548)], WHITE, 9)]
    # The girl reading under the red umbrella.
    o += [umbrella(210, 700, 1.55, RED), poly([(90, 690), (420, 690), (460, 740), (60, 740)], "#7FA8CC"), line([(82, 706), (432, 706)], WHITE, 6), line([(72, 724), (446, 724)], WHITE, 6),
          person(270, 716, 1.05, 0, "red", "tail", LEAF, NAVY, skirt=True, hip=-34, lf=(66, 0), rf=(88, 2), lk=-1, rk=-1, lh=(24, -84), rh=(66, -84), lb=-1, rb=1, look=1, over=[book(47, -72, WHITE, 60, True)], hat=LEMON),
          rect(110, 664, 46, 44, TERRA, 8), path("M118 666 C120 640 146 640 148 666", "none", f'stroke="{DARKWOOD}" stroke-width="5"')]
    # Two children and their sandcastle.
    o += [rect(600, 676, 130, 54, "#D9BC7E", 4), rect(592, 640, 34, 90, "#CFAF6E", 3), rect(704, 640, 34, 90, "#CFAF6E", 3), rect(646, 622, 38, 70, "#CFAF6E", 3), "".join(rect(x, y, 8, 10, "#CFAF6E") for x, y in ((592, 632), (605, 632), (618, 632), (704, 632), (717, 632), (730, 632), (646, 614), (661, 614), (676, 614))),
          path("M654 730 v-22 a11 11 0 0 1 22 0 v22 Z", "#A98A4E"), line([(665, 614), (665, 580)], DARKWOOD, 4), poly([(667, 580), (694, 589), (667, 598)], RED),
          person(545, 748, .74, 1, "black", "curly", LEMON, BLUE, hip=-52, lf=(-26, 0), rf=(30, 0), lk=1, rk=-1, lh=(20, -44), rh=(62, -70), rb=1, look=1),
          person(800, 748, .72, 0, "blond", "bun", "#8E7BB0", TERRA, hip=-52, lf=(-30, 0), rf=(26, 0), lk=1, rk=-1, lh=(-66, -78), rh=(-10, -40), look=-1), path("M700 742 h34 l-5 34 h-24 Z", BLUE), line([(752, 756), (780, 772)], RED, 7)]
    # The man selling ice cream from his cart.
    o += [person(1100, 742, 1.12, 2, "black", "short", WHITE, NAVY, apron=TERRA, lh=(-60, -176), rh=(40, -128), lb=1, look=-1, hat=WHITE, over=[poly([(-68, -182), (-52, -182), (-60, -150)], WOOD), circle(-60, -192, 12, PEACH), circle(-60, -207, 10, LEAF)]),
          rect(930, 652, 230, 96, WHITE, 10), rect(930, 676, 230, 16, TERRA), text(1045, 728, "GELATI", 28, NAVY), circle(975, 760, 24, "#3B4A57"), circle(975, 760, 9, GREY), circle(1118, 760, 24, "#3B4A57"), circle(1118, 760, 9, GREY)]
    return svg(o)


def trattoria():
    o = [rect(0, 0, W, H, "#24395C"), circle(1050, 90, 34, "#F6EFD2"), "".join(circle(x, y, 2.4, "#F6EFD2") for x, y in ((90, 60), (210, 120), (420, 50), (640, 90), (800, 40), (930, 130), (1140, 170)))]
    # The house with the lit door and windows.
    o += [rect(120, 130, 820, 370, "#D9925F"), poly([(90, 134), (970, 134), (940, 92), (120, 92)], "#A84F2D"), rect(200, 270, 130, 130, "#FBE3A2", 4), line([(265, 270), (265, 400)], DARKWOOD, 7), line([(200, 335), (330, 335)], DARKWOOD, 7), rect(180, 268, 18, 134, DARKLEAF), rect(332, 268, 18, 134, DARKLEAF),
          rect(700, 270, 130, 130, "#FBE3A2", 4), line([(765, 270), (765, 400)], DARKWOOD, 7), line([(700, 335), (830, 335)], DARKWOOD, 7), rect(680, 268, 18, 134, DARKLEAF), rect(832, 268, 18, 134, DARKLEAF),
          rect(450, 262, 130, 238, "#FBE3A2", 6), rect(450, 262, 130, 238, "none", 6, f'stroke="{DARKWOOD}" stroke-width="10"'), rect(360, 176, 310, 58, CREAM, 8), text(515, 216, "TRATTORIA", 36, RED)]
    for x in (200, 700):
        o += [rect(x - 8, 402, 146, 22, TERRA, 4), "".join(circle(x + 8 + i * 19, 398, 11, [RED, "#E77F9B", LEAF][i % 3]) for i in range(7))]
    o += [rect(0, 500, W, 300, "#8E7E6B"), "".join(line([(0, y), (W, y)], "#7E6F5E", 3) for y in (540, 600, 680)), tree(1090, 520, 1.3, DARKLEAF)]
    # The string of lights.
    pts = [(i * 60, 40 + 46 * math.sin(math.pi * ((i * 60) % 400) / 400)) for i in range(21)]
    o += [line(pts, "#101C30", 4), "".join(circle(x, y + 10, 9, "#FFE08A") + circle(x, y + 10, 18, "#FFE08A", 'opacity=".25"') for x, y in pts)]

    def table(x, y, w, h=26, drop=74):
        return rect(x - w / 2 + 14, y, 14, 118, DARKWOOD) + rect(x + w / 2 - 28, y, 14, 118, DARKWOOD) + rect(x - w / 2, y - h, w, h, WHITE, 6) + rect(x - w / 2, y - 6, w, drop, "#F1E4D0") + "".join(rect(x - w / 2 + i * 34, y - 6, 17, drop, "#D9594A", 0, 'opacity=".75"') for i in range(int(w // 34)))

    # The family of three at the back table on the left.
    o += [person(150, 700, .96, 1, "brown", "short", BLUE, NAVY, hip=-88, lh=(-10, -138), rh=(36, -140), look=1, beard=True), person(262, 706, .74, 0, "blond", "short", LEMON, NAVY, hip=-96, lh=(-14, -150), rh=(34, -152), look=1), person(372, 700, .94, 0, "brown", "long", LEAF, NAVY, hip=-88, lh=(-36, -140), rh=(14, -138), look=-1),
          table(262, 600, 330), ellipse(180, 578, 34, 7, "#E9E2D0"), path("M154 576 q26 -24 52 0 Z", LEMON), ellipse(342, 578, 34, 7, "#E9E2D0"), path("M316 576 q26 -24 52 0 Z", LEAF), cup(262, 576, "#A9CBE4")]
    # The couple in front, with candle and wine.
    o += [person(745, 790, 1.2, 0, "black", "bun", RED, NAVY, hip=-88, lh=(-14, -140), rh=(56, -186), rb=1, look=1), person(1035, 790, 1.22, 2, "black", "short", "#E8E1D2", NAVY, hip=-88, lh=(-56, -186), rh=(14, -140), lb=-1, look=-1, glasses=True),
          table(892, 690, 420, 28, 92), rect(884, 624, 14, 40, CREAM, 3), path("M891 600 q10 14 0 24 q-10 -10 0 -24 Z", "#FFB43A"), circle(891, 612, 26, "#FFE08A", 'opacity=".3"')]
    for gx, gy in ((813, 566), (966, 562)):
        o += [path(f"M{gx - 13} {gy - 34} h26 q2 26 -13 28 q-15 -2 -13 -28 Z", "#F3E9E9"), path(f"M{gx - 13} {gy - 24} h26 q0 17 -13 18 q-13 -1 -13 -18 Z", "#8C2338"), line([(gx, gy - 6), (gx, gy + 14)], "#F3E9E9", 4)]
    o += [rect(940, 604, 26, 62, "#2F5238", 6), rect(948, 580, 10, 28, "#2F5238"), rect(940, 624, 26, 22, CREAM)]
    # The waiter bringing two pizzas.
    def pizza(x, y):
        return ellipse(x, y + 5, 52, 9, WHITE) + ellipse(x, y, 46, 9, "#D99A4A") + ellipse(x, y - 2, 39, 6, "#D9463C") + "".join(ellipse(x + a, y - 2, 6, 2.4, WHITE) for a in (-24, -6, 14, 27)) + ellipse(x + 4, y - 3, 5, 2, LEAF)
    o += [person(560, 740, 1.16, 1, "brown", "short", WHITE, "#26323D", apron="#26323D", lh=(-80, -192), rh=(80, -192), lb=1, rb=-1, look=1, over=[pizza(-86, -204), pizza(86, -204)])]
    # The cat under the table.
    o += [ellipse(300, 742, 40, 22, "#3B3430"), circle(262, 722, 18, "#3B3430"), poly([(248, 712), (250, 692), (262, 706)], "#3B3430"), poly([(264, 706), (276, 692), (278, 712)], "#3B3430"), circle(256, 721, 3, LEMON), circle(268, 721, 3, LEMON), path("M338 744 C376 744 372 704 356 700", "none", 'stroke="#3B3430" stroke-width="10" stroke-linecap="round"')]
    return svg(o)


def moving_day():
    o = [rect(0, 0, W, H, "#CFE3F1"), cloud(980, 70, 1.0), house(-10, 520, 330, 440, "#EBC58F", DARKLEAF, cols=2, rows=3), house(330, 520, 370, 400, "#E2A07C", BLUE, cols=2, rows=2), house(710, 520, 300, 430, "#F0DDB4", TERRA, cols=2, rows=3), house(1020, 520, 220, 380, "#DDB08B", DARKLEAF, cols=2, rows=2),
         rect(0, 520, W, 60, "#D7CDBB"), rect(0, 574, W, 10, "#B7AD9B"), rect(0, 584, W, 216, "#8D949B")]
    # The open front door, and the neighbour looking out of the window.
    o += [rect(474, 372, 92, 148, "#6B4A33", 4), rect(482, 380, 76, 140, "#F6E3B5"), rect(465, 180, 100, 84, "#4C6A84", 4)]
    o.append(f'<svg x="465" y="180" width="100" height="84" viewBox="465 180 100 84">' + person(515, 372, .62, 0, "grey", "bun", "#8E7BB0", NAVY, look=1, glasses=True, lh=(-30, -160), rh=(34, -160)) + "</svg>")
    o += [rect(459, 262, 112, 10, WHITE, 3), "".join(circle(469 + i * 23, 258, 9, [RED, "#E77F9B"][i % 2]) for i in range(5))]
    # The van with its back open.
    o += [rect(20, 330, 330, 300, WHITE, 14), rect(20, 560, 330, 30, TERRA), text(150, 440, "TRASLOCHI", 34, NAVY), path("M112 480 h70 v-16 l34 28 -34 28 v-16 h-70 Z", TERRA), rect(262, 350, 92, 264, "#4B5661", 4), rect(270, 520, 40, 88, WOOD, 2), rect(312, 552, 38, 56, "#C99A66", 2), rect(276, 470, 50, 48, "#C99A66", 2), circle(100, 636, 40, "#2B3238"), circle(100, 636, 17, GREY), circle(290, 636, 40, "#2B3238"), circle(290, 636, 17, GREY), poly([(352, 612), (352, 626), (470, 690), (480, 678)], "#6B7681")]
    # Two people carrying the sofa.
    o += [person(520, 742, 1.14, 1, "black", "short", LEMON, BLUE, lh=(20, -110), rh=(56, -104), lf=(-26, 0), rf=(18, 0), look=1, mouth="flat"), person(842, 742, 1.12, 0, "red", "tail", LEAF, NAVY, lh=(-56, -104), rh=(-20, -110), lf=(-16, 0), rf=(28, 0), look=-1),
          rect(560, 560, 244, 74, "#4F7FA8", 20), rect(550, 600, 40, 66, "#416D92", 14), rect(774, 600, 40, 66, "#416D92", 14), rect(580, 620, 204, 40, "#5E92BD", 10), line([(682, 624), (682, 656)], "#416D92", 4), rect(566, 664, 12, 18, DARKWOOD), rect(786, 664, 12, 18, DARKWOOD), circle(582, 626, 11, SKINS[1]), circle(782, 626, 11, SKINS[0])]
    # Boxes, a lamp, and the dog sitting on the biggest box.
    def box(x, y, w, h, s=""):
        return rect(x, y - h, w, h, "#C99A66", 3) + rect(x, y - h, w, 8, "#B78955") + rect(x + w / 2 - 8, y - h, 16, h, "#E3C393") + (rect(x + 8, y - h / 2 - 12, w - 16, 26, "#F2E2C4", 3) + text(x + w / 2, y - h / 2 + 8, s, 17, NAVY) if s else "")
    o += [box(930, 760, 130, 96, "LIBRI"), box(1070, 760, 110, 78, "CUCINA"), box(1082, 682, 84, 60), rect(1024, 560, 7, 104, GREY), poly([(1000, 566), (1054, 566), (1042, 520), (1012, 520)], LEMON)]
    o += [ellipse(972, 634, 28, 32, "#B9793F"), circle(968, 590, 22, "#B9793F"), ellipse(950, 594, 9, 17, "#8C5A2C"), ellipse(988, 594, 9, 17, "#8C5A2C"), circle(961, 587, 3, "#2B2320"), circle(976, 587, 3, "#2B2320"), ellipse(968, 598, 6, 4, "#2B2320"), rect(956, 650, 10, 16, "#A66B34", 4), rect(976, 650, 10, 16, "#A66B34", 4), rect(952, 608, 34, 6, RED, 3)]
    # The woman holding a big plant.
    leaves = [(-46, -196, DARKLEAF), (46, -196, DARKLEAF), (-34, -222, LEAF), (34, -222, LEAF), (-13, -232, DARKLEAF), (13, -232, DARKLEAF)]
    o += [person(415, 768, 1.18, 2, "black", "curly", "#8E7BB0", "#4A4F58", lh=(-24, -122), rh=(24, -122), look=-1,
                 held=["".join(path(f"M0 -140 Q{x * .2} {y} {x} {y} Q{x * 1.1} {y + 40} 0 -140 Z", c) for x, y, c in leaves), rect(-26, -146, 52, 44, "#B5562F", 6), rect(-31, -150, 62, 11, "#C8643A", 4)])]
    return svg(o)


def bus_stop():
    o = [rect(0, 0, W, H, "#A9B7C2"), cloud(200, 60, 1.8, .55), cloud(620, 50, 2.0, .5), cloud(1040, 70, 1.8, .55), house(-20, 470, 260, 390, "#C9B08A", DARKLEAF, cols=2, rows=3), house(250, 470, 300, 360, "#C48E6E", BLUE, cols=3, rows=2), house(570, 470, 300, 400, "#CDBB95", TERRA, cols=2, rows=3), house(890, 470, 330, 370, "#BD977A", DARKLEAF, cols=3, rows=2),
         rect(376, 370, 166, 100, "#FBE3A2"), awning(368, 352, 182, [TERRA, WHITE], 8, 18), text(459, 340, "LIBRERIA", 24, WHITE), "".join(rect(386 + i * 25, 420 - (i % 3) * 5, 18, 50 + (i % 3) * 5, [NAVY, RED, OLIVE, BLUE, TERRA, LEAF][i]) for i in range(6)), 
         rect(0, 470, W, 110, "#6F7B85"), "".join(rect(x, 520, 80, 7, "#DDE2E5") for x in range(30, W, 170)), rect(0, 580, W, 14, "#BFC5C9"), rect(0, 594, W, 206, "#98A2AA")]
    # The bus arriving with its lights on.
    o += [rect(660, 262, 560, 270, "#E08A2E", 24), rect(660, 440, 560, 26, WHITE), rect(690, 300, 150, 118, "#CFE3F1", 12), "".join(rect(862 + i * 118, 300, 100, 104, "#CFE3F1", 10) for i in range(3)), rect(694, 270, 142, 28, "#1D2A35", 5), text(765, 292, "12 CENTRO", 20, LEMON), circle(684, 484, 13, "#FFF3B8"), poly([(674, 478), (674, 492), (560, 530), (560, 456)], "#FFF3B8", 'opacity=".35"'), circle(800, 536, 38, "#2B3238"), circle(800, 536, 16, GREY), circle(1080, 536, 38, "#2B3238"), circle(1080, 536, 16, GREY)]
    for x, sk, hr, st, tp in ((765, 1, "grey", "short", NAVY), (910, 0, "brown", "long", TERRA), (1030, 2, "black", "short", LEAF)):
        o.append(f'<svg x="0" y="300" width="{W}" height="{118 if x == 765 else 104}" viewBox="0 300 {W} {118 if x == 765 else 104}">' + person(x, 590, .8, sk, hr, st, tp, NAVY, mouth="flat", look=-1) + "</svg>")
    # The stop, with its shelter.
    o += [rect(60, 300, 10, 380, "#4B5661"), rect(350, 300, 10, 380, "#4B5661"), rect(40, 286, 340, 20, "#4B5661", 6), rect(70, 320, 280, 230, "#D5E5EF", 0, 'opacity=".45"'), rect(90, 640, 240, 12, WOOD, 3), rect(110, 652, 8, 34, "#4B5661"), rect(300, 652, 8, 34, "#4B5661"), rect(178, 222, 64, 64, "#E08A2E", 8), text(210, 264, "12", 30, WHITE)]
    # Waiting: an old man on the bench, and a girl with headphones under the shelter.
    o += [person(150, 696, 1.0, 0, "grey", "bald", OLIVE, NAVY, hip=-62, lf=(20, 0), rf=(40, 0), lk=-1, rk=-1, lh=(10, -84), rh=(40, -90), look=1, glasses=True, mouth="flat"), line([(192, 602), (198, 692)], DARKWOOD, 6),
          person(285, 712, 1.06, 3, "black", "curly", LEMON, "#5E5387", phones=True, lh=(-12, -168), rh=(18, -164), lb=1, rb=-1, look=0, over=[phone(4, -180)])]
    # The man in a suit with a newspaper over his head, running.
    o += [person(560, 740, 1.16, 1, "brown", "short", "#3F4B57", "#2F3B47", lf=(-46, -26), rf=(34, 0), lk=-1, rk=1, lh=(-26, -306), rh=(30, -304), lb=-1, rb=1, look=1, lean=7, mouth="flat", over=[poly([(-62, -300), (66, -308), (70, -322), (-58, -314)], "#F3EFE4"), line([(-46, -308), (56, -315)], GREY, 3)])]
    # The little girl in red boots, jumping in a puddle, and her mother with an umbrella.
    o += [ellipse(960, 752, 130, 18, "#7F93A3"), ellipse(950, 750, 90, 10, "#B4C6D3"), person(950, 738, .74, 0, "blond", "tail", LEMON, LEMON, shoes=RED, lf=(-24, -14), rf=(24, -20), lk=-1, rk=1, lh=(-60, -200), rh=(62, -196), lb=1, rb=-1, look=0, hat=LEMON), rect(922, 700, 20, 28, RED, 5), rect(958, 696, 20, 28, RED, 5),
          "".join(path(f"M{x} {y} q{d} -26 {d * 2} -8", "none", 'stroke="#DCE8F0" stroke-width="5" stroke-linecap="round"') for x, y, d in ((900, 736, -14), (1004, 736, 14), (916, 728, -8), (990, 728, 8))),
          person(1095, 764, 1.16, 0, "red", "long", "#3E6E9E", "#4A4F58", lh=(-34, -128), rh=(28, -190), rb=-1, look=-1), line([(1128, 520), (1128, 392)], DARKWOOD, 7), path("M1000 428 C1010 330 1246 330 1256 428 C1230 412 1206 412 1192 426 C1172 410 1146 410 1128 424 C1110 410 1084 410 1064 426 C1050 412 1026 412 1000 428 Z", RED)]
    import random
    rnd = random.Random(7)
    o.append('<g opacity=".55">' + "".join(line([(x, y), (x - 7, y + 24)], "#E6EEF3", 3) for x, y in ((rnd.randint(0, W), rnd.randint(0, 760)) for _ in range(150))) + "</g>")
    return svg(o)


def shared_garden():
    o = [rect(0, 0, W, H, "#C4E0F0"), circle(770, 82, 46, LEMON), cloud(300, 80, 1.1)]
    # The blocks of flats around it, with washing on a balcony.
    for x, w, h, c in ((-20, 330, 400, "#D8C9AE"), (320, 280, 330, "#C9B08F"), (850, 370, 380, "#D3BFA4")):
        o.append(rect(x, 440 - h, w, h, c))
        for r in range(int(h // 92)):
            for k in range(int(w // 92)):
                cx, cy = x + 26 + k * 92, 440 - h + 22 + r * 92
                o += [rect(cx, cy, 42, 50, "#7F9CB4", 2), rect(cx - 8, cy + 46, 58, 8, "#A89272", 2)]
    o += [line([(860, 206), (1010, 206)], WHITE, 3), "".join(rect(868 + i * 36, 206, 26, 34, c, 3) for i, c in enumerate([RED, WHITE, BLUE, LEMON]))]
    o += [tree(690, 440, 1.2), path("M0 430 C300 410 800 420 1200 426 V800 H0 Z", "#8DBB6B")]
    # A wooden fence and a hand-painted sign.
    o += ["".join(rect(x, 396, 16, 62, WOOD, 3) for x in range(0, W, 34)), rect(0, 410, W, 8, DARKWOOD), rect(0, 438, W, 8, DARKWOOD), rect(420, 356, 250, 62, CREAM, 6, f'stroke="{DARKWOOD}" stroke-width="6"'), text(545, 397, "ORTO DI TUTTI", 27, DARKLEAF)]
    # The beds: salad, tomatoes, and the one being planted.
    def bed(x, y, w, h):
        return poly([(x + 24, y), (x + w - 24, y), (x + w, y + h), (x, y + h)], "#7A5136") + rect(x, y + h, w, 16, WOOD, 3)
    o += [bed(60, 500, 330, 60), "".join(circle(100 + i * 50 + d * 18, 516 + d * 26, 15, c) + circle(100 + i * 50 + d * 18, 512 + d * 26, 8, "#B8D98A") for d in (0, 1) for i, c in ((0, LEAF), (1, "#8DB84E"), (2, LEAF), (3, "#8DB84E"), (4, LEAF))),
          bed(820, 500, 350, 60)]
    for x in (860, 930, 1000, 1070, 1135):
        o += [line([(x, 548), (x, 430)], DARKWOOD, 5), "".join(ellipse(x + a, b, 16, 10, LEAF) for a, b in ((-10, 520), (10, 496), (-9, 470), (8, 448))), "".join(circle(x + a, b, 8, RED) for a, b in ((8, 526), (-10, 500), (10, 474)))]
    # A woman watering the tomatoes.
    o += [person(740, 640, 1.0, 3, "black", "bun", LEMON, NAVY, lh=(-32, -128), rh=(52, -150), rb=1, look=1, held=[rect(40, -152, 46, 38, "#5C8FB5", 6), line([(84, -136), (116, -156)], "#5C8FB5", 8), "".join(line([(118 + i * 7, -150 + i * 3), (128 + i * 9, -118 + i * 4)], "#DDF0FA", 3) for i in range(4))])]
    # The old man showing the girl how to plant.
    o += [bed(270, 660, 400, 70), person(330, 724, 1.12, 0, "grey", "short", BLUE, "#6B5A48", hip=-58, lf=(-34, 0), rf=(30, 0), lk=1, rk=-1, lh=(20, -50), rh=(76, -72), rb=1, look=1, beard=True, hat="#D8B36A"),
          person(590, 730, 1.02, 2, "black", "tail", TERRA, NAVY, hip=-54, lf=(-34, 0), rf=(32, 0), lk=1, rk=-1, lh=(-84, -62), rh=(-26, -48), look=-1),
          "".join(line([(x, 712), (x, 690)], DARKLEAF, 5) + ellipse(x - 9, 690, 10, 5, LEAF) + ellipse(x + 9, 688, 10, 5, LEAF) for x in (440, 480)), line([(414, 652), (432, 700)], GREY, 9), line([(408, 636), (415, 654)], RED, 12)]
    # The table with the harvest, and two neighbours talking.
    o += [person(905, 786, .98, 1, "brown", "long", "#8E7BB0", NAVY, lh=(-34, -128), rh=(44, -196), rb=-1, look=1), person(1130, 786, 1.0, 1, "black", "short", WHITE, "#4A4F58", lh=(-46, -186), rh=(34, -128), lb=1, look=-1, beard=True),
          rect(880, 710, 290, 16, WOOD, 4), rect(900, 726, 14, 74, DARKWOOD), rect(1136, 726, 14, 74, DARKWOOD), crate(910, 676, 110, RED, 5, 2, 11), crate(1034, 676, 110, "#8DB84E", 5, 2, 11)]
    # The wheelbarrow.
    o += [path("M70 640 h140 l-30 60 h-86 Z", "#4F8A6B"), line([(196, 652), (262, 628)], DARKWOOD, 8), circle(98, 726, 24, "#3B4A57"), circle(98, 726, 9, GREY), line([(176, 700), (190, 748)], "#3B4A57", 7), ellipse(140, 638, 58, 16, "#6B4730")]
    return svg(o)


def office():
    o = [rect(0, 0, W, H, "#E6E2D8"), rect(0, 560, W, 240, "#B7A88F"), rect(0, 556, W, 8, "#9A8C74")]
    # Dark windows: it is evening.
    for x in (40, 300):
        o += [rect(x, 70, 230, 260, "#1F3150", 6), "".join(rect(x + a, b, 30, 330 - b, "#2C4266") + "".join(rect(x + a + 6 + (i % 2) * 11, b + 10 + i * 14, 6, 7, "#F5D88A") for i in range(int((320 - b) // 14)) if (i + a) % 3) for a, b in ((14, 210), (52, 170), (92, 230), (130, 190), (172, 215))), circle(x + 180, 110, 15, "#F6EFD2") if x == 40 else "", rect(x, 70, 230, 260, "none", 6, f'stroke="{WHITE}" stroke-width="12"'), line([(x + 115, 70), (x + 115, 330)], WHITE, 8)]
    o += [circle(595, 130, 46, WHITE, f'stroke="{NAVY}" stroke-width="7"'), line([(595, 130), (576, 149)], NAVY, 6), line([(595, 130), (595, 164)], NAVY, 4), circle(595, 130, 4, NAVY), "".join(circle(595 + 36 * math.cos(i * math.pi / 6), 130 + 36 * math.sin(i * math.pi / 6), 2.4, NAVY) for i in range(12))]
    # The big screen with four people on a video call.
    o += [rect(690, 60, 390, 236, "#1D2A35", 10)]
    for i, (sk, hr, st, tp, bg) in enumerate([(0, "blond", "long", TERRA, "#C6D9E6"), (2, "black", "short", WHITE, "#D9CBB2"), (1, "grey", "short", NAVY, "#CBD8BE"), (3, "black", "bun", LEMON, "#DCC7C0")]):
        x, y = 702 + (i % 2) * 186, 72 + (i // 2) * 108
        o.append(f'<svg x="{x}" y="{y}" width="180" height="102" viewBox="{x} {y} 180 102">' + rect(x, y, 180, 102, bg) + person(x + 90, y + 320, .95, sk, hr, st, tp, NAVY, mouth="flat") + "</svg>")
    # The meeting table.
    o += [person(745, 660, 1.0, 1, "brown", "short", BLUE, NAVY, hip=-90, lh=(-14, -146), rh=(34, -148), look=1, mouth="flat"), person(890, 656, 1.0, 0, "red", "bun", LEAF, NAVY, hip=-90, lh=(-34, -148), rh=(66, -186), rb=1, look=0), person(1040, 660, 1.02, 3, "black", "short", "#E8E1D2", NAVY, hip=-90, lh=(-34, -148), rh=(14, -146), look=-1, glasses=True, mouth="flat"),
          poly([(690, 540), (1100, 540), (1160, 610), (640, 610)], WOOD), rect(640, 610, 520, 18, DARKWOOD, 4), rect(670, 628, 18, 110, DARKWOOD), rect(1112, 628, 18, 110, DARKWOOD), laptop(745, 584, .85), cup(960, 582), cup(1100, 590, TERRA), poly([(860, 560), (930, 560), (936, 590), (854, 590)], WHITE), "".join(line([(866, 568 + i * 7), (922, 568 + i * 7)], GREY, 2.5) for i in range(3)), rect(1004, 566, 40, 24, "#D9463C", 2), line([(1010, 566), (1010, 590)], WHITE, 2)]
    # The coffee machine, and the man on the phone beside it.
    o += [rect(40, 420, 170, 160, STONE, 4), rect(40, 412, 170, 14, DARKWOOD, 3), rect(66, 330, 84, 84, "#3B4A57", 8), rect(78, 344, 60, 24, "#8FC1EA", 3), rect(94, 384, 28, 6, GREY), cup(108, 412), cup(176, 412, LEMON), cup(192, 412, TERRA),
          person(270, 700, 1.18, 2, "black", "short", "#7C6BA0", "#3F4B57", lh=(-46, -150), rh=(38, -254), lb=1, rb=1, look=1, over=[phone(36, -266), cup(-52, -146)])]
    # In front: the girl alone at her desk with headphones, still working.
    o += [rect(300, 660, 330, 18, WOOD, 5), person(470, 792, 1.2, 0, "brown", "long", TERRA, NAVY, hip=-92, lh=(-22, -136), rh=(26, -136), phones=True, look=0, mouth="flat"), rect(300, 678, 330, 122, "#C99A66"), rect(300, 660, 330, 20, WOOD, 5), laptop(468, 662, 1.2), book(350, 660, NAVY, 60), book(354, 650, LEMON, 54), book(346, 640, RED, 58), rect(566, 628, 34, 32, "#B5562F", 4), "".join(line([(583, 630), (583 + a, 596)], LEAF, 7) for a in (-16, 0, 16))]
    # Empty chairs and a coat rack: the others have gone home.
    o += [rect(1130, 300, 8, 300, DARKWOOD), line([(1108, 320), (1134, 336), (1160, 320)], DARKWOOD, 7), path("M1108 322 q-26 60 -14 120 h34 q8 -60 -20 -120 Z", NAVY), rect(930, 676, 90, 14, BLUE, 5), rect(936, 630, 78, 50, BLUE, 8), rect(970, 690, 8, 60, "#3B4A57"), rect(944, 748, 60, 8, "#3B4A57", 3)]
    return svg(o)


SCENES = {"picnic": picnic, "metropolitana": metro, "biblioteca": library, "mercato": market_square, "treno": train, "cucina": kitchen, "mercato-autunno": market_autumn,
          "spiaggia": beach, "trattoria": trattoria, "trasloco": moving_day, "fermata": bus_stop, "orto": shared_garden, "ufficio": office}

if __name__ == "__main__":
    out = Path(sys.argv[1] if len(sys.argv) > 1 else "build/scenes")
    out.mkdir(parents=True, exist_ok=True)
    for name, draw in SCENES.items():
        (out / f"{name}.svg").write_text(draw(), encoding="utf-8")
        print(out / f"{name}.svg")

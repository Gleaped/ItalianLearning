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


SCENES = {"picnic": picnic, "metropolitana": metro, "biblioteca": library, "mercato": market_square, "treno": train, "cucina": kitchen, "mercato-autunno": market_autumn}

if __name__ == "__main__":
    out = Path(sys.argv[1] if len(sys.argv) > 1 else "build/scenes")
    out.mkdir(parents=True, exist_ok=True)
    for name, draw in SCENES.items():
        (out / f"{name}.svg").write_text(draw(), encoding="utf-8")
        print(out / f"{name}.svg")

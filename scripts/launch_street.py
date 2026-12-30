"""The following evening, one block from the couch. The street moves by the walker's actual stride."""

from math import sin
from random import Random


from launch_phone import box, path, stroke
from launch_scene import (
    AMBER,
    BLUE,
    DEEP,
    FROST,
    GLINT,
    GROUND,
    HONEY,
    NIGHT,
    glow,
    gradient,
    paint,
    rgba,
    silhouette,
    tint,
)
from launch_walk import outline, pavement_pose, smooth

ROOFS = (17, 38, 63)
HOUSE = (45, 70, 93)
STONE = (32, 54, 75)
SAGE = (20, 52, 65)
LANTERN = (255, 171, 82)
PAVEMENT = (83, 106, 122)


def building(c, number, x, base):
    rng = Random(107 + number)
    w, h = 213 + rng.random() * 27, rng.uniform(158, 238)
    tone = rng.uniform(0.13, 0.94)
    roof = h + rng.uniform(47, 88)
    peak = x + w * rng.uniform(0.51, 0.78)
    face = tint(STONE, HOUSE, tone)
    box(c, x, base - h, w, h, 0, gradient((0, base - h), (0, base), [(0, face), (1, ROOFS)]))
    box(c, x + 24, base - roof + 9, 22, 66, 0, paint(ROOFS))
    box(c, x + 20, base - roof + 9, 30, 7, 0, paint(DEEP))
    c.drawPath(
        outline((x - 11, base - h), (x + 23, base - roof + 24), (peak, base - roof + 24), (x + w + 11, base - h)),
        paint(ROOFS),
    )
    box(c, x - 11, base - h, w + 22, 9, 0, paint(DEEP))
    c.drawPath(
        outline(
            (peak - 55, base - h), (peak, base - roof), (peak + 55, base - h), (peak + 55, base), (peak - 55, base)
        ),
        paint(tint(STONE, BLUE, tone)),
    )
    path(c, stroke(ROOFS, 10), (peak - 60, base - h + 1), (peak, base - roof - 4), (peak + 60, base - h + 1))
    path(c, stroke(FROST, 2, 0.61), (peak - 64, base - h), (peak, base - roof - 11))
    for k in range(3):
        for j in range(2):
            wx, wy = x + 28 + k * 65, base - h + 26 + j * 84
            lit = rng.random() > 0.40
            shade = tint(HONEY, GLINT, rng.random()) if lit else tint(ROOFS, STONE, 0.42)
            box(c, wx - 3, wy - 5, 38, 58, 2, paint(DEEP))
            box(c, wx, wy, 32, 45, 1, gradient((wx, wy), (wx, wy + 44), [(0, shade), (1, LANTERN if lit else DEEP)]))
            box(c, wx + 15, wy, 2.4, 45, 0, paint(STONE))
            box(c, wx, wy + 15, 32, 2, 0, paint(STONE))
            if lit:
                glow(c, wx + 16, wy + 16, 69, 92, AMBER, 0.24)


def lamppost(c, x, floor_y, height):
    c.save()
    c.translate(x, floor_y)
    c.scale(height / 600, height / 600)
    glow(c, 12, 4, 231, 34, HONEY, 0.32)
    box(c, -7, -578, 14, 578, 5, paint(DEEP))
    box(c, -14, -51, 28, 51, 6, paint(DEEP))
    box(c, -19, -10, 38, 10, 3, paint(DEEP))
    box(c, -7, -559, 2, 477, 1, paint(PAVEMENT, 0.49))
    c.drawPath(outline((-14, -563), (-30, -632), (30, -632), (14, -563)), paint(GLINT))
    c.drawPath(outline((-38, -632), (0, -664), (38, -632)), paint(DEEP))
    box(c, -40, -634, 80, 8, 3, paint(DEEP))
    box(c, -19, -566, 38, 8, 2, paint(DEEP))
    for dx in (-1, 1):
        path(c, stroke(DEEP, 4), (dx * 14, -562), (dx * 30, -628))
    c.drawPath(
        outline((-9, -564), (-241, 7), (241, 7), (9, -564)),
        gradient((0, -566), (0, 0), [(0, HONEY, 0.17), (1, HONEY, 0.008)]),
    )
    glow(c, 0, -594, 204, 206, AMBER, 0.33)
    glow(c, 0, -592, 92, 111, GLINT, 0.49)
    c.restore()


def street(c, sky, elapsed, air, w, h, *, trainers=None):
    vertical = w < h
    sky.draw(c, 6.7 + elapsed * 0.55, -1.0, 9.0, evening=True)
    c.drawColor(rgba(BLUE, 0.13))
    hip, parts, feet = pavement_pose(0.71 + elapsed)
    vanish = smooth(air, 0.16, 0.88)
    view = smooth(elapsed, 0.02, 0.74) * (1 - vanish)
    scale = (4.16 if vertical else 3.75) - 0.53 * vanish
    # The shoe's world position stays fixed through stance. Travel is measured against the ground.
    subject = w * ((0.475 - 0.045 * view) if vertical else (0.33 - 0.085 * view)) + 48 * elapsed
    floor_y = h * (0.465 + 0.288 * vanish if vertical else 0.857)
    if trainers:
        subject = w * ((0.375 if vertical else 0.32) + 0.165 * elapsed)
        floor_y = h * (0.768 if vertical else 0.853)
        scale = (5.64 if vertical else 4.12) - 0.51 * vanish
    travel = hip[0] * scale - subject
    kerb = floor_y - 61
    base = kerb - 108
    for layer in (0, 1):
        for i in range(-2, 45):
            # Each building keeps its windows as its neighbours go out of frame.
            rng = Random(733 + 91 * layer + i)
            x = i * 75 - travel * (0.085 + 0.06 * layer)
            height = rng.randint(109, 260) + 32 * (1 - layer)
            ink = tint((102, 127, 150), (47, 80, 112), 0.22 * layer + 0.5 * rng.random())
            if x < -90 or x > w:
                continue
            box(c, x, base - height, 85, height + 10, 0, paint(ink, 0.78))
            for a in range(4):
                for b in range(3):
                    if rng.random() > 0.73:
                        box(c, x + 12 + b * 22, base - height + 21 + a * 20, 8, 6, 0, paint(GLINT, 0.56))
    box(c, 0, base, w, h - base, 0, paint(ROOFS))
    for i in range(-2, 14):
        x = i * 252 - travel * 0.31
        if -280 < x < w:
            building(c, i, x, base + 44)
    # A low hedge lets the windows throw a rim of light onto the walker's coat.
    for i in range(-5, 62):
        x = i * 56 - 0.48 * travel
        if -124 < x < w + 90:
            c.drawCircle(x, base + 51, 48 + 23 * sin(11 * i), paint(tint(SAGE, DEEP, 0.61 + 0.35 * sin(i))))
    box(c, 0, base + 61, w, 53, 0, paint(DEEP))
    box(
        c,
        0,
        kerb - 6,
        w,
        h - kerb + 6,
        0,
        gradient((0, kerb), (0, floor_y + 250), [(0, PAVEMENT), (0.38, STONE), (1, NIGHT)]),
    )
    box(c, 0, kerb, w, 2.7, 0, paint(FROST, 0.46))
    for i in range(-5, 23):
        x = i * 196 - travel
        dx = (x - 0.5 * w) * 0.28
        path(c, stroke(DEEP, 2.6, 0.51), (x, kerb), (x + dx, floor_y + 133))
    box(c, 0, floor_y + 129, w, 8, 0, paint(PAVEMENT, 0.49))
    box(c, 0, floor_y + 137, w, h - floor_y, 0, paint(GROUND))
    lamps = [(i * 998 - 151 - travel, kerb + 6) for i in range(-2, 5)]
    for x, y in lamps:
        if -420 < x < w + 420:
            lamppost(c, x, y, 796 if vertical else 729)
    intensity = max(0.0, 1 - min(abs(x - subject) for x, _ in lamps) / 445)
    c.save()
    c.translate(-travel, floor_y)
    c.scale(scale, scale)
    for foot in feet:
        glow(c, foot.ankle[0] + 8, 2, 48, 5, NIGHT, 0.8, add=False)
    footwear = (lambda canvas, near: trainers(canvas, feet[near], near)) if trainers else None
    silhouette(c, parts, hip, 0.54 + 0.46 * intensity, footwear=footwear)
    c.restore()

"""The walking shoes. One outline from the doorstep to the last footfall."""

from math import degrees

import skia

from launch_scene import AMBER, DEEP, FROST, GLINT, GROUND, HONEY, NIGHT, glow, gradient, paint, tint
from launch_walk import SHIN, SHOE, SOLE, THIGH, boot, fitted, hip_joint, knee, outline, pelvis, progress

CANVAS = (232, 85, 40)
RUST = (155, 48, 28)
SHADOW = (64, 32, 38)
SUEDE = (189, 58, 34)
CORD = (255, 219, 146)
RUBBER = (239, 211, 170)
TRIM = (45, 50, 59)


def stroke(rgb, width, opacity=1):
    return paint(rgb, opacity, Style=skia.Paint.kStroke_Style, StrokeWidth=width, StrokeCap=skia.Paint.kRound_Cap)


def path(start, *points):
    p = skia.Path().moveTo(*start)
    for xy in points:
        {2: p.lineTo, 4: p.quadTo, 6: p.cubicTo}[len(xy)](*xy)
    return p


def trainer(c, *, empty=False, far=False, close=True):
    """Draw about the ankle, in centimetres. The outsole also drives the walker's ground contact."""
    light = 0.39 if far else 0
    canvas = tint(CANVAS, SHADOW, light)
    rust = tint(RUST, SHADOW, light)
    sole = tint(RUBBER, TRIM, light)
    accent = tint(CORD, SUEDE, light)
    shine = tint(GLINT, RUST, light)
    seam = tint(SUEDE, SHADOW, light)
    edge = tint((255, 150, 73), RUST, light)
    if empty:
        # The inside remains visible above the dipped heel when there is no leg in the shoe.
        c.drawPath(
            outline(
                (-6.15, -3.4),
                (-6.2, -6.9, -3.3, -6.22, 1, -6.14),
                (4.4, -6.13, 5.41, -6.5, 6, -3.9),
                (0, 0),
                (-6, -3.2),
            ),
            paint(canvas),
        )
        c.drawPath(
            outline((-5.1, -4.7), (-4.2, -5.59, 2.7, -5.8, 4.85, -5.07), (3.15, -1.75), (-4, -3.38)), paint(SHADOW)
        )
        c.drawPath(path((-4.51, -5.34), (-2.82, -5.91, 1.33, -5.68, 3.8, -5.54)), stroke(shine, 0.14, 0.65))
    c.drawPath(
        path((-6.25, -2.7), (-7.35, -4.09, -7.23, -6.01, -6.49, -6.13), (-5.85, -6.2, -5.58, -4.9, -5.15, -4.02)),
        stroke(rust, 0.85),
    )
    c.drawPath(path((-6.25, -3.7), (-6.8, -4.3, -7.14, -5.88, -6.45, -6.25)), stroke(edge, 0.31))
    c.drawPath(
        outline(
            (2.3, -2.21), (2.14, -4.25, 2.95, -6.2, 4.37, -6.89), (5.6, -7.61, 8.44, -3.98, 9.18, -1.53), (4.4, 0.16)
        ),
        paint(rust),
    )
    c.drawPath(path((3.49, -6.25), (4.26, -7.16, 5.28, -7.38, 6.07, -6.01)), stroke(edge, 0.45))
    c.drawPath(SHOE, gradient((0, -5), (1.1, 5.5), [(0, edge), (0.32, canvas), (0.82, canvas), (1, rust)]))
    c.save()
    c.clipPath(SHOE, doAntiAlias=True)
    # Stiffer toe cap, heel and the edge of the eyestay catch separate pools of light.
    c.drawPath(
        outline((-7, -6), (-3.31, -5.73), (-1.38, -1.49, -3.27, 1.5, 3.55, 5.91), (-9, 6)),
        gradient((-7, 0), (0, 0), [(0, rust), (0.55, seam), (1, canvas)]),
    )
    c.drawPath(
        outline((11.67, 5.9), (14.2, 4.52, 14.76, 1.69, 13.95, 0.42), (23, -0.5), (24, 6.65)),
        gradient((14, 1.11), (17, 4.6), [(0, edge), (0.43, canvas), (1, seam)]),
    )
    c.drawPath(
        outline((1.12, -3.2), (4, -7.88), (15.8, 0.44), (12.36, 2.21), (9.13, 2.8, 6.2, 0, 1.12, -3.2)), paint(seam)
    )
    c.drawPath(path((-5.1, -5.1), (-2.98, -3.54, 0.08, -2.6, 3.47, -5.06)), stroke(rust, 1.18))
    c.drawPath(path((-5.1, -5.0), (-2.33, -3.18, 0.08, -2.71, 3.59, -5.09)), stroke(shine, 0.31, 0.88))
    c.drawPath(
        path((-6.85, -0.57), (-3.6, -1.53, -2.96, 1.11, -1.87, 2.24), (-0.68, 3.56, 1.54, 3.75, 4.82, 4.84)),
        stroke(rust, 0.65),
    )
    if close:
        c.drawPath(path((-6.8, -0.67), (-2.73, -2.02, -3.73, 2.91, 4.82, 4.59)), stroke(edge, 0.17, 0.82))
        c.drawPath(path((13.26, 0.75), (14.34, 3.61, 12.35, 4.11, 11.76, 4.86)), stroke(rust, 0.2, 0.63))
        c.drawPath(path((3.13, -2.52), (5.4, -0.8, 9.29, 2.58, 11.69, 2.48)), stroke(edge, 0.14))
        c.drawPath(path((15.48, 1.82), (16.88, 2.13, 17.68, 2.33, 18.18, 2.7)), stroke(shine, 0.22, 0.59))
        for i in range(10):
            for j in range(3):
                x = 0.16 + 0.63 * i + (j % 2) * 0.23
                y = 0.91 + j * 0.57 + 0.17 * i
                c.drawCircle(x, y, 0.10, paint(rust, 0.63))
                c.drawCircle(x, y + 0.13, 0.07, paint(edge, 0.40))
    c.restore()
    c.drawPath(SOLE, gradient((0, 4.26), (0.2, 7.3), [(0, shine), (0.4, sole), (1, tint(sole, TRIM, 0.36))]))
    c.save()
    c.clipPath(SOLE, doAntiAlias=True)
    c.drawPath(path((-7.7, 6.54), (12.5, 6.54), (17.91, 6.57, 19.47, 5.3, 19.98, 3.13)), stroke(TRIM, 1.0))
    c.drawPath(path((-6.81, 4.8), (1.81, 4.41, 12.5, 6.41, 19.5, 3.48)), stroke(shine, 0.25))
    if close:
        for i in range(-5, 17):
            c.drawLine(i, 6.98, i + 0.45, 6.13, stroke(GROUND, 0.14, 0.68))
        c.drawPath(path((-5.9, 5.32), (-1.8, 5.46)), stroke(rust, 0.2, 0.41))
    c.restore()
    for x, y in [(3.49, -3.72), (5.11, -2.58), (6.72, -1.32), (8.48, -0.16), (10.16, 0.73)]:
        c.drawCircle(x, y, 0.46, paint(rust))
        c.drawPath(path((x, y + 0.07), (x + 0.11, y - 0.98, x + 1.64, y - 1.86)), stroke(SHADOW, 0.58, 0.64))
        c.drawPath(path((x, y), (x + 0.11, y - 1.06, x + 1.75, y - 1.98)), stroke(accent, 0.49))
    bow = path(
        (5, -5.1),
        (2.66, -8.67, 0.51, -7.24, 2.2, -5.79),
        (2.9, -5.07, 3.4, -5.1, 5, -5.1),
        (8.1, -8.13, 11.02, -6.21, 8.85, -5.47),
        (7.5, -5.05, 7.1, -5.1, 5, -5.1),
    )
    c.drawPath(bow, stroke(rust, 0.69))
    c.drawPath(bow, stroke(accent, 0.44))
    c.drawCircle(5, -5.1, 0.61, paint(shine))
    if close:
        c.drawPath(path((4.92, -4.88), (3.51, -3.34, 2.82, -0.48, 1.34, 0.19)), stroke(accent, 0.34))
        c.drawPath(path((4.9, -4.9), (5.2, -3.9, 5.0, -2.39, 6.12, -1.28)), stroke(shine, 0.31))


def on_foot(c, shoe, near, *, close=False):
    c.save()
    c.translate(*shoe.ankle)
    c.rotate(degrees(shoe.angle))
    trainer(c, far=not near, close=close)
    c.restore()


def stripe(c, bend, foot, near):
    knit = (66, 104, 119) if near else (31, 59, 83)
    highlight = tint(knit, FROST, 0.52 if near else 0.17)
    cuff = outline((-4.88, 34.6), (4.72, 34.6), (4.23, 45.1), (2, 51, -3.1, 50.38, -4.8, 46))
    c.drawPath(fitted(cuff, bend, foot.ankle, 45), paint(knit))
    for y in (35.7, 37.54):
        band = outline((-4.87, y), (4.62, y), (4.62, y + 0.84), (-4.84, y + 0.84))
        c.drawPath(fitted(band, bend, foot.ankle, 45), paint(highlight))
    return knit, highlight


def sock(c, t, near):
    """Keep the cuff on the shin as the foot pulls back under the sofa."""
    u = progress(t)
    foot = boot(near, u, t)
    bend = knee(hip_joint(pelvis(t, u), u, near), foot.ankle)
    knit, highlight = stripe(c, bend, foot, near)
    c.save()
    c.translate(*foot.ankle)
    c.rotate(degrees(foot.angle))
    c.drawPath(SHOE, paint(knit))
    c.clipPath(SHOE, doAntiAlias=True)
    c.drawCircle(17.3, 5.2, 4.1, paint(highlight))
    c.drawCircle(-5.3, 5.7, 4.4, paint(highlight))
    c.restore()


def step_out(c, t):
    """At ground level the trouser hem, sock and ankle turn on different axes."""
    u = progress(t)
    for near in (False, True):
        foot = boot(near, u, t)
        hip = hip_joint(pelvis(t, u), u, near)
        bend = knee(hip, foot.ankle)
        shin = fitted(SHIN, bend, foot.ankle, 45)
        thigh = fitted(THIGH, hip, bend, 45)
        cloth = (11, 24, 40) if near else (19, 39, 59)
        trim = tint(cloth, FROST, 0.18)
        c.save()
        c.translate(0.19, -0.07)
        for shape in (shin, thigh):
            c.drawPath(shape, paint(HONEY if near else FROST, 0.74))
        c.restore()
        for shape in (shin, thigh):
            c.drawPath(shape, paint(cloth))
        c.save()
        c.clipPath(shin, doAntiAlias=True)
        crease = path((5, 1), (6.2, 4, 5.9, 17.2, 3.64, 32))
        c.drawPath(fitted(crease, bend, foot.ankle, 45), stroke(trim, 0.12))
        c.restore()
        stripe(c, bend, foot, near)
        cuff = outline((-7.36, 31.52), (5.83, 31.1), (5.87, 34.58), (-7.15, 35.14))
        c.drawPath(fitted(cuff, bend, foot.ankle, 45), paint(tint(cloth, trim, 0.41)))
        seam = path((-7.13, 34.77), (5.83, 34.21))
        c.drawPath(fitted(seam, bend, foot.ankle, 45), stroke(trim, 0.11))
        on_foot(c, foot, near, close=True)


def mat(c, empty=False):
    """The camera comes back to the same patch of floor after he leaves."""
    c.drawPath(outline((-17.2, -1.72), (34.3, -1.72), (42.7, 12.21), (-24.63, 12.21)), paint(NIGHT, 0.79))
    c.drawPath(
        outline((-17.1, -2.31), (34.3, -2.31), (42.69, 11.57), (-24.57, 11.57)),
        gradient((0, -2.31), (0, 11.57), [(0, (37, 63, 76)), (0.56, (26, 48, 62)), (1, (20, 42, 56))]),
    )
    for i in range(63):
        x = i * 0.785 - 15.58
        c.drawLine(x, -1.89, x + (x - 8.19) * 0.268, 11.09, stroke(FROST, 0.12, 0.071))
    for y, alpha in [(9.9, 0.45), (10.37, 0.22), (-1.6, 0.24)]:
        c.drawLine(-16.35 - 0.55 * (y + 2.3), y, 34.0 + 0.57 * (y + 2.3), y, stroke(HONEY, 0.16, alpha))
    if empty:
        return
    for far, x, y, scale in [(True, 6.7, -3.13, 0.91), (False, -3.06, 0.83, 1)]:
        c.save()
        c.translate(x, y)
        c.scale(scale, scale)
        glow(c, 5.41, 6.31, 24.9, 4.03, DEEP, 0.96, add=False)
        glow(c, 6.24, 6.95, 19.67, 1.71, NIGHT, 0.99, add=False)
        trainer(c, empty=True, far=far)
        c.restore()
    glow(c, 20, -3.12, 17.5, 14.93, AMBER, 0.067)

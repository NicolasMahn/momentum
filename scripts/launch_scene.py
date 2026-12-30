"""Room, mountain light and the stair climb. The camera follows the set in centimetres."""

import math
import random
from functools import lru_cache
from math import cos, pi, sin

import numpy as np
import skia

from launch_walk import (
    LANDINGS,
    RISE,
    TREAD,
    boot,
    curve,
    figure,
    mix,
    outline,
    pelvis,
    point,
    progress,
    smooth,
    tread_bounds,
)

FPS = 30

# Momentum's launcher ground, type and fire. The rest of the palette is the sky at first light.
GROUND, PAPER = (13, 24, 30), (248, 249, 242)
FIRE, AMBER, HONEY, STAR = (253, 71, 17), (254, 124, 28), (255, 195, 91), (255, 246, 187)
NIGHT, BLUE, HAZE = (9, 20, 35), (14, 43, 69), (104, 170, 190)
DAWN, CLOUD, DEEP = (255, 171, 106), (94, 157, 181), (6, 21, 33)
FROST, GLINT = (181, 220, 227), (255, 238, 209)
CLOTHES = {"far": (21, 49, 66), "ink": (6, 17, 29), "cloth": (12, 32, 49), "collar": (28, 62, 80), "sole": (47, 74, 88)}


def tint(a, b, strength):
    return tuple(round(mix(x, y, strength)) for x, y in zip(a, b))


def rgba(rgb, alpha=1):
    return skia.Color(*rgb, round(255 * min(1, max(0, alpha))))


def paint(rgb, alpha=1, **kwargs):
    return skia.Paint(Color=rgba(rgb, alpha), AntiAlias=True, **kwargs)


def gradient(start, end, stops):
    return skia.Paint(
        Shader=skia.GradientShader.MakeLinear(
            [tuple(start), tuple(end)], [rgba(*s[1:]) for s in stops], [s[0] for s in stops]
        ),
        AntiAlias=True,
        Dither=True,
    )


def glow(c, x, y, rx, ry, rgb, alpha, *, add=True):
    """Elliptical soft light, with zero slope where it meets the sky."""
    if alpha < 0.002 or rx < 0.01 or ry < 0.01:
        return
    c.save()
    c.translate(x, y)
    c.scale(rx, ry)
    stops = [0, 0.14, 0.3, 0.5, 0.7, 0.85, 1]
    colours = [rgba(rgb, alpha * (1 - u * u) ** 3) for u in stops]
    p = skia.Paint(Shader=skia.GradientShader.MakeRadial((0, 0), 1, colours, stops), Dither=True)
    if add:
        p.setBlendMode(skia.BlendMode.kPlus)
    c.drawCircle(0, 0, 1, p)
    c.restore()


def glint(c, x, y, radius, rgb, strength):
    if strength <= 0 or radius <= 0:
        return
    star = skia.Path().moveTo(x, y - radius)
    for dx, dy in [(0.8, 0), (0, 1), (-0.8, 0), (0, -1)]:
        star.quadTo(x, y, x + dx * radius, y + dy * radius)
    c.drawPath(star, paint(rgb, strength))


def ridge(seed, amplitude, sharpness):
    """A fixed skyline. Nearer ridges move faster as the camera follows the climber."""
    rng = random.Random(seed)
    values = np.array([0, 0.22, -0.5, 0.4, 0.8, 0.55, -0.6, -0.2, 0.25]) * amplitude
    for _ in range(7):
        detail = np.empty(2 * len(values) - 1)
        detail[::2] = values
        detail[1::2] = (values[:-1] + values[1:]) / 2 + [rng.uniform(-1, 1) * amplitude * 0.6 for _ in values[1:]]
        values = detail
        amplitude *= sharpness
    path = skia.Path()
    path.moveTo(-750, 1800)
    for x, value in zip(np.linspace(-750, 2650, len(values)), values):
        path.lineTo(x, value)
    return path.lineTo(2650, 1800).close()


def cloud(seed, width, tall):
    """Fine, wind-stretched trails with scalloped crests."""
    rng = random.Random(seed)
    path = skia.Path().moveTo(-width / 2, 0)
    x, y = -width / 2, 0
    while x < width / 2:
        right = min(width / 2, x + rng.uniform(0.06, 0.21) * width)
        top = -tall * sin(pi * ((right + width / 2) / width)) ** 2 * rng.uniform(0.25, 1)
        path.cubicTo(x + (right - x) * 0.2, y * 1.15, mix(x, right, 0.6), top * 1.6, right, top)
        x, y = right, top
    return path.quadTo(width * 0.1, tall * 0.14, -width / 2, 0).close()


class Sky:
    def __init__(self, w, h):
        self.w, self.h = w, h
        rng = random.Random(26)
        self.stars = [
            (rng.uniform(-40, w + 40), rng.random() * h, rng.uniform(0.4, 1.85), rng.random() * 6) for _ in range(186)
        ]
        self.hills = [ridge(seed, height, 0.54) for seed, height in [(76, 80), (27, 128), (3, 156), (20, 230)]]
        self.clouds = [
            (
                cloud(i, rng.uniform(190, 670), rng.uniform(9, 41)),
                rng.uniform(-150, w + 150),
                rng.uniform(-246, 76),
                rng.random(),
            )
            for i in range(18)
        ]

    def draw(self, c, t, air, launch, *, evening=False):
        w, h = self.w, self.h
        distance = max(0, progress(t)) * TREAD
        # The horizon falls as the climber gains height. The sky behind Mo is left uninterrupted.
        horizon = (
            h * mix(0.633, 0.697 if w < h else 0.726, smooth(t, 2.8, 5.78))
            + distance * 0.29
            + h * smooth(air, 0.68, 2.63)
        )
        warmth = smooth(t, 4.95, launch)
        if evening:
            warmth *= 0.55
        dusk = smooth(air, 1.03, 2.86)
        sun = w * (0.65 if w < h else 0.73) - distance * 0.12
        c.clear(rgba(GROUND))
        c.drawPaint(
            gradient(
                (0, 0),
                (0, horizon),
                [
                    (0, NIGHT),
                    (0.29, BLUE),
                    (0.57, (34, 79, 111)),
                    (0.83, HAZE),
                    (1, tint((167, 202, 205), DAWN, 0.83 * warmth)),
                ],
            )
        )
        glow(c, w * 0.42, horizon * 0.43, w * 0.84, horizon * 0.56, (26, 104, 121), 0.31)
        glow(c, sun, horizon * 0.88, 1230, 605, GLINT, 0.39 + 0.25 * warmth, add=False)
        glow(c, sun + 41, horizon * 0.94, 810, 216, DAWN, 0.66 * warmth, add=False)
        # A low dawn spreads as the climb gathers speed.
        glow(c, sun, horizon * 0.95, 750, 281, AMBER, 0.34 * warmth, add=False)
        glow(c, sun, horizon * 0.948, 366, 170, GLINT, 0.66 * warmth, add=False)
        if not evening:
            c.drawCircle(sun, horizon * 0.948, 61, paint(GLINT, 0.86 * warmth))
        for path, x, y, depth in self.clouds:
            c.save()
            c.translate(x - (distance * 0.32 + t * 7) * depth, horizon + y * (1.3 if w < h else 1))
            c.drawPath(path, paint(tint(CLOUD, GLINT, 0.53 + 0.47 * warmth), 0.12 + 0.25 * depth))
            c.restore()
        for i, (path, ink) in enumerate(zip(self.hills, [(55, 116, 144), (28, 79, 109), (13, 51, 79), DEEP])):
            c.save()
            y = horizon + 34 + i * (81 if w < h else 58)
            c.translate((w - 1920) * 0.33 - distance * (0.18 + i * 0.19), y + distance * i * 0.04)
            c.drawPath(path, gradient((0, -160), (0, 170), [(0, ink), (1, tint(ink, NIGHT, 0.64))]))
            c.restore()
        c.drawPaint(gradient((0, horizon - 90), (0, horizon + 420), [(0, GROUND, 0), (0.5, DEEP, 0.43), (1, GROUND)]))
        if evening:
            c.drawPaint(gradient((0, 0), (0, horizon), [(0, NIGHT, 0.45), (0.66, (25, 29, 68), 0.42), (1, (63, 47, 90), 0.24)]))
            moon_x = w * 0.219 - distance * 0.14
            moon_y = h * 0.255 + distance * 0.25
            glow(c, moon_x, moon_y, 220, 220, GLINT, 0.16)
            moon = skia.Op(
                skia.Path.Circle(moon_x, moon_y, 42),
                skia.Path.Circle(moon_x + 19, moon_y - 15, 41),
                skia.PathOp.kDifference_PathOp,
            )
            c.drawPath(moon, paint(GLINT))
        c.drawColor(rgba(GROUND, dusk))
        for i, (x, y, radius, phase) in enumerate(self.stars):
            x -= 0.09 * distance
            y += 0.07 * distance
            strength = (1 - smooth(y, 0.27 * h, 0.63 * h)) * (0.5 + 0.3 * sin(phase + t * 1.4))
            strength *= 1 - 0.7 * dusk
            if i % 12 == 0:
                glint(c, x, y, radius * 4.5, FROST, strength)
            elif strength > 0.02:
                c.drawCircle(x, y, radius, paint(FROST, strength))


def living_room(c, t, upright, *, empty=False):
    """The big window looks out on the same mountains we climb into."""

    def block(x, y, w, h, r, fill):
        c.drawRoundRect(skia.Rect.MakeXYWH(x, y, w, h), r, r, fill)

    def cloth(y, height, lit, shade):
        return gradient((0, y), (1, y + height), [(0, lit), (1, shade)])

    def shape(ink, start, *parts):
        c.drawPath(outline(start, *parts), ink)

    wall = (18, 38, 53)
    trim = (12, 28, 42)
    # Room, mullions and linen curtains on the far side of the sofa.
    block(-800, -560, 590, 570, 0, gradient((-330, 0), (-210, 0), [(0, trim), (1, (39, 74, 89))]))
    block(-210, -560, 512, 577, 0, paint(BLUE, 0.14))
    for x in (-211, -24, 119):
        block(x, -520, 3.2, 507, 0, paint(wall))
        block(x + 3.1, -520, 0.6, 507, 0, paint(FROST, 0.47))
    block(-210, -21, 510, 8, 0, paint(trim))
    block(-210, -21, 510, 1.1, 0, paint(FROST, 0.55))
    for x in [-225, -218, -209, -200, -193, 77, 85, 91, 104, 111, 120]:
        drift = -8 if x < 0 else 8
        shape(
            gradient(
                (x - 5, -60), (x + 12, -60), [(0, (14, 42, 61), 0.92), (0.85, (47, 84, 108), 0.86), (1, FROST, 0.5)]
            ),
            (x, -510),
            (x + 13, -510),
            (x + 12, -138, x + drift + 13, -121, x + drift + 16, -19),
            (x + drift + 9, -15, x + drift + 2, -17),
            (x + drift, -145, x - 3, -198, x, -510),
        )
    block(-800, -14, 1500, 380, 0, cloth(-14, 110, (33, 64, 80), GROUND))
    glow(c, -40, 1, 132, 27, FROST, 0.10)
    for x in (-194, -23, 119):
        shape(paint(NIGHT, 0.23), (x, -14), (x + 2, -14), (x - 85, 115), (x - 92, 115))
    # A pool of lamplight is the one warm colour in the room.
    c.save()
    if upright:
        c.translate(62, -10)
    glow(c, -295, -100, 103, 158, (242, 139, 72), 0.24)
    block(-295, -132, 2.4, 128, 0, paint(DEEP))
    block(-308, -6, 28, 4, 2, paint(DEEP))
    shape(cloth(-152, 33, (200, 132, 77), (255, 224, 157)), (-308, -152), (-280, -152), (-271, -119), (-317, -119))
    block(-317, -120, 46, 2.2, 1.1, paint(STAR))
    glow(c, -294, -121, 59, 48, AMBER, 0.13)
    c.restore()
    # A plant balances the lamp across the window.
    for i in range(10):
        theta = -1.12 + i * 0.25
        bx, by = 65, -29
        dx, dy = sin(theta) * (35 + i % 3 * 7), -cos(theta) * (51 + i % 3 * 9)
        midx, midy = bx + 0.45 * dx, by + 0.76 * dy
        shape(paint((25, 62, 69)), (bx, by), (midx, midy, bx + dx, by + dy), (midx + 1.6, midy, bx + 1, by))
        c.save()
        c.translate(bx + dx * 0.68, by + dy * 0.82)
        c.rotate(theta * 74)
        shape(
            paint([(25, 64, 73), (31, 79, 85), (21, 54, 69)][i % 3]),
            (0, 5),
            (-13, -8, -2, -18, 0, -23),
            (3, -19, 12, -7, 0, 5),
        )
        c.restore()
    shape(
        gradient((48, 0), (81, 0), [(0, (93, 110, 112)), (1, (34, 52, 66))]), (48, -39), (81, -39), (77, -12), (53, -12)
    )
    block(46, -40, 37, 4, 1, paint((91, 113, 119)))

    # Low sofa with separate cushions, piping, two wooden feet and a loose throw pillow.
    glow(c, -196, -0.5, 145, 14, NIGHT, 0.83, add=False)
    for x in (-257, -122):
        block(x, -17, 7, 17, 1.6, paint(DEEP))
    block(-269, -85, 150, 73, 11, cloth(-85, 68, (42, 87, 108), (18, 41, 60)))
    for x in (-267, -216):
        block(x, -89, 50, 53, 8, cloth(-89, 42, (59, 111, 132), (28, 63, 86)))
        block(x + 6, -89, 38, 0.85, 0.4, paint(FROST, 0.32))
    shape(
        cloth(-86, 45, (61, 113, 134), (27, 65, 84)),
        (-182, -86),
        (-168, -91, -164, -89, -161, -78),
        (-157, -64),
        (-154, -46, -159, -39, -163, -39),
        (-180, -39),
        (-187, -47, -188, -79, -182, -86),
    )
    block(-271, -31, 160, 20, 5, cloth(-31, 20, (25, 62, 82), (16, 36, 55)))
    block(-267, -47, 90, 18, 6, cloth(-47, 18, (54, 110, 129), (25, 62, 82)))
    # The cushion takes the weight a fraction before he moves, and rebounds at seat-off.
    compression = curve(t, (0, 4), (0.87, 5), (2.21, 3), (2.42, 3.6), (2.83, -0.55), (3.16, 0))
    y = -44 + compression
    shape(
        cloth(-45, 16, (81, 137, 156), (29, 65, 89)),
        (-179, -43),
        (-160, y - 1, -143, y + 1, -115, -43),
        (-107, -43, -107, -31, -113, -30),
        (-175, -29),
        (-183, -30, -184, -40, -179, -43),
    )
    block(-268, -30, 155, 0.75, 0.37, paint(FROST, 0.20))
    c.save()
    c.translate(-214, -62)
    c.rotate(-14)
    shape(
        gradient((-18, -18), (9, 18), [(0, (183, 113, 75)), (0.66, (138, 77, 58)), (1, (74, 58, 62))]),
        (-20, -19),
        (-14, -17, 9, -22, 19, -18),
        (15, -7, 21, 6, 18, 17),
        (14, 20, -7, 16, -21, 19),
        (-18, 10, -22, -5, -20, -19),
    )
    shape(paint(STAR, 0.16), (-20, -19), (-6, -19, 3, -22, 19, -18), (5, -18, -4, -15, -20, -19))
    c.restore()
    block(-274, -66, 27, 54, 8, cloth(-66, 54, (55, 106, 120), (20, 48, 65)))
    block(-272, -66, 21, 1.3, 0.65, paint(DAWN, 0.34))
    # A folded knit blanket over the arm.
    block(-257, -68, 34, 11, 4, paint((90, 124, 132)))
    block(-256, -66, 26, 47, 2, cloth(-66, 43, (78, 115, 130), (44, 75, 92)))
    for y in (-32, -28):
        block(-256, y, 26, 1, 0, paint(FROST, 0.5))
    for x in range(-255, -229, 3):
        block(x, -20, 1.5, 5, 0.7, paint((68, 98, 114)))

    # Contact shadows follow the soles and fall away on lift.
    if empty:
        return
    u = progress(t)
    for near in (False, True):
        b = boot(near, u, t)
        glow(c, b.ankle[0] + 5, 0, 28, 4, NIGHT, 0.62 * (1 - smooth(-b.ankle[1], 8, 22)), add=False)


def framing(t, w, h, until):
    wide = w > h
    leave = smooth(t, 1.37, 4.93)
    reveal = smooth(t, 5.63, until + 0.48)
    base_x = mix(0.517 if wide else 0.49, 0.51 if wide else 0.322, leave)
    x = w * mix(base_x, 0.59 if wide else 0.543, reveal)
    y = h * mix(0.813 if wide else 0.696, 0.587 if wide else 0.607, reveal)
    start_zoom = mix(4.52 if wide else 4.18, 3.88 if wide else 4.32, leave)
    scale = mix(start_zoom, 1.84 if wide else 1.61, reveal)
    # Camera momentum comes from the walk as a whole, not the oscillation of the hips.
    follow = progress(t - 0.18)
    track = curve(
        t, (0, -148), (1.6, -146), (2.56, -134), (3.45, -98), (4.20, -73), (4.90, -25), (5.65, 14), (6.32, 43)
    )
    track = mix(track, follow * TREAD - 15, smooth(t, 5.34, 6.20))
    rise = max(0, follow - 1.22) + 0.22 * min(1.0, max(0, (follow - 0.78) / 0.44)) ** 2
    return x - track * scale, y + rise * RISE * scale, scale


@lru_cache(maxsize=128)
def load_image(folder, sequence, frame):
    return skia.Image.open(str(folder / sequence / f"{frame:04d}.png"))


def draw_image(c, image, x, y, side, alpha=1):
    region = skia.Rect.MakeXYWH(x - side / 2, y - side / 2, side, side)
    c.drawImageRect(image, region, skia.SamplingOptions(skia.CubicResampler.Mitchell()), skia.Paint(Alphaf=alpha))


def tread(c, art, n, t, u):
    bounds = tread_bounds(n)
    x, y = n * TREAD + 5.5, bounds.top()
    age = t - LANDINGS[n] if 0 < n < len(LANDINGS) else -1
    heat = smooth(age, 0, 0.125)
    strike = heat * (1 - smooth(age, 0.14, 0.49))
    strength = 1 - 0.50 * smooth(n - u, 4, 15)
    # A tread has only its top edge. The sky shows between every two footfalls.
    glow(c, bounds.centerX(), bounds.centerY(), bounds.width(), 7, NIGHT, 0.18 * (1 - heat), add=False)
    glow(c, x, y, 34, 8, HONEY, 0.38 * heat + 0.32 * strike)
    c.drawRoundRect(bounds, 0.97, 0.97, paint(tint((209, 239, 244), STAR, heat), strength))
    if age < 0:
        return
    # The light appears on contact. It can be seen as a whole flame once the boot has lifted.
    fire_x = x - 10.1 * (1 - smooth(u - n, 1.15, 1.72))
    size = 0.32 * heat + 0.68 * smooth(u - n, 0.94, 1.41)
    tall = (16.7 + 1.05 * sin(6 * t + n)) * size
    glow(c, fire_x, y - 5, 46, 37, AMBER, heat * (0.35 + strike * 0.4))
    if tall > 0.1:
        image = load_image(art, "fire", round(age * FPS))
        draw_image(c, image, fire_x, y - tall * 0.5, tall * 480 / 312)
    if age < 0.86:
        rng = random.Random(n * 235)
        for _ in range(13):
            vx, vy = rng.uniform(-45, 37), rng.uniform(21, 86)
            life, size = rng.uniform(0.34, 0.86), rng.uniform(0.52, 1.28)
            if age < life:
                k = age / life
                px, py = fire_x + vx * age, y - vy * age + 24 * age * age
                r = (1 - k) * size
                c.drawCircle(px, py, r, paint(tint(STAR, AMBER, k)))


def climber(c, t, air, *, phone=None, footwear=None):
    gaze = smooth(air, 0.62, 1.04) * (1 - smooth(air, 1.14, 1.57))
    parts = list(figure(t, gaze, phone=phone))
    hip = pelvis(t, progress(t))
    warm = smooth(t, LANDINGS[1], LANDINGS[1] + 0.25)
    silhouette(c, parts, hip, warm, footwear=footwear)


def silhouette(c, parts, hip, warm, *, footwear=None):
    edge = gradient(
        hip - point(0, 90),
        hip + point(0, 91),
        [(0, FROST), (0.52, tint(CLOUD, HONEY, 0.5 * warm)), (1, tint(CLOUD, HONEY, warm))],
    )
    c.save()
    c.translate(0.83, -0.65 + 1.31 * warm)
    for path, _ in parts:
        c.drawPath(path, edge)
    c.restore()
    near = False
    for path, part in parts:
        # Dress each foot in depth order. The near shin can pass in front of the far laces.
        if part == "sole" and footwear:
            footwear(c, near)
            near = True
            continue
        if part == "screen":
            box = path.computeTightBounds()
            glow(c, box.centerX() - 4, box.centerY(), 36, 36, FROST, 0.22)
            c.drawPath(path, paint(PAPER))
            continue
        ink = CLOTHES[part]
        shade = tint(ink, AMBER, warm * (0.37 if part == "sole" else 0.075))
        if part == "collar":
            ink = shade = tint(ink, AMBER, warm * 0.8)
        c.drawPath(path, gradient(hip + point(0, 37), hip + point(0, 94), [(0, ink), (1, shade)]))


def ascent(c, art, t, w, h, air, launch, *, footwear=None):
    u = progress(t)
    x, y, scale = framing(t, w, h, launch)
    c.save()
    c.translate(x, y)
    c.scale(scale, scale)
    outside = smooth(t, 3.88, 5.13)
    if outside < 1:
        c.saveLayer(None, skia.Paint(Alphaf=1 - outside))
        living_room(c, t, w < h)
        c.restore()
    if outside > 0:
        c.saveLayer(None, skia.Paint(Alphaf=outside))
        # As the floor falls away, the last foothold remains.
        start = mix(-385, -8, smooth(t, 4.24, 6.40))
        c.drawRoundRect(skia.Rect.MakeLTRB(start, 0, 19.5, 1.94), 0.97, 0.97, paint(FROST))
        c.restore()
    if t > 4.31:
        c.saveLayer(None, skia.Paint(Alphaf=smooth(t, 4.31, 5.07)))
        for n in range(1, math.ceil((w - x) / (TREAD * scale)) + 2):
            tread(c, art, n, t, u)
        c.restore()
    climber(c, t, air, footwear=footwear)
    c.restore()

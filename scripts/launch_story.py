#!/usr/bin/env python3
"""Film the climb and the spark, in portrait and landscape.

    ANDROID_HOME=~/Android/Sdk ./gradlew :app:testDebugUnitTest --rerun --tests '*LaunchStoryTest*' -Pmo.acts.out=<art>
    uv run --python 3.12 --with skia-python --with numpy --with imageio-ffmpeg scripts/launch_story.py <art> <out>

The app renders both the small fires and Mo. All other motion is evaluated at the frame's time
so the same edit can be scrubbed with --at, drafted at --size 0.4, or rendered in parallel.
"""

import argparse
import math
import random
import subprocess
from functools import lru_cache
from math import cos, pi, sin
from multiprocessing import Pool
from pathlib import Path

import imageio_ffmpeg
import numpy as np
import skia

from launch_walk import (
    LANDINGS,
    RISE,
    TREAD,
    check_stride,
    figure,
    horizontal,
    mix,
    pelvis,
    point,
    progress,
    smooth,
    tread_bounds,
)

ROOT = Path(__file__).resolve().parents[1]
FPS, LENGTH = 30, 15
LIFT, APPEAR, WAVE, MARK = 6.62, 8.4, 9.18, 12.0
CLIMB_END = 8.5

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

    def draw(self, c, t):
        w, h = self.w, self.h
        distance = progress(t) * TREAD
        # The horizon falls as the climber gains height. The sky behind Mo is left uninterrupted.
        horizon = h * (0.697 if w < h else 0.726) + distance * 0.31 + h * smooth(t, 7.3, 9.25)
        warmth = smooth(t, 2.8, 6.65)
        dusk = smooth(t, 7.65, 9.48)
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


def framing(t, w, h):
    """Stay in profile. The wider view reveals the path, then holds while the spark crosses it."""
    open_up = smooth(t, 3.84, 7.22)
    if w < h:
        x = w * mix(0.30, 0.54, open_up)
        y = h * mix(0.76, 0.576, open_up)
        scale = mix(4.0, 1.31, open_up)
    else:
        x = w * mix(0.54, 0.58, open_up)
        y = h * mix(0.81, 0.543, open_up)
        scale = mix(3.48, 1.53, open_up)
    # Let the climber get a little ahead of us as the spark overtakes him.
    follow = progress(t - 0.155 * smooth(t, 2.45, 4.12))
    # Round off the start of the upward pan over the first weight transfer.
    rise = max(0, follow - 1.18) + 0.18 * min(1.0, max(0, (follow - 0.82) / 0.36)) ** 2
    return x - horizontal(follow) * scale, y + rise * RISE * scale, scale


@lru_cache(maxsize=128)
def load_image(folder, sequence, frame):
    return skia.Image.open(str(folder / sequence / f"{frame:04d}.png"))


def draw_image(c, image, x, y, side, alpha=1):
    region = skia.Rect.MakeXYWH(x - side / 2, y - side / 2, side, side)
    c.drawImageRect(image, region, skia.SamplingOptions(skia.CubicResampler.Mitchell()), skia.Paint(Alphaf=alpha))


def tread(c, art, n, t, u):
    bounds = tread_bounds(n)
    x, y = n * TREAD + 4, bounds.top()
    age = t - LANDINGS[n] if 0 < n < len(LANDINGS) else -1
    heat = smooth(age, 0, 0.125)
    strike = heat * (1 - smooth(age, 0.14, 0.49))
    strength = 1 - 0.50 * smooth(n - u, 4, 15)
    # A tread has only its top edge. The sky shows between every two footfalls.
    glow(c, bounds.centerX(), bounds.centerY(), bounds.width(), 7, NIGHT, 0.18 * (1 - heat), add=False)
    glow(c, x, y, 34, 8, HONEY, 0.38 * heat + 0.32 * strike)
    c.drawRoundRect(bounds, 1.38, 1.38, paint(tint((209, 239, 244), STAR, heat), strength))
    if age < 0:
        return
    # The light appears on contact. It can be seen as a whole flame once the boot has lifted.
    fire_x = x - 13 * (1 - smooth(u - n, 1.15, 1.72))
    size = 0.32 * heat + 0.68 * smooth(u - n, 0.94, 1.41)
    tall = (21 + 1.35 * sin(6 * t + n)) * size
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


def climber(c, t):
    parts = list(figure(t))
    hip = pelvis(t, progress(t))
    warm = smooth(t, LANDINGS[1], LANDINGS[1] + 0.25)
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
    for path, part in parts:
        ink = CLOTHES[part]
        shade = tint(ink, AMBER, warm * (0.37 if part == "sole" else 0.075))
        if part == "collar":
            ink = shade = tint(ink, AMBER, warm * 0.8)
        c.drawPath(path, gradient(hip + point(0, 37), hip + point(0, 94), [(0, ink), (1, shade)]))


def ascent(c, art, t, w, h):
    u = progress(t)
    x, y, scale = framing(t, w, h)
    c.save()
    c.translate(x, y)
    c.scale(scale, scale)
    for n in range(0, math.ceil((w - x) / (TREAD * scale)) + 2):
        tread(c, art, n, t, u)
    climber(c, t)
    c.restore()


def flight(t, w, h):
    """The spark moves independently of the stairs. Each knot gives position and velocity in frame units."""
    if w < h:
        keys = [
            (LIFT, -0.08, 0.76, 0.96, -0.46),
            (7.18, 0.31, 0.52, 0.44, -0.52),
            (7.76, 0.73, 0.285, 0.77, 0.04),
            (8.08, 0.91, 0.415, -0.03, 0.61),
            (APPEAR, 0.69, 0.568, -0.90, 0.08),
            (8.91, 0.465, 0.396, 0.02, 0.02),
            (WAVE, 0.50, 0.438, 0, 0),
        ]
    else:
        keys = [
            (LIFT, -0.06, 0.90, 1.06, -0.39),
            (7.18, 0.383, 0.539, 0.48, -0.86),
            (7.76, 0.682, 0.146, 0.54, 0.08),
            (8.08, 0.798, 0.369, -0.04, 1.13),
            (APPEAR, 0.666, 0.605, -0.60, 0.13),
            (8.91, 0.48, 0.328, 0.02, 0.04),
            (WAVE, 0.5, 0.404, 0, 0),
        ]
    for a, b in zip(keys, keys[1:]):
        if t < b[0]:
            break
    dt = b[0] - a[0]
    k = max(0, min((t - a[0]) / dt, 1))
    return point(
        *(
            scale * (mix(a[i], b[i], smooth(k)) + dt * k * (1 - k) * ((1 - k) * a[i + 2] - k * b[i + 2]))
            for i, scale in [(1, w), (2, h)]
        )
    )


def trail(c, t, w, h):
    if t < LIFT or t >= APPEAR + 0.78:
        return
    approach = smooth(t, 7.18, APPEAR + 0.24)
    fade = 1 - smooth(t, APPEAR - 0.08, APPEAR + 0.78)
    r = (12 + 37 * approach) * fade
    head = flight(t, w, h)
    times = np.linspace(t - 0.59, t, 82)
    spine = np.array([flight(at, w, h) for at in times])
    vx, vy = np.gradient(spine, axis=0).T
    across = np.stack([-vy, vx], axis=1) / np.maximum(0.001, np.hypot(vx, vy)[:, None])
    u = np.linspace(0, 1, len(spine))[:, None]
    for i, (x, y) in enumerate(spine[::2]):
        glow(c, x, y, r * 2.6, r * 2.6, AMBER, 0.057 * fade * smooth(i, 0, 27))

    def ribbon(line, width, rgb, alpha):
        offset = across * width
        points = np.concatenate([line - offset, (line + offset)[::-1]])
        path = skia.Path().addPoly([skia.Point(*p) for p in points], True)
        c.drawPath(path, paint(rgb, alpha * fade))

    for side in (-1, 1):
        separation = side * (1 - u) * r * (1.42 + np.sin(7 * u + 2 * t + side))
        ribbon(spine + across * separation, r * 0.043 * np.sin(pi * u), HONEY, 0.72)
    for width, rgb, alpha in [(0.92, FIRE, 0.47), (0.62, AMBER, 0.98), (0.35, HONEY, 1), (0.18, STAR, 1)]:
        ribbon(spine, r * width * u**2.5, rgb, alpha)
    # Embers leave the curve with the speed and direction they had on release.
    rng = random.Random(50)
    for i in range(182):
        born = LIFT + i * 0.013
        age = t - born
        spread = rng.uniform(-114, 114)
        life, size = rng.uniform(0.18, 0.57), rng.uniform(2.1, 6.6)
        if not 0 < age < life:
            continue
        p = flight(born, w, h)
        velocity = (p - flight(born - 0.01, w, h)) / 0.01
        direction = point(-velocity[1], velocity[0]) / max(1.0, math.hypot(*velocity))
        at = p + (velocity * 0.14 + direction * spread) * age - point(0, 75 * age * age)
        c.drawCircle(*at, size * (1 - age / life), paint(HONEY if i % 3 else GLINT, fade))
    glow(c, *head, r * 6.3, r * 6.3, AMBER, 0.33 * fade)
    glow(c, *head, r * 2.6, r * 2.6, HONEY, 0.52 * fade)
    c.drawCircle(*head, r, paint(AMBER, fade))
    c.drawCircle(*head, r * 0.81, paint(STAR, fade))
    glint(c, *head, r * 2.1, PAPER, fade)


def hero(c, art, t, w, h):
    if t < APPEAR:
        return
    arrive = smooth(t, APPEAR, 8.99)
    tuck = smooth(t, 11.28, 12.32)
    x, y = flight(t, w, h)
    full = 886 if w < h else 625
    size = mix(52, full, arrive)
    # His feet are 187 units below the centre of the icon. Keep them on the light as he bounces.
    hop = smooth(t, 11.32, 11.64) * (1 - smooth(t, 11.64, 12.32))
    y += 6 * sin((t - WAVE) * 4.8) * (1 - tuck) * smooth(t, WAVE, WAVE + 0.4) - 48 * hop
    y = mix(y, h * (0.388 if w < h else 0.342), tuck)
    size = mix(size, 632 if w < h else 463, tuck)
    ground = h * (0.438 if w < h else 0.404) + full * 187 / 343
    glow(c, w / 2, ground + 2, size * 0.55, size * 0.065, AMBER, 0.27 * arrive * (1 - tuck))
    light = smooth(t, APPEAR, 8.65)
    glow(c, x, y + size * 0.09, size * 1.2, size * 1.2, AMBER, 0.12 * light)
    glow(c, x, y + size * 0.1, size * 0.61, size * 0.63, FIRE, 0.27 * light)
    for i in range(20):
        start = 8.73 + i % 4 * 0.038
        k = (t - start) / (1.2 + 0.12 * (i % 5))
        if not 0 < k < 1:
            continue
        angle = i * (2 * pi / 20) + 0.07 * sin(i)
        distance = size * (0.21 + (0.49 + 0.061 * (i % 3)) * (2 - k) * k)
        px, py = x + distance * cos(angle), y + distance * sin(angle) * 0.86 + size * (0.23 * k * k - 0.18 * k)
        glint(c, px, py, size * (0.017 + i % 3 * 0.008) * (1 - k), HONEY if i % 2 else STAR, 1 - k)
    for i, (sx, sy) in enumerate([(-0.49, -0.23), (0.46, -0.36), (0.55, 0.07), (-0.55, 0.16)]):
        strength = (0.67 + 0.33 * sin(5.3 * t + i * 2.7)) * smooth(t, 9.3, 10.1) * (1 - smooth(t, 12.3, 13.2))
        glint(c, x + size * sx, y + size * sy, size * 0.042 * strength, HONEY if i % 2 else GLINT, strength)
    mo = load_image(art, "spark", min(round((MARK - APPEAR) * FPS), round((t - APPEAR) * FPS)))
    draw_image(c, mo, x, y, size * 480 / 343, smooth(t, APPEAR, APPEAR + 0.10))


@lru_cache(maxsize=2)
def face(weight):
    path = ROOT / f"app/src/main/res/font/nunito_{weight}.ttf"
    return skia.Typeface.MakeFromFile(str(path))


def line(c, text, x, y, size, alpha, *, ink=PAPER, centre=True, weight="extrabold", tracking=-0.022):
    if alpha <= 0:
        return
    font = skia.Font(face(weight), size)
    font.setHinting(skia.FontHinting.kNone)
    font.setLinearMetrics(True)
    font.setSubpixel(True)
    widths = font.getWidths(font.textToGlyphs(text))
    positions = np.cumsum([0] + [n + tracking * size for n in widths[:-1]])
    if centre:
        positions -= (positions[-1] + widths[-1]) / 2
    blob = skia.TextBlob.MakeFromPosTextH(text, positions, 0, font)
    c.drawTextBlob(blob, x, y, paint(ink, alpha))


def lettering(c, t, w, h):
    upright = w < h
    x = w / 2 if upright else 159
    y = 357 if upright else 308
    opening = smooth(t, 0.03, 0.35)
    out = smooth(t, 2.7, 3.08)
    second = smooth(t, 0.21, 0.59)
    line(
        c,
        "Some days,",
        x,
        y + 32 * (1 - opening) - 25 * out,
        118 if upright else 111,
        opening * (1 - out),
        centre=upright,
    )
    line(
        c,
        "small habits are hard to start.",
        x,
        y + 90 + 28 * (1 - second) - 20 * out,
        63 if upright else 53,
        second * (1 - out),
        centre=upright,
        weight="semibold",
    )
    walk = smooth(t, 3.05, 3.50)
    gone = smooth(t, 5.37, 5.98)
    line(
        c,
        "Walk anyway.",
        x,
        y + 64 + 36 * (1 - walk) - 20 * gone,
        123 if upright else 112,
        walk * (1 - gone),
        centre=upright,
    )
    if t < 9:
        return
    up = smooth(t, 9.10, 9.61)
    aside = smooth(t, 11.02, 11.43)
    line(
        c,
        "Your routines keep Mo warm.",
        w / 2,
        (1482 if upright else 913) + 28 * (1 - up) + 10 * aside,
        64 if upright else 66,
        up * (1 - aside),
    )
    # The name resolves behind the flying figure, clearing his face as he folds into the icon.
    settle = smooth(t, 11.13, 12.35)
    alpha = smooth(t, 9.34, 10.1) * (0.126 + 0.874 * smooth(t, 11.52, 12.36))
    width = mix(w * 0.986, 918 if upright else 1090, settle)
    size = width / 5.15
    baseline = mix(h * (0.353 if upright else 0.345), 1260 if upright else 781, settle)
    line(c, "Momentum", w / 2, baseline, size, alpha, tracking=-0.044)
    cta = smooth(t, 12.02, 12.62)
    line(
        c,
        "Move one step forward.",
        w / 2,
        (1377 if upright else 895) + 18 * (1 - cta),
        65,
        cta,
        ink=HONEY,
        weight="semibold",
    )


class Film:
    def __init__(self, art, width, height):
        self.art, self.w, self.h = art, width, height
        self.design = (1080, 1920) if width < height else (1920, 1080)
        self.sky = Sky(*self.design)
        info = skia.ImageInfo.Make(width, height, skia.ColorType.kRGBA_F16_ColorType, skia.AlphaType.kPremul_AlphaType)
        self.surface = skia.Surface.MakeRaster(info)
        self.buff = np.empty((height, width, 4), np.float16)
        self.info = info
        self.grain = np.random.default_rng(42).random((height, width, 1), np.float32)

    def frame(self, t):
        w, h = self.design
        c = self.surface.getCanvas()
        c.save()
        c.scale(self.w / w, self.h / h)
        self.sky.draw(c, t)
        if t < CLIMB_END:
            if t > 7.7:
                c.saveLayer(None, skia.Paint(Alphaf=1 - smooth(t, 7.7, CLIMB_END)))
            ascent(c, self.art, t, w, h)
            if t > 7.7:
                c.restore()
        lettering(c, t, w, h)
        trail(c, t, w, h)
        hero(c, self.art, t, w, h)
        c.restore()
        self.surface.readPixels(self.info, self.buff, self.w * 8, 0, 0)
        # One fixed grain pattern keeps the gradients free of bands without shimmer on the hold.
        rgb = self.buff[:, :, :3].astype(np.float32)
        rgb *= 255
        rgb += self.grain * 2.2 - 0.6
        return np.clip(rgb, 0, 255).astype(np.uint8)


def begin(*args):
    global film
    film = Film(*args)


def drawn(index):
    return film.frame(index / FPS).tobytes()


def still(job):
    t, path = job
    rgba = np.dstack([film.frame(t), np.full((film.h, film.w), 255, np.uint8)])
    skia.Image.fromarray(rgba, skia.ColorType.kRGBA_8888_ColorType).save(str(path))


def encode(path, w, h, frames, threads):
    colour = "scale=out_color_matrix=bt709:out_range=tv,setsar=1,setparams=range=tv:colorspace=bt709:color_primaries=bt709:color_trc=bt709"
    command = [
        imageio_ffmpeg.get_ffmpeg_exe(),
        "-y",
        "-v",
        "error",
        "-f",
        "rawvideo",
        "-pix_fmt",
        "rgb24",
        "-s",
        f"{w}x{h}",
        "-r",
        str(FPS),
        "-i",
        "-",
        "-filter_threads",
        "1",
        "-vf",
        colour,
        "-c:v",
        "libx264",
        "-threads",
        str(threads),
        "-refs",
        "4",
        "-preset",
        "slow",
        "-crf",
        "17",
        "-pix_fmt",
        "yuv420p",
        "-movflags",
        "+faststart",
        str(path),
    ]
    with subprocess.Popen(command, stdin=subprocess.PIPE) as encoder:
        for frame in frames:
            encoder.stdin.write(frame)
        encoder.stdin.close()
        if encoder.wait():
            raise SystemExit("ffmpeg failed")
    print(path, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("pictures", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("--only", choices=["upright", "wide"])
    parser.add_argument("--at", type=float, nargs="+", help="save these moments as pictures instead of a film")
    parser.add_argument("--name", default="mo-story")
    parser.add_argument("--size", type=float, default=1.0, help="part of the full size, for a draft")
    parser.add_argument("--jobs", type=int, default=8, help="how many frames are drawn at once")
    args = parser.parse_args()
    if args.size < 0.01 or args.jobs < 1:
        parser.error("--size must be at least 0.01 and --jobs must be positive")
    if not args.at:
        check_stride(CLIMB_END, FPS)
    args.out.mkdir(parents=True, exist_ok=True)
    for shape in [args.only] if args.only else ["upright", "wide"]:
        design = (1920, 1080) if shape == "wide" else (1080, 1920)
        w, h = (int(side * args.size) // 2 * 2 for side in design)
        with Pool(args.jobs, begin, (args.pictures, w, h)) as pool:
            if args.at:
                pool.map(still, [(t, args.out / f"{args.name}-{shape}-{t:05.2f}.png") for t in args.at], chunksize=1)
            else:
                frames = pool.imap(drawn, range(int(LENGTH * FPS)), chunksize=1)
                encode(args.out / f"{args.name}-{shape}.mp4", w, h, frames, min(5, args.jobs))


if __name__ == "__main__":
    main()

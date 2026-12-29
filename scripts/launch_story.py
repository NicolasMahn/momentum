#!/usr/bin/env python3
"""The launch video as a story: somebody starts up an endless staircase, every step lights a flame, and one flame is Mo.

    ANDROID_HOME=~/Android/Sdk ./gradlew :app:testDebugUnitTest --rerun --tests '*LaunchFilmTest.waking' \
        -Pmo.acts.out=<dir> -Pmo.acts.step=3 -Pmo.acts.font=1
    uv run --python 3.12 --with skia-python --with numpy --with imageio-ffmpeg scripts/launch_story.py <dir> <out>

Mo is drawn by the app's own code. The stairs, the walker and the small flames are drawn here, in a
scene of its own measured in metres: x runs up the stairs, y is up and z is across them. A frame
depends on its time alone, so frames are drawn in any order and side by side.
"""

import argparse
import math
import random
import subprocess
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path

import imageio_ffmpeg
import numpy as np
import skia

ROOT = Path(__file__).resolve().parents[1]
FPS = 30
LENGTH = 25.5

# The app's own values: GeneratedPalette.kt and MoPalette.kt.
GROUND = (13, 24, 30)
ON_SURFACE, ON_VARIANT = (236, 243, 248), (172, 186, 195)
FLAME = [(253, 71, 17), (254, 124, 28), (247, 196, 1), (255, 240, 122)]
FIRELIGHT = (255, 128, 44)

RISE, TREAD, HALF = 0.24, 0.36, 1.15
FLAME_TALL, FLAME_OUT = 0.34, 0.62

# When a foot comes down on each stair. Every step comes a little sooner than the one before.
STEPS = [6.3, 7.3, 8.15, 8.9, 9.55, 10.15, 10.7, 11.2]
while STEPS[-1] < LENGTH + 2:
    STEPS.append(STEPS[-1] + 0.46)

# The flame the camera flies to, and when: it leaves the walker, and Mo's own pictures take over in the blur.
CHOSEN = 6
FLIES, ARRIVES, WAKES = 12.3, 15.6, 14.9
# While he waves you along, the stairs he means come into the picture.
PARTS = (20.8, 23.6)

# What is said: words, from, to, size, and how far down the picture (upright, wide).
WORDS = [
    ("Some days, small habits\ntake convincing.", 0.8, 5.0, 66, (0.17, 0.2)),
    ("It still makes sense\nto start walking.", 6.9, 11.0, 66, (0.17, 0.2)),
    ("Mo lives on your\nAndroid home screen.", 16.7, 19.0, 66, (0.74, 0.46)),
    ("He burns hot when\nyou keep routines.", 19.0, 21.4, 66, (0.74, 0.46)),
    ("Move one step forward.", 21.6, 99, 66, (0.74, 0.46)),
    ("Momentum", 22.5, 99, 128, (0.82, 0.6)),
]


def ease(x):
    x = min(max(x, 0.0), 1.0)
    return x * x * x * (x * (6 * x - 15) + 10)


def ramp(t, start, end):
    return ease((t - start) / (end - start))


def mix(a, b, k):
    return a + (b - a) * k


def colour(rgb, alpha=1.0):
    return skia.Color4f(rgb[0] / 255, rgb[1] / 255, rgb[2] / 255, alpha)


def paint(rgb, alpha=1.0, **more):
    return skia.Paint(Color4f=colour(rgb, alpha), AntiAlias=True, **more)


def radial(centre, radius, rgb, stops, plus=False):
    """Light of one colour that fades outward. [stops] are (place, strength) pairs."""
    shader = skia.GradientShader.MakeRadial(
        skia.Point(*map(float, centre)), max(float(radius), 1e-3),
        [skia.Color(*rgb, int(255 * min(1, max(0, a)))) for _, a in stops], [p for p, _ in stops])
    p = skia.Paint(Shader=shader, AntiAlias=True, Dither=True)
    if plus:
        p.setBlendMode(skia.BlendMode.kPlus)
    return p


# Light on a surface at a height from the flame, as it falls off with the distance along it.
POOL = [(r, (1 / (1 + (r * 5) ** 2) ** 1.5 - 0.0075 * r)) for r in (0, 0.05, 0.1, 0.15, 0.2, 0.3, 0.4, 0.55, 0.75)] + [(1.0, 0.0)]
HALO = [(r, (1 - r) ** 3) for r in (0, 0.1, 0.2, 0.35, 0.5, 0.7, 0.85, 1.0)]


# ---- the walker

def climbed(t):
    """How many stairs are behind the walker, without a jerk at any step."""
    times = [STEPS[0] - 1.0] + STEPS
    if t <= times[0]:
        return 0.0
    i = max(k for k, at in enumerate(times) if at <= t)
    i = min(i, len(times) - 2)
    span = times[i + 1] - times[i]
    k = (t - times[i]) / span
    before = span if i == 0 else times[i] - times[i - 1]
    after = times[i + 2] - times[i + 1] if i + 2 < len(times) else span
    a = 0.0 if i == 0 else 2 * span / (span + before)
    b = 2 * span / (span + after)
    return i + (k**3 - 2 * k**2 + k) * a + (3 * k**2 - 2 * k**3) + (k**3 - k**2) * b


def knee(hip, ankle, thigh=0.45, shin=0.45):
    d = ankle - hip
    far = min(np.linalg.norm(d), thigh + shin - 1e-4)
    along = d / np.linalg.norm(d)
    reach = (thigh**2 - shin**2 + far**2) / (2 * far)
    out = math.sqrt(max(thigh**2 - reach**2, 0))
    forward = np.array([-along[1], along[0], 0.0])
    if forward[0] < 0:
        forward = -forward
    return hip + along * reach + forward * out


def foot(side, t):
    """Where an ankle is and how far its toes point down. The right foot takes the first stair, and each foot every second one."""
    steps = list(range(1 if side > 0 else 2, len(STEPS) + 1, 2))
    at, lift, pitch = 0.0, 0.0, 0.0
    for n in steps:
        lands = STEPS[n - 1]
        leaves = lands - (0.85 if n == 1 else 0.86 * (lands - STEPS[n - 2]))
        if t >= lands:
            at = n
            continue
        if t > leaves:
            k = (t - leaves) / (lands - leaves)
            was = max(n - 2, 0)
            # Up first and then forward, so the toes clear the edge.
            forward, up = ease(k**1.25), ease(min(k * 1.45, 1))
            return at * 0 + mix(was, n, forward), mix(was, n, up) * RISE + 0.07 + 0.09 * math.sin(math.pi * k), 0.55 * math.sin(math.pi * k) * (1 - k)
        break
    # Before the first real step the foot comes up once, and goes back down.
    if side > 0 and t < STEPS[0] - 0.9:
        lift = 0.17 * ramp(t, 2.7, 3.35) * (1 - ramp(t, 3.75, 4.4))
        pitch = lift * 1.6
    return at, at * RISE + 0.07 + lift, pitch


def walker(t):
    """The body as round-ended limbs: (from, to, radius at each) in metres."""
    u = climbed(t)
    going = ramp(t, STEPS[0] - 0.9, STEPS[0] + 0.8)
    breath = math.sin(t * 1.9) * 0.006 * (1 - going)
    phase = u * math.pi
    sway = 0.022 * math.sin(phase) * going
    settle = 0.01 * going * math.cos(2 * phase)
    droop = 1 - 0.75 * ramp(t, STEPS[0] - 1.6, STEPS[0] + 2.0)
    hip = np.array([(0.38 + u - 0.47 * going) * TREAD, (u - 0.86 * min(u, 1)) * RISE + 0.945 - 0.02 * going + breath * 0.5 + settle, sway])
    lean = mix(0.05, 0.2, going) + 0.06 * droop
    spine = np.array([math.sin(lean), math.cos(lean), 0])
    chest = hip + spine * 0.47 + np.array([0.0, breath, 0])
    neck = chest + np.array([math.sin(lean + 0.35 * droop), math.cos(lean + 0.35 * droop), 0]) * 0.13
    nods = lean * 0.4 + 0.62 * droop
    head = neck + np.array([math.sin(nods), math.cos(nods), 0]) * 0.125
    limbs = []
    twist = 0.045 * math.cos(phase) * going
    for side in (-1, 1):
        n, y, pitch = foot(side, t)
        ankle = np.array([(n + 0.3) * TREAD + 0.0, y, side * 0.095])
        socket = hip + np.array([0, -0.02, side * 0.085])
        toe = ankle + np.array([0.17 * math.cos(pitch), -0.035 - 0.17 * math.sin(pitch), side * 0.015])
        # A leg that would have to grow comes up on its toes instead.
        gap = ankle - socket
        if np.linalg.norm(gap) > 0.895:
            ankle = socket + gap / np.linalg.norm(gap) * 0.895
        joint = knee(socket, ankle)
        limbs += [(socket, joint, 0.092, 0.064), (joint, ankle, 0.064, 0.046), (ankle + np.array([-0.035, -0.02, 0]), toe, 0.044, 0.034)]
        shoulder = chest + np.array([twist * side, -0.035 - 0.02 * droop, side * 0.165])
        swing = mix(0.04, 0.0, going) - side * 0.5 * math.cos(phase) * going
        bend = mix(0.18, 0.75, going) + 0.2 * max(0, swing)
        elbow = shoulder + np.array([math.sin(swing), -math.cos(swing), side * 0.10]) * 0.29
        hand = elbow + np.array([math.sin(swing + bend), -math.cos(swing + bend), -side * 0.02]) * 0.27
        limbs += [(shoulder, elbow, 0.062, 0.05), (elbow, hand, 0.05, 0.036), (hand, hand + (hand - elbow) * 0.2, 0.04, 0.03)]
        limbs += [(chest + np.array([0, 0.015, 0]), shoulder, 0.075, 0.068), (shoulder + np.array([0, -0.03, -side * 0.05]), hip + np.array([0, 0.02, side * 0.055]), 0.095, 0.115)]
    limbs += [(chest, hip, 0.12, 0.13), (chest + np.array([0, -0.02, 0]), neck, 0.105, 0.062), (neck, head, 0.062, 0.07), (head + np.array([0.022, -0.035, 0]), head + np.array([-0.012, 0.02, 0]), 0.076, 0.105)]
    return hip, limbs


# ---- the camera

class Camera:
    def __init__(self, eye, target, fov, w, h):
        z = target - eye
        self.eye = eye
        z = z / np.linalg.norm(z)
        x = np.cross(z, [0, 1, 0])
        x = x / np.linalg.norm(x)
        y = np.cross(x, z)
        turn = np.stack([x, -y, z])
        focal = h / 2 / math.tan(math.radians(fov) / 2)
        # In the wide picture the scene keeps to the right, and the dark on the left is for the words.
        lens = np.array([[focal, 0, w * (0.62 if w > h else 0.5)], [0, focal, h / 2], [0, 0, 1]])
        self.m = lens @ np.hstack([turn, (-turn @ eye)[:, None]])
        self.focal, self.z = focal, z

    def __call__(self, p):
        """The place in the picture, and how many pixels a metre takes there."""
        x, y, w = self.m @ np.append(p, 1.0)
        return np.array([x / w, y / w]), self.focal / w

    def depth(self, p):
        return float((np.asarray(p) - self.eye) @ self.z)

    def plane(self, a, b, origin):
        """The matrix that draws in metres on a flat surface of the scene."""
        m = np.stack([self.m[:, a], self.m[:, b], self.m @ np.append(origin, 1.0)], 1)
        # Scaled by a positive number only: the sign says what lies behind the camera.
        return skia.Matrix.MakeAll(*map(float, (m / np.abs(m).max()).ravel()))


def camera(t, w, h):
    wide = w > h
    hip, _ = walker(t)
    # (time, how far up from the hip it looks and how far ahead, yaw, pitch, distance)
    keys = [(0.0, 0.42, 0.55, 47, 2.0, 6.6), (5.6, 0.36, 0.5, 43, 3.0, 5.5), (9.0, 0.25, 0.35, 50, 9.0, 5.7), (12.9, 1.6, 1.5, 58, 13.0, 21.0), (99, 1.6, 1.5, 58, 13.0, 21.0)]
    i = max(k for k, key in enumerate(keys) if key[0] <= t)
    k = 0.5 - 0.5 * math.cos(math.pi * min(1, (t - keys[i][0]) / (keys[i + 1][0] - keys[i][0])))
    up, ahead, yaw, pitch, far = (mix(a, b, k) for a, b in zip(keys[i][1:], keys[i + 1][1:]))
    if wide:
        up, ahead = up * 0.4 - 0.05, ahead * 0.4
    target = hip + np.array([ahead, up, 0])
    # Into the flame: it turns to look at it at once, and then closes in on it at an even pace.
    turns, nears = ramp(t, FLIES, FLIES + 2.0), ramp(t, FLIES, ARRIVES)
    chosen = place(CHOSEN) + np.array([0, 0.13, 0])
    chosen = chosen + np.array([0.1, 0.0 if not wide else 0.06, 0]) * ramp(t, *PARTS)
    target = mix(target, chosen, turns)
    yaw, pitch = mix(yaw, 14 + 8 * ramp(t, *PARTS), nears), mix(pitch, 9 + 3 * ramp(t, *PARTS), nears)
    far = math.exp(mix(math.log(far), math.log(1.55 + 0.75 * ramp(t, *PARTS)), nears))
    a, b = math.radians(yaw), math.radians(pitch)
    eye = target + far * np.array([-math.cos(a) * math.cos(b), math.sin(b), math.sin(a) * math.cos(b)])
    return Camera(eye, target, 36, w, h)


def place(n):
    """Where the flame of a stair stands: on the side of the foot that lit it."""
    return np.array([(n + 0.56) * TREAD, n * RISE, FLAME_OUT if n % 2 else -FLAME_OUT])


def burning(n, t):
    """How large the flame of a stair is, and how bright, from the moment a foot comes down."""
    age = t - STEPS[n - 1] - 0.02
    if age <= 0:
        return 0.0, 0.0
    size = 1 - math.exp(-7 * age) * math.cos(11 * age)
    flicker = 1 + 0.05 * math.sin(t * 9.1 + n * 2.4) + 0.04 * math.sin(t * 14.7 + n * 1.3)
    return max(size, 0), min(1, age * 9) * (1 + 0.9 * math.exp(-3.2 * age)) * flicker


# ---- the picture

class Film:
    def __init__(self, pictures, w, h):
        self.dir, self.w, self.h, self.wide = pictures, w, h, w > h
        self.k = min(w, h) / 1080
        self.fonts = {name: skia.Typeface.MakeFromFile(str(ROOT / f"app/src/main/res/font/nunito_{name}.ttf")) for name in ("extrabold", "semibold")}
        info = skia.ImageInfo.Make(w, h, skia.ColorType.kRGBA_F16_ColorType, skia.AlphaType.kPremul_AlphaType)
        self.surface, self.world = skia.Surface.MakeRaster(info), skia.Surface.MakeRaster(info)

    def fog(self, cam, p):
        return math.exp(-max(cam.depth(p) - 4, 0) / 15)

    def face(self, canvas, matrix, rect, base, lights):
        """One flat side of a stair, in its own metres, with the pools of light that fall on it."""
        canvas.save()
        canvas.concat(matrix)
        canvas.drawRect(rect, skia.Paint(Color4f=colour(base), AntiAlias=True))
        for centre, height, strength in lights:
            if strength > 0.01:
                stops = [(p, a * strength) for p, a in POOL]
                canvas.drawRect(rect, radial(centre, height * 5, FIRELIGHT, stops, plus=True))
        canvas.restore()

    def stair(self, canvas, cam, n, t):
        x, y = n * TREAD, n * RISE
        clear = self.fog(cam, (x, y, 0))
        if cam.depth((x + TREAD, y, 0)) < 0.25 or clear < 0.02:
            return
        shade = lambda rgb: tuple(mix(g, c, clear) for g, c in zip(GROUND, rgb))
        near = [(m, place(m), burning(m, t)[1]) for m in range(max(1, n - 3), min(len(STEPS), n + 4) + 1)]
        # The others stand back while he has the stage.
        stage = 0.45 * ramp(t, FLIES + 1.5, ARRIVES) * (1 - 0.6 * ramp(t, *PARTS))
        near = [(m, p, b * (1 if m == CHOSEN else 1 - stage)) for m, p, b in near if b > 0]
        # The side of the staircase, which the light only grazes.
        side = [((p[0], p[1] + 0.05), 0.2, 0.16 * b * clear) for m, p, b in near if p[2] > 0 and m >= n]
        canvas.save()
        self.face(canvas, cam.plane(0, 1, (0, 0, HALF)), skia.Rect.MakeLTRB(x, max(y - 1.6, 0) if n < 8 else y - 1.6, x + TREAD + 0.004, y), shade((10, 19, 24)), side)
        canvas.restore()
        over = [((p[0], p[2]), 0.15 + (m - n) * RISE, (1.0, 0.34, 0.13, 0.05, 0.02)[m - n] * b * clear) for m, p, b in near if m >= n]
        self.face(canvas, cam.plane(0, 2, (0, y, 0)), skia.Rect.MakeLTRB(x, -HALF, x + TREAD, HALF), shade((31, 48, 58)), over)
        front = [((p[2], p[1] + 0.14), (0.17, 0.5, 0.85)[n - m - 1], (0.85, 0.24, 0.07)[n - m - 1] * b * clear) for m, p, b in near if m < n]
        self.face(canvas, cam.plane(2, 1, (x, 0, 0)), skia.Rect.MakeLTRB(-HALF, y - RISE, HALF, y), shade((18, 31, 39)), front)
        # The edge catches what light there is.
        canvas.save()
        canvas.concat(cam.plane(2, 1, (x, 0, 0)))
        canvas.drawRect(skia.Rect.MakeLTRB(-HALF, y - 0.012, HALF, y), skia.Paint(Color4f=colour(shade((52, 74, 86))), AntiAlias=True))
        canvas.restore()

    def flame(self, canvas, cam, n, t, alpha=1.0, blur=0.0):
        size, bright = burning(n, t)
        if size <= 0 or cam.depth(place(n)) < 0.5:
            return
        at, unit = cam(place(n))
        tall = FLAME_TALL * size * unit * (1 + 0.04 * math.sin(t * 7.3 + n))
        clear = self.fog(cam, place(n)) ** 0.5
        lean = 0.07 * math.sin(t * 5.1 + n * 1.7) + 0.04 * math.sin(t * 11.3 + n)
        layer = skia.Paint(Alphaf=min(1, alpha * clear))
        if blur > 0.3:
            layer.setImageFilter(skia.ImageFilters.Blur(blur, blur))
        canvas.saveLayer(None, layer)
        for (scale, drop), rgb in zip(((1, 0), (0.76, 0.0), (0.52, 0.0), (0.28, -0.03)), FLAME):
            s, foot_y = tall * scale, at[1] + tall * (drop - 0.02 * (1 - scale))
            wide, tip = s * 0.36, at[0] + s * lean * 1.6
            path = skia.Path()
            path.moveTo(at[0], foot_y)
            path.cubicTo(at[0] - wide * 1.25, foot_y, at[0] - wide * 1.25, foot_y - s * 0.46, at[0] - wide * 0.55 + (tip - at[0]) * 0.3, foot_y - s * 0.66)
            path.quadTo(at[0] - wide * 0.1 + (tip - at[0]) * 0.5, foot_y - s * 0.82, tip, foot_y - s)
            path.quadTo(at[0] + wide * 0.35 + (tip - at[0]) * 0.6, foot_y - s * 0.78, at[0] + wide * 0.78 + (tip - at[0]) * 0.2, foot_y - s * 0.55)
            path.cubicTo(at[0] + wide * 1.3, foot_y - s * 0.3, at[0] + wide * 1.05, foot_y, at[0], foot_y)
            canvas.drawPath(path, paint(rgb))
        canvas.restore()
        # A few sparks as it catches.
        age = t - STEPS[n - 1]
        if age < 0.9:
            chance = random.Random(n)
            for _ in range(7):
                angle, speed = chance.uniform(-1.0, 1.0), chance.uniform(0.35, 0.9)
                rise = speed * age * 0.75 - 0.25 * age * age
                p = place(n) + np.array([0, 0.12 + rise, math.sin(angle) * speed * age * 0.5])
                spark, u = cam(p)
                canvas.drawCircle(*map(float, spark), 0.011 * u * (1 - age / 0.9), paint(FLAME[2], 1 - age / 0.9))

    def halo(self, canvas, cam, n, t, strength):
        _, bright = burning(n, t)
        middle = place(n) + np.array([0, 0.14, 0])
        if bright <= 0 or cam.depth(middle) < 0.5:
            return
        at, unit = cam(middle)
        reach = 0.75 * unit
        stops = [(p, a * 0.36 * bright * strength * self.fog(cam, middle) ** 0.7) for p, a in HALO]
        canvas.drawCircle(*map(float, at), reach, radial(at, reach, FIRELIGHT, stops, plus=True))

    def person(self, canvas, cam, t):
        hip, limbs = walker(t)
        shapes = []
        for a, b, ra, rb in limbs:
            (pa, ua), (pb, ub) = cam(a), cam(b)
            ra, rb = ra * ua, rb * ub
            d = pb - pa
            far = np.linalg.norm(d)
            for middle, r in ((pa, ra), (pb, rb)):
                shapes.append(skia.Path().addCircle(*map(float, middle), r))
            if far > abs(ra - rb) + 1e-3:
                along = d / far
                across = np.array([-along[1], along[0]])
                sine = (ra - rb) / far
                cosine = math.sqrt(1 - sine * sine)
                left, right = along * sine + across * cosine, along * sine - across * cosine
                shapes.append(skia.Path().addPoly([skia.Point(*map(float, p)) for p in (pa + left * ra, pb + left * rb, pb + right * rb, pa + right * ra)], True))
        at, unit = cam(hip)
        # Which way the light comes from, and how much of it there is.
        pull, warm = np.zeros(2), 0.0
        for n in range(1, len(STEPS) + 1):
            bright = burning(n, t)[1]
            if bright > 0:
                lamp = place(n) + np.array([0, 0.15, 0])
                force = bright / (0.35 + np.sum((lamp - hip) ** 2))
                pull += (cam(lamp)[0] - at) / unit * force
                warm += force
        warm = min(1, warm * 0.8)
        cold = np.array([0.55, -0.85])
        way = pull / (np.linalg.norm(pull) + 1e-6) if warm > 0 else cold
        for direction, rgb, strength in ((cold, (92, 126, 146), 1.0), (way, (255, 146, 62), warm)):
            canvas.saveLayer(None, skia.Paint(Alphaf=min(1.0, float(strength))))
            edge = paint(rgb)
            for shape in shapes:
                canvas.drawPath(shape, edge)
            shift = -direction * 0.017 * unit * (1 if rgb[0] < 200 else 1.5)
            dark = paint((7, 13, 17))
            dark.setBlendMode(skia.BlendMode.kSrcATop if rgb[0] < 200 else skia.BlendMode.kDstOut)
            dark.setMaskFilter(skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle, max(0.004 * unit, 0.4)))
            canvas.translate(*map(float, shift))
            for shape in shapes:
                canvas.drawPath(shape, dark)
            canvas.restore()

    @lru_cache(maxsize=4)
    def picture(self, frame):
        last = len(list((self.dir / "waking").glob("*.png"))) - 1
        return skia.Image.open(str(self.dir / "waking" / f"{min(max(frame, 0), last):04d}.png"))

    def mo(self, canvas, cam, t, alpha, blur):
        picture = self.picture(round((t - WAKES) * FPS))
        at, unit = cam(place(CHOSEN))
        # His box is 320 by 432 with a margin of 160, 110 and 90 round it; his feet are at 426 and his body is 343 tall.
        per = FLAME_TALL * 1.12 * unit / 343
        left, top = at[0] - (160 + 160) * per, at[1] - (110 + 424) * per
        layer = skia.Paint(Alphaf=alpha)
        if blur > 0.3:
            layer.setImageFilter(skia.ImageFilters.Blur(blur, blur))
        canvas.drawImageRect(picture, skia.Rect.MakeXYWH(float(left), float(top), 640 * per, 632 * per), skia.SamplingOptions(skia.FilterMode.kLinear, skia.MipmapMode.kLinear), layer)

    def words(self, canvas, t):
        for text, starts, ends, size, where in WORDS:
            alpha = ramp(t, starts, starts + 0.5) * (1 - ramp(t, ends - 0.4, ends))
            if alpha <= 0:
                continue
            font = skia.Font(self.fonts["extrabold" if size > 60 else "semibold"], size * self.k * (0.86 if self.wide else 1))
            font.setSubpixel(True)
            y = where[1 if self.wide else 0] * self.h + 14 * self.k * (1 - ramp(t, starts, starts + 0.6))
            lines = text.split("\n")
            for i, line in enumerate(lines):
                canvas.drawString(line, (130 * self.k if self.wide else (self.w - font.measureText(line)) / 2), y + i * font.getSize() * 1.25, font, paint(ON_SURFACE, alpha))

    def frame(self, t):
        w, h = self.w, self.h
        cam = camera(t, w, h)
        hip, _ = walker(t)
        c = self.world.getCanvas()
        c.clear(colour(GROUND))
        # Cold light from somewhere up there, which the walker stands out against.
        up, unit = cam(hip + np.array([2.2, 1.3, -0.5]))
        night = (1 - 0.5 * ramp(t, FLIES, ARRIVES))
        reach = float(max(2.9 * unit, 0.42 * h))
        c.drawPaint(radial(up, reach, (74, 108, 128), [(p, a * 0.62 * night) for p, a in HALO]))
        # The floor before the first stair.
        if cam.depth((0, 0, 0)) > 0.3 and t < FLIES + 2:
            c.save()
            c.concat(cam.plane(0, 2, (0, 0, 0)))
            floor = skia.Rect.MakeLTRB(-2.4, -2.6, TREAD, 2.6)
            c.drawRect(floor, radial((0.3, 0.0), 2.4, (40, 60, 72), [(p, a * 0.9) for p, a in HALO]))
            for m in (1, 2):
                b = burning(m, t)[1]
                p = place(m)
                c.drawRect(floor, radial((p[0], p[2]), 1.4 + m * 0.4, FIRELIGHT, [(q, a * 0.3 * b / m) for q, a in POOL], plus=True))
            c.restore()
        stands = max(int(climbed(t)) - 1, 0)
        top = min(130, int((cam.eye[0]) / TREAD) + 125)
        flying = ramp(t, FLIES, ARRIVES)
        for n in range(top, 0, -1):
            self.stair(c, cam, n, t)
            if n <= len(STEPS) and n != CHOSEN:
                self.flame(c, cam, n, t)
            if n == max(stands, 1):
                self.person(c, cam, t)
        for n in range(1, len(STEPS) + 1):
            self.halo(c, cam, n, t, 1.0)

        out = self.surface.getCanvas()
        world = self.world.makeImageSnapshot()
        soft = self.k * (15 * ramp(t, FLIES + 1.2, ARRIVES) - 9 * ramp(t, *PARTS))
        out.clear(colour(GROUND))
        if soft > 0.3:
            out.drawImage(world, 0, 0, skia.SamplingOptions(), skia.Paint(ImageFilter=skia.ImageFilters.Blur(soft, soft, skia.TileMode.kClamp)))
            # His own stair stays sharp under him.
            x, y = CHOSEN * TREAD, CHOSEN * RISE
            band = skia.Path()
            band.addPoly([skia.Point(*map(float, cam(p)[0])) for p in ((x, y - RISE * 0.5, -HALF), (x + TREAD * 0.9, y + 0.0, -HALF), (x + TREAD * 0.9, y + 0.0, HALF), (x, y - RISE * 0.5, HALF))], True)
            out.saveLayer(None, None)
            out.drawPath(band, skia.Paint(MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle, 26 * self.k), AntiAlias=True))
            out.drawImage(world, 0, 0, skia.SamplingOptions(), skia.Paint(BlendMode=skia.BlendMode.kSrcIn))
            out.restore()
        else:
            out.drawImage(world, 0, 0)
        # The chosen flame goes out of focus on the way, and what comes back into focus has a face.
        blur = 30 * self.k * ramp(t, FLIES + 1.3, FLIES + 2.2) * (1 - ramp(t, ARRIVES - 0.75, ARRIVES + 0.15))
        him = ramp(t, FLIES + 2.0, FLIES + 2.55)
        if him < 1:
            self.flame(out, cam, CHOSEN, t, alpha=1 - him**3, blur=blur)
        if him > 0:
            self.mo(out, cam, t, him, blur)
        self.words(out, t)
        picture = np.empty((h, w, 4), np.float16)
        self.surface.readPixels(skia.ImageInfo.Make(w, h, skia.ColorType.kRGBA_F16_ColorType, skia.AlphaType.kPremul_AlphaType), picture, w * 8, 0, 0)
        # A little grain keeps the dark gradients from showing steps.
        grain = np.random.default_rng(int(t * 1000)).random((h, w, 1), np.float32)
        return np.clip(picture[..., :3].astype(np.float32) * 255 + grain * 1.6 - 0.3, 0, 255).astype(np.uint8)


def begin(*args):
    global film
    film = Film(*args)


def drawn(index):
    return film.frame(index / FPS).tobytes()


def still(job):
    t, path = job
    skia.Image.fromarray(np.dstack([film.frame(t), np.full((film.h, film.w, 1), 255, np.uint8)]), skia.ColorType.kRGBA_8888_ColorType).save(str(path))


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
    args.out.mkdir(parents=True, exist_ok=True)
    for shape in [args.only] if args.only else ["upright", "wide"]:
        w, h = (int(side * args.size) // 2 * 2 for side in ((1920, 1080) if shape == "wide" else (1080, 1920)))
        with Pool(args.jobs, begin, (args.pictures, w, h)) as pool:
            if args.at:
                pool.map(still, [(t, args.out / f"{args.name}-{shape}-{t:05.2f}.png") for t in args.at], chunksize=1)
                continue
            encoder = subprocess.Popen(
                [imageio_ffmpeg.get_ffmpeg_exe(), "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{w}x{h}", "-r", str(FPS), "-i", "-",
                 "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-preset", "slow", "-crf", "18", "-pix_fmt", "yuv420p",
                 "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", str(args.out / f"{args.name}-{shape}.mp4")],
                stdin=subprocess.PIPE,
            )
            for frame in pool.imap(drawn, range(int(LENGTH * FPS)), chunksize=4):
                encoder.stdin.write(frame)
            encoder.stdin.close()
            if encoder.wait():
                raise SystemExit("ffmpeg failed")
            print(args.out / f"{args.name}-{shape}.mp4")


if __name__ == "__main__":
    main()

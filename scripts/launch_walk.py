"""A seated pause, a rise and a climb. Centimetres, positive down and to the right.

Stair proportions, weight transfer and stance timing informed by Grimmer et al.,
Darmstadt stair ambulation dataset (2023), doi:10.48328/tudatalib-1182 (CC BY 4.0).
The animation uses original poses and curves, with the feet locked to the set.
"""

from bisect import bisect_right
from dataclasses import dataclass
from math import cos, floor, hypot, pi, sin, sqrt

import numpy as np
import skia

TREAD, RISE = 29, 17
# Two contacts on the floor, then the cadence settles to just under two steps a second.
STAND = 3.32
FIRST = 4.01
LANDINGS = (4.72, 5.47, 6.14, 6.75, 7.34, 7.92, 8.48, 9.03, 9.57, 10.1, 10.62, 11.13, 11.63, 12.13, 12.63, 13.13)
CONTACTS = (STAND, FIRST, *LANDINGS)


def tread_bounds(n):
    x, y = n * TREAD, -n * RISE
    return skia.Rect.MakeLTRB(x - 7.6 if n else -500, y, x + 19.5, y + 1.94)


def smooth(t, start=0, end=1):
    u = min(1.0, max(0.0, (t - start) / (end - start)))
    return u * u * (3 - 2 * u)


def mix(a, b, ratio):
    return a + (b - a) * ratio


def curve(t, *keys):
    """Cubic interpolation through (time, value) poses with a flat tangent at each reversal."""
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]

    def tangent(i):
        if i == 0 or i == len(keys) - 1:
            return 0
        a, b, c = keys[i - 1 : i + 2]
        before = (b[1] - a[1]) / (b[0] - a[0])
        after = (c[1] - b[1]) / (c[0] - b[0])
        return 2 * before * after / (before + after) if before * after > 0 else 0

    i = bisect_right(keys, (t, float("inf"))) - 1
    (start, a), (end, b) = keys[i : i + 2]
    u = (t - start) / (end - start)
    return mix(a, b, smooth(u)) + (end - start) * u * (1 - u) * ((1 - u) * tangent(i) - u * tangent(i + 1))


def progress(t):
    """The last level step is zero. Positive integers are stair contacts."""
    return curve(t, *POSITIONS)


POSITIONS = tuple((time, i - 2) for i, time in enumerate(CONTACTS))


def point(x, y):
    return np.array([x, y], float)


def turn(offset, angle):
    x, y = offset
    return point(cos(angle) * x - sin(angle) * y, sin(angle) * x + cos(angle) * y)


@dataclass(frozen=True)
class Boot:
    ankle: np.ndarray
    angle: float


def grounded(x, y, angle, clearance=0):
    # The curved sole rolls onto the toe, then pitches forward in the air.
    bottom = max(placed(path, (0, 0), angle).computeTightBounds().bottom() for path in (SOLE, SHOE))
    return Boot(point(x + 14 * (1 - cos(angle)) + 6 * sin(angle), y - bottom - clearance), angle)


def floor_step(k, start, end, lift, pitch):
    angle = curve(k, (0, pitch), (0.27, 0.42), (0.51, 0.46), (0.84, -0.13), (1, 0))
    x = mix(start, end, smooth(k, 0.22, 0.96))
    gap = curve(k, (0.2, 0), (0.50, lift), (0.74, 3.8), (1, 0))
    return grounded(x, 0, angle, gap)


def boot(near, u, t):
    n = floor(u)
    k = u - n
    if n < -1:
        if t < STAND:
            start = -80 if near else -73
            plant = -101 if near else -91
            pull = smooth(t, 1.69 if near else 1.46, 2.26 if near else 2.10)
            return grounded(mix(start, plant, pull), 0, 0.08 * sin(pi * pull), 2.3 * sin(pi * pull))
        return floor_step(k, -101, -52, 5.6, 0) if near else grounded(-91, 0, 0.16 * smooth(k, 0.78, 1))
    if n == -1:
        return grounded(-52, 0, 0.21 * smooth(k, 0.74, 1)) if near else floor_step(k, -91, 0, 6.8, 0.16)
    if n % 2 == int(near):
        # The lead shoe takes the weight while the other toe is still planted.
        pitch = 0.026 * smooth(k, 0.90, 1)
        return grounded(n * TREAD, -n * RISE, pitch)
    if n == 0:
        pitch = curve(k, (0, 0.21), (0.25, 0.68), (0.48, 0.60), (0.82, 0.10), (1, 0))
        return grounded(
            mix(-52, TREAD, smooth(k, 0.23, 0.98)),
            0,
            pitch,
            curve(k, (0.2, 0), (0.5, 11), (0.72, 22.4), (0.84, 22), (1, RISE)),
        )
    # About 62% of a stride is spent in stance. At toe-off the other leg is already lifting the body.
    pitch = curve(
        k, (0, 0.026), (0.10, 0.169), (0.20, 0.44), (0.34, 0.68), (0.46, 0.74), (0.61, 0.55), (0.8, 0.14), (1, 0)
    )
    swing = curve(k, (0.25, 0), (0.46, 0.024), (0.59, 0.214), (0.72, 0.55), (0.88, 0.90), (1, 1))
    gap = curve(
        k,
        (0.206, 0),
        (0.27, 2.4),
        (0.34, 9.3),
        (0.48, 24.5),
        (0.59, 34.4),
        (0.69, 39.2),
        (0.76, 39.7),
        (0.88, 37.1),
        (1, 2 * RISE),
    )
    return grounded((n - 1 + 2 * swing) * TREAD, -(n - 1) * RISE, pitch, gap)


def knee(hip, ankle):
    delta = ankle - hip
    length = hypot(*delta)
    # Both bones measure 45 cm. Of the two intersections, only the forward one is a knee.
    bend = sqrt(45**2 - (length / 2) ** 2)
    return (hip + ankle) / 2 + bend * point(delta[1], -delta[0]) / length


def check_stride(until, fps):
    """A shoe can catch a stair between frames even when both endpoint poses are valid."""
    for t in np.arange(0, until, 1 / (4 * fps)):
        u = progress(t)
        for near in (False, True):
            shoe = boot(near, u, t)
            for path in (SHOE, SOLE):
                shape = placed(path, shoe.ankle, shoe.angle)
                for n in range(max(0, floor(u) - 1), max(1, floor(u) + 2)):
                    step = tread_bounds(n)
                    step.fTop += 0.01
                    if not skia.Rect.Intersects(shape.getBounds(), step):
                        continue
                    if not skia.Op(shape, skia.Path.Rect(step), skia.PathOp.kIntersect_PathOp).isEmpty():
                        raise ValueError(f"Shoe crosses step {n} at {t:.3f}s")


def horizontal(u):
    if u >= 1:
        return TREAD * u - 15 + 2.6 * sin(pi * (u - floor(u))) ** 2
    return curve(u, (-2, -95), (-1, -74), (0, -25), (1, 14), (2, 43))


def pelvis(t, u):
    if t < STAND:
        x = curve(t, (0, -148), (0.85, -149), (1.4, -147), (2.22, -134), (2.53, -126), (2.93, -103), (STAND, -95))
        height = curve(t, (0, 49), (0.9, 48), (1.71, 49), (2.43, 50), (2.75, 65), (3.1, 90.2), (STAND, 95.8))
        return point(x, -height)
    if u < 1:
        height = curve(
            u, (-2, 95.8), (-1.6, 95.2), (-1, 93), (-0.49, 96), (0, 92.4), (0.4, 94.7), (0.84, 95.5), (1, 95.3)
        )
    else:
        n = floor(u)
        # Drive up on the weighted leg and coast over it while the swinging foot finds the next step.
        rise = curve(
            u - n, (0, 0), (0.10, 2.1), (0.20, 5.7), (0.30, 9.7), (0.50, 15.2), (0.70, 17.5), (0.82, 17.65), (1, 17)
        )
        height = 78.3 + n * RISE + rise
    return point(horizontal(u), -height)


def hip_joint(hip, u, near):
    return hip + point((1 if near else -1) * 2.0 * cos(pi * u) * smooth(u, 0, 1), 0)


def outline(origin, *curves):
    shape = skia.Path().moveTo(*origin)
    for curve in curves:
        {2: shape.lineTo, 4: shape.quadTo, 6: shape.cubicTo}[len(curve)](*curve)
    return shape.close()


def placed(path, at, angle=0, length=1):
    result = skia.Path()
    path.transform(
        skia.Matrix.MakeAll(cos(angle), -sin(angle) * length, at[0], sin(angle), cos(angle) * length, at[1], 0, 0, 1),
        result,
    )
    return result


def fitted(path, start, end, size):
    dx, dy = end - start
    return placed(path, start, np.arctan2(-dx, dy), hypot(dx, dy) / size)


# Silhouette pieces. Their hems overlap at the joints even with a fully bent knee.
THIGH = outline(
    (-11, -2),
    (-10, -13, 9, -13, 11, -2),
    (13, 13, 9, 29, 7.4, 45),
    (7, 54, -6.5, 54, -7.3, 45),
    (-8.1, 34, -13, 9, -11, -2),
)
SHIN = outline(
    (-7.2, 0),
    (-6.6, -9.5, 6.5, -9.5, 7.2, 0),
    (7.4, 12, 5.6, 32, 4.5, 42),
    (3.4, 47, -3.4, 47, -4.6, 42),
    (-7.3, 32, -10.3, 16, -7.2, 0),
)
SHOE = outline(
    (-6.8, 4.9),
    (-7, 1, -6, -5, -4.4, -5.3),
    (-1, -3, 2, -3.2, 4.7, -5.8),
    (8, -4, 10.4, 0.2, 16.8, 1.4),
    (21, 2.3, 20.6, 6.8, 15, 7),
    (-5.8, 7),
    (-7.2, 6.4, -6.8, 4.9),
)
SOLE = outline(
    (-6.9, 4.5), (1.8, 4.1, 12.5, 6.1, 19.5, 3.2), (20.2, 6.1, 17.7, 7, 14, 7), (-5.9, 7), (-7.2, 6.4, -6.9, 4.5)
)
JACKET = outline(
    (-14.4, 1.5),
    (-15.4, -6.4),
    (-11.6, -13, -20.6, -36, -10.5, -50.2),
    (-7.5, -55.9, 7.7, -58.6, 13.8, -46.6),
    (19.1, -35.2, 13.8, -21.2, 15.1, -11.2),
    (16.1, -9.8, 16.1, -6.1, 14.2, -5.6),
    (14.2, 0.3),
    (3.6, 3.1, -8.7, 3.8, -14.4, 1.5),
)
UPPER_ARM = outline(
    (-8, 1),
    (-8.6, -9.5, 6.5, -10.3, 7.7, -0.5),
    (9.1, 10, 7, 22.1, 6, 29),
    (5.5, 36.6, -5.4, 36.6, -6, 29),
    (-7.2, 19, -9, 12, -8, 1),
)
SLEEVE = outline(
    (-6, 0),
    (-5.7, -7.6, 5.4, -7.8, 6, 0),
    (6.6, 8, 6.1, 19, 4, 25.4),
    (3.8, 28.6),
    (-3.9, 28.6),
    (-4.2, 25.4),
    (-6.9, 21, -7.3, 5, -6, 0),
)
HAND = outline(
    (-3, -1),
    (2.7, -1),
    (3, 0.6, 5.4, 4, 4.1, 6.2),
    (3.6, 7.1, 2.6, 5, 2, 4.8),
    (2.7, 12, 0.3, 12.6, -2.5, 9.4),
    (-4.8, 6.3, -3.4, 2.4, -3, -1),
)
NECK = outline((-5.7, -54), (-4.2, -66), (5.7, -68), (7, -47), (-6, -47))
# The face in profile stays readable with the head bowed. The two cowlicks catch the sky light.
HEAD = outline(
    (-5.9, 8),
    (-9.1, 2.2, -12.9, -0.4, -11.6, -6.7),
    (-13.3, -6.5, -14.6, -5.8),
    (-14.4, -8.7, -11, -12.2, -7.7, -12.6),
    (-10.5, -14.4, -10.3, -16.3),
    (-7, -14, -4.4, -16.4, 0.6, -15.6),
    (6.6, -14.8, 13, -14.3, 13, -18.1),
    (16, -15, 13.3, -11.5, 11.6, -10.8),
    (14.2, -10.6, 14.9, -12.0),
    (14.9, -8.7, 12.7, -7.8, 11, -7.5),
    (10.6, -5.2, 11.6, -3.4, 10.9, -2),
    (10.5, 0, 13.7, 2.5, 13.5, 3.2),
    (13.5, 4, 11.4, 4.2, 11.3, 4.7),
    (11.4, 6.1),
    (10.5, 6.5),
    (11.0, 7.5),
    (10, 8.1, 10.5, 11.4, 8.1, 11.6),
    (1, 11.6, -1.6, 8.4, -5.9, 8),
)
HOOD = outline(
    (8.6, -51.6),
    (11.6, -57.7, 2.2, -60.4, -8.3, -61.7),
    (-16.4, -63.8, -21, -60.7, -21, -55),
    (-21, -48, -22.5, -45.4, -20.2, -42),
    (-18, -38, -15.1, -39.5, -12, -43.9),
    (-6.7, -50.1, 4.1, -47, 8.6, -51.6),
)
COLLAR = outline(
    (10.8, -54.7),
    (12.7, -49.7, 6.5, -46.4, -2.4, -49.7),
    (-9, -52.1, -16, -50.3, -18.1, -47),
    (-16.4, -51.4, -10, -55, -3.1, -54.1),
    (2, -53.6, 7.4, -53, 10.8, -54.7),
)


def arm_pose(shoulder, joint, t, u, side):
    # The hands brace against the knees during seat-off, then hang loose into the walk.
    walk = smooth(u, -2, -0.97)
    opposite = side * cos(pi * (u - 0.09))
    swing = -0.17 + walk * (0.37 * opposite - 0.08)
    bend = 0.26 + walk * (0.27 + 0.12 * opposite + 0.08 * sin(pi * u) * side)
    elbow = shoulder + turn((0, 29), -swing)
    wrist = elbow + turn((0, 28), -swing - bend)
    push = 1 - smooth(t, 2.77, 3.32)
    if push > 0:
        aim = joint + point(-12 + 2 * side, -9)
        dx, dy = aim - shoulder
        length = hypot(dx, dy)
        arm = min(56.7, length)
        reach = point(dx, dy) / length
        along = (arm**2 + 29**2 - 28**2) / (2 * arm)
        brace = shoulder + along * reach + sqrt(29**2 - along**2) * point(-reach[1], reach[0])
        elbow = mix(elbow, brace, push)
        wrist = mix(wrist, shoulder + arm * reach, push)
    hand = mix(-swing - bend + 0.08, -1.19, push)
    return elbow, wrist, hand


def figure(t, look_up=0, *, phone=None):
    """The shoulder leads the rise. The hips follow only after the feet come back under the body."""
    u = progress(t)
    hip = pelvis(t, u)
    walk = smooth(u, -2, -1)
    climb = smooth(u, -0.6, 1)
    yaw = cos(pi * u) * walk
    lean = curve(
        t,
        (0, -0.19),
        (0.87, -0.235),
        (1.6, -0.10),
        (2.14, 0.42),
        (2.58, 0.83),
        (2.93, 0.58),
        (3.36, 0.038),
        (3.8, 0.13),
    )
    lean += climb * 0.095 + 0.034 * walk * sin(2 * pi * u + 0.2)
    chin = curve(
        t,
        (0, 0.27),
        (0.88, 0.36),
        (1.51, -0.03),
        (2.02, 0.15),
        (2.46, 0.46),
        (3.20, 0.05),
        (3.50, -0.08),
        (4.5, 0.15),
        (5.5, 0.09),
        (7.7, -0.063),
    )
    chin += 0.026 * walk * sin(2 * pi * u - 0.35) - 0.44 * look_up
    if phone is not None:
        chin += 0.25 - 0.055 * phone
    head = hip + turn((3.2 + 5.0 * (1 - smooth(t, 0.94, 1.58)), -66.5), lean)
    yield from dressed(t, u, hip, head, chin, lean, yaw, lambda near: boot(near, u, t), phone)


def dressed(t, u, hip, head, chin, lean, yaw, shoes, phone=None):
    """Keep the same proportions and clothing through the room, stairs and street."""
    for near in (False, True):
        side = 1 if near else -1
        left = hip_joint(hip, u, near)
        shoe = shoes(near)
        joint = knee(left, shoe.ankle)
        role = "ink" if near else "far"
        yield fitted(SHIN, joint, shoe.ankle, 45), role
        yield fitted(THIGH, left, joint, 45), role
        yield placed(SHOE, shoe.ankle, shoe.angle), role
        yield placed(SOLE, shoe.ankle, shoe.angle), "sole"
        if near:
            yield placed(NECK, hip, lean), "ink"
            yield placed(HEAD, head, chin), "ink"
            yield placed(JACKET, hip, lean), "cloth"
            yield placed(HOOD, hip, lean), "ink"
            yield placed(COLLAR, hip, lean), "collar"
        shoulder = hip + turn((-2 + side * 2.7 * yaw, -44.4), lean)
        elbow, wrist, hand = arm_pose(shoulder, joint, t, u, side)
        if near and phone is not None:
            elbow = shoulder + turn((0, 29), -0.24 - 0.10 * phone)
            wrist = elbow + turn((0, 28), -2.04 - 0.13 * phone)
            hand = -2.21 - 0.09 * phone
            palm = wrist + turn((0, 8), hand)
            angle = 0.42 - 0.14 * phone
            device = skia.Path.RRect(skia.RRect.MakeRectXY(skia.Rect.MakeXYWH(-1.65, -12, 3.3, 17), 1.1, 1.1))
            yield placed(device, palm, angle), "ink"
            yield placed(outline((-1.7, -11), (-0.85, -11), (-0.85, 3), (-1.7, 3)), palm, angle), "screen"
        yield placed(HAND, wrist, hand), role
        yield fitted(UPPER_ARM, shoulder, elbow, 29), role
        yield fitted(SLEEVE, elbow, wrist, 28), role


# The following evening, on level pavement. Stride phase is in steps, with alternating contacts.
PACE = 0.556
STEP = 58.0


def pavement_boot(u, near):
    n = floor(u)
    plant = n if n % 2 == int(near) else n - 1
    k = u - plant
    pitch = curve(
        k, (0, -0.22), (0.25, 0), (0.75, 0), (1.0, 0.36),
        (1.21, 0.84), (1.31, 0.93), (1.61, 0.02), (1.80, -0.29), (2, -0.22),
    )
    gap = curve(k, (1.19, 0), (1.36, 6), (1.54, 7.3), (1.76, 4.5), (1.93, 1.8), (2, 0))
    swing = curve(k, (1.19, 0), (1.36, 0.091), (1.54, 0.398), (1.77, 0.852), (1.95, 0.993), (2, 1))
    return grounded((plant + 2 * swing) * STEP, 0, pitch, gap)


def pavement_pose(t):
    u = t / PACE
    n = floor(u)
    k = u - n
    height = curve(k, (0, 89), (0.11, 88.6), (0.47, 94.2), (0.64, 94.9), (0.91, 89.3), (1, 89))
    hip = point((u - 0.48) * STEP, -height)
    lean = 0.078 + 0.017 * sin(2 * pi * u)
    head = hip + turn((3.2, -66.5), lean)
    chin = -0.10 + 0.035 * sin(2 * pi * u - 0.35)
    shoes = [pavement_boot(u, near) for near in (False, True)]
    parts = dressed(STAND + t, u, hip, head, chin, lean, cos(pi * u), lambda near: shoes[near])
    return hip, list(parts), shoes

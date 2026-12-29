"""The climber in profile. Coordinates are centimetres, positive down and to the right."""

from bisect import bisect_right
from dataclasses import dataclass
from math import cos, hypot, pi, sin, sqrt

import numpy as np
import skia

TREAD, RISE = 42, 23
# Weight transfer, in seconds. The accents in the drawing and the camera share this clock.
LANDINGS = (2.43, 3.32, 4.12, 4.82, 5.44, 5.99, 6.50, 6.97, 7.42, 7.86, 8.29, 8.72, 9.15, 9.58, 10.01)


def tread_bounds(n):
    x, y = n * TREAD + 4, -n * RISE
    return skia.Rect.MakeLTRB(x - (43 if n == 0 else 18.5), y, x + 19.5, y + 2.75)


def smooth(t, start=0, end=1):
    u = min(1.0, max(0.0, (t - start) / (end - start)))
    return u * u * (3 - 2 * u)


def mix(a, b, ratio):
    return a + (b - a) * ratio


def progress(t):
    """Continuous stair count. Match the speed on either side of each landing."""
    if t <= LANDINGS[0]:
        return 0.0
    if t >= LANDINGS[-1]:
        return len(LANDINGS) - 1
    i = bisect_right(LANDINGS, t) - 1
    span = LANDINGS[i + 1] - LANDINGS[i]
    u = (t - LANDINGS[i]) / span
    v0 = 0 if i == 0 else 2 * span / (LANDINGS[i + 1] - LANDINGS[i - 1])
    v1 = 1 if i + 2 == len(LANDINGS) else 2 * span / (LANDINGS[i + 2] - LANDINGS[i])
    return i + smooth(u) + u * (1 - u) * ((1 - u) * v0 - u * v1)


def point(x, y):
    return np.array([x, y], float)


def turn(offset, angle):
    x, y = offset
    return point(cos(angle) * x - sin(angle) * y, sin(angle) * x + cos(angle) * y)


@dataclass(frozen=True)
class Boot:
    ankle: np.ndarray
    angle: float


def boot(near, u, t):
    """Pivot about the ball of the foot before swinging. Clear the next tread with the toe."""
    n = int(u)
    if n % 2 == int(near):
        return Boot(point(n * TREAD, -n * RISE - 7), 0.0)
    k = u - n
    if n == 0:
        hesitate = smooth(t, 0.55, 1.07) * (1 - smooth(t, 1.2, 1.74))
        previous = point(-19 + 18 * hesitate, -7 - 17 * hesitate)
    else:
        hesitate = 0.0
        previous = point((n - 1) * TREAD, -(n - 1) * RISE - 7)
    next_ankle = point((n + 1) * TREAD, -(n + 1) * RISE - 7)
    pitch = 0.19 * hesitate + 0.445 * smooth(k, 0, 0.22) * (1 - smooth(k, 0.26, 0.65))
    pivot = point(14, 7)
    ankle = previous + pivot - turn(pivot, pitch)
    # A curved toe rolls beyond the ball of the foot as the heel lifts.
    lowest = max(placed(path, (0, 0), pitch).computeTightBounds().bottom() for path in (SOLE, SHOE))
    ankle[1] = previous[1] + 7 - lowest
    ankle[0] = mix(ankle[0], next_ankle[0], smooth(k, 0.26, 0.94))
    ankle[1] = mix(ankle[1], next_ankle[1], smooth(k, 0.085, 0.725))
    ankle[1] -= 11.5 * sin(pi * smooth(k, 0.12, 1)) + 3.0 * sin(pi * smooth(k, 0.66, 1))
    return Boot(ankle, pitch)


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
                for n in range(max(0, int(u) - 1), int(u) + 2):
                    step = tread_bounds(n)
                    step.fTop += 0.01  # Allow contact at the surface.
                    if not skia.Rect.Intersects(shape.getBounds(), step):
                        continue
                    if not skia.Op(shape, skia.Path.Rect(step), skia.PathOp.kIntersect_PathOp).isEmpty():
                        raise ValueError(f"Shoe crosses step {n} at {t:.3f}s")


def horizontal(u):
    return mix(-9.0, -28, smooth(u)) + u * TREAD


def pelvis(t, u):
    shift = smooth(t, 0.22, 0.92) - smooth(t, 1.22, 1.87)
    stride = smooth(u)
    x = horizontal(u) + 5.5 * shift
    y = -91 - 4.65 * (1 - stride) + 2.1 * shift + 1.4 * sin(2 * pi * u) - RISE * max(0, u - 1)
    return point(x, y)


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


def figure(t):
    """Back to front, with the opposite arm coming forward on each step."""
    u = progress(t)
    hip = pelvis(t, u)
    walk = smooth(t, 2.15, 3.65)
    yaw = cos(pi * u) * walk
    intent = smooth(t, 1.73, 2.55)
    lean = 0.12 + 0.03 * sin(t * 3) + 0.225 * walk - 0.118 * intent + 0.043 * sin(2 * pi * u)
    chin = 0.26 * (1 - intent) + 0.15 * sin(2 * t) * (1 - walk) - 0.135 * intent + 0.043 * sin(2 * pi * u)
    chin -= 0.44 * smooth(t, 7.24, 7.66) * (1 - smooth(t, 7.76, 8.19))
    head = hip + turn((3.2 + 3 * (1 - intent), -66.5), lean)
    for near in (False, True):
        side = 1 if near else -1
        left = hip - point(side * 2 * yaw, 0)
        shoe = boot(near, u, t)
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
        shoulder = hip + turn((-2 + side * 4 * yaw, -44.4), lean)
        swing = -0.18 + side * (0.165 * (1 - walk) + 0.66 * yaw)
        swing += 0.053 * (1 - walk) * sin(t * 3.1 + side)
        bend = 0.35 + (0.74 + 0.13 * side * yaw) * walk + 0.12 * side * sin(pi * u) * walk
        elbow = shoulder + turn((0, 29), -swing)
        wrist = elbow + turn((0, 28), -swing - bend)
        yield placed(HAND, wrist, -swing - bend + 0.14), role
        yield placed(UPPER_ARM, shoulder, -swing), role
        yield placed(SLEEVE, elbow, -swing - bend), role

#!/usr/bin/env python3
"""The thirty-second "Walk after dinner" spot.

    ANDROID_HOME=~/Android/Sdk ./gradlew :app:testDebugUnitTest --rerun --tests '*WalkAdTest*' \
        --tests '*LaunchStoryTest*' -Pmo.acts.out=<art>
    uv run --python 3.12 --with skia-python --with numpy --with imageio-ffmpeg \
        scripts/launch_ad.py <art> <out> [--audio mix.wav]

The cut is shared. Each shot is composed for both the wide and upright cameras.
"""

from bisect import bisect_right
from dataclasses import dataclass
from math import sin

import skia

from launch_phone import SWIPES, app, launcher, lock_screen, phone
from launch_scene import (
    AMBER,
    BLUE,
    FPS,
    FROST,
    GROUND,
    HONEY,
    NIGHT,
    ascent,
    climber,
    glint,
    glow,
    gradient,
    living_room,
    paint,
    rgba,
    tint,
)
from launch_story import Edit, Film, hero, line, main, trail
from launch_street import street
from launch_walk import curve, mix, smooth

# The cuts fall on a foot contact, the taps and the familiar reminder sound.
UP = 12.90
CHECK = 18.20
SAVED = 20.13
TOMORROW = 22.20
BLOCK = 23.07
OPENING_NIGHTS = ("Saturday", "Sunday", "Monday")
INTRO_WIDTH, INTRO_TOP = 860, -58


@dataclass(frozen=True)
class WalkEdit(Edit):
    def walk_time(self, t):
        # Keep every foot contact. The two steps on the floor are a little quicker than the stairs.
        t = min(CHECK, max(UP, t))
        return 1.43 + (t - UP) * 1.12 + 0.79 * smooth(t, 13.45, 16.30)


AD = WalkEdit(30, 24.44)


def studio(c, t, w, h, sky, heat=0.0):
    c.drawPaint(gradient((0, 0), (0, h), [(0, NIGHT), (0.53, BLUE), (1, GROUND)]))
    glow(c, w * 0.6, h * 0.52, w * 0.91, h * 0.79, (62, 102, 132), 0.26)
    glow(c, w * 0.5, h * 0.56, w * 0.82, h * 0.65, AMBER, 0.26 * heat)
    for i, (x, y, radius, phase) in enumerate(sky.stars):
        opacity = (0.26 + 0.14 * sin(phase + t * 1.7)) * (1 - smooth(y, h * 0.66, h))
        ink = HONEY if i % 4 == 2 and heat > 0 else FROST
        if i % 13 == 3:
            glint(c, x, y, radius * 4.5, ink, opacity)
        else:
            c.drawCircle(x, y, radius, paint(ink, opacity))


def apartment(c, sky, w, h, pose, roll, cool, zoom=1, *, empty=False):
    """The same view of the couch comes back the next night, with nobody on it."""
    vertical = w < h
    sky.draw(c, pose, -2, 8, evening=empty)
    c.drawColor(rgba(NIGHT, 0.31 * cool))
    c.save()
    if empty:
        c.translate(w * (0.63 if vertical else 0.49), h * (0.73 if vertical else 0.84))
        scale = (6.2 if vertical else 4.9) * zoom
    else:
        c.translate(w * (0.526 if vertical else 0.276), h * (0.467 if vertical else 0.835))
        scale = (4.32 if vertical else 4.81) * zoom
    c.scale(scale, scale)
    c.translate(149, 0)
    living_room(c, 3.37 if empty else pose, vertical, empty=empty)
    if not empty:
        climber(c, pose, -2, phone=roll)
    c.restore()


def alert(c, w, h, day, swipe, arrival, cool, advance, drop=0):
    vertical = w < h
    buzz = sin(67 * arrival) * (1 - smooth(arrival, 0, 0.23)) if arrival > 0 else 0
    size = (902 if vertical else 878) * (1.0 + 0.06 * advance)
    x = w * (0.5 if vertical else 0.731) + 4 * buzz
    y = (h * 0.518 if vertical else 99) - 48 * advance + 1180 * drop
    angle = (0 if vertical else -2.35 + 1.65 * advance) + buzz * 0.7 + 7 * drop
    glow(c, x - 14, y + size * 0.67, size * 1.17, size * 1.55, NIGHT, 0.93, add=False)
    phone(c, x, y, size, angle, lambda: lock_screen(c, day, swipe, arrival, cool))


def opening(c, t, w, h, sky):
    # Repetition without rewinding the swipe. Each night starts a little closer to the glass.
    i = bisect_right((1.37, 2.43), t)
    age = t - (0, 1.37, 2.43)[i]
    swipe = t - SWIPES[i]
    approach = 0.27 * i + t * 0.122
    roll = curve(swipe, (-0.19, 0), (0, -0.22), (0.17, 1), (0.39, 0.06), (0.71, 0))
    apartment(c, sky, w, h, 0.25 + 0.29 * age + 0.18 * i, roll, i * 0.35, 1 + approach * 0.064)
    alert(c, w, h, OPENING_NIGHTS[i], swipe, age + (0.36 if i == 0 else 0), i * 0.35, approach)


def introduce(c, t, art, w, h, sky):
    vertical = w < h
    start, move = smooth(t, 3.45, 4.49), smooth(t, 6.63, 7.72)
    x = w * (0.5 if vertical else mix(0.731, 0.709, start))
    x = mix(x, w * 0.5, move)
    y = mix(h * 0.518 - 44 if vertical else 50, 350 if vertical else 63, start)
    size = mix(951 if vertical else 940, 975 if vertical else 708, start)
    size += 0.5 * (t - 4.5) * 31
    size = mix(size, 1030 if vertical else INTRO_WIDTH, move)
    y = mix(y, 220 if vertical else INTRO_TOP, move)
    studio(c, t, w, h, sky, 0.55)
    if t < 3.91:
        c.saveLayer(None, skia.Paint(Alphaf=1 - smooth(t, 3.45, 3.91)))
        apartment(c, sky, w, h, 0.92, 0, 0.7, 1.06)
        c.restore()
    reveal = smooth(t, 3.57, 4.19) * (1 - smooth(t, 6.61, 7.29))
    tx = w / 2 if vertical else 509
    line(c, "Momentum", tx, 176 if vertical else 511, 155 if vertical else 153, reveal, tracking=-0.047)
    line(c, "Habit tracker for Android", tx, 262 if vertical else 605, 55, reveal, ink=HONEY, weight="semibold")
    glow(c, x, y + size * 0.57, size * 1.05, size * 1.04, NIGHT, 0.83, add=False)

    def home():
        launcher(c, art, OPENING_NIGHTS[-1], touch_time=t - 7.04)
        if t < 3.91:
            c.save()
            c.translate(0, -823 * smooth(t, 3.45, 3.9))
            c.clipRect(skia.Rect.MakeWH(360, 812))
            lock_screen(c, OPENING_NIGHTS[-1], 1, 2, 0.7)
            c.restore()
        if t > 7.16:
            # Expand the widget's frame into the app. A crossfade would give Mo two faces.
            inset = 1 - smooth(t, 7.16, 7.62)
            c.save()
            bounds = skia.Rect.MakeLTRB(88 * inset, 147 * inset, 360 - 88 * inset, 812 - 453 * inset)
            c.clipRRect(skia.RRect.MakeRectXY(bounds, 24 * inset, 24 * inset), True)
            c.translate(180, 147 * inset)
            c.scale(1 - 0.4889 * inset, 1 - 0.4889 * inset)
            c.translate(-180, -28 * inset)
            app(c, art, "intro", round((t - 7.16) * FPS))
            c.restore()

    phone(c, x, y, size, (0 if vertical else -0.75) * (1 - start), home)


def close_up(c, art, sky, t, w, h, sequence, frame, width, centre, heat=0, tilt=0):
    studio(c, t, w, h, sky, heat)
    x, y = centre
    top = h * 0.5 - y * width / 360
    mid = w * 0.5 + (180 - x) * width / 360
    glow(c, mid, h * 0.52, width * 0.99, h * 1.1, tint(BLUE, AMBER, heat), 0.43)
    phone(c, mid, top, width, tilt, lambda: app(c, art, sequence, frame))


def neglect(c, art, sky, t, w, h):
    vertical = w < h
    if t < 9.18:
        zoom = smooth(t, 7.72, 9.43)
        # Keep both the flame tip and the empty checkbox in the wide shot.
        size = mix(1030, 1080, zoom) if vertical else mix(INTRO_WIDTH, 876, zoom)
        y = mix(259, 269, zoom) if vertical else (h / 2 - INTRO_TOP) * 360 / size
        close_up(c, art, sky, t, w, h, "intro", round((t - 7.16) * FPS), size, (180, y), 0.40)
    elif t < 11.57:
        stage = bisect_right((9.87, 10.61), t)
        day = ("Tuesday", "Thursday", "Friday")[stage]
        k = smooth(t, 9.08, 11.56)
        studio(c, t, w, h, sky, 0.54 * (1 - k))
        width = (1090 + 270 * k) if vertical else (945 + 167 * k)
        top = (189 - 113 * k) if vertical else (14 - 103 * k)
        phone(c, w / 2, top, width, 0, lambda: launcher(c, art, day, touch_time=t - 11.36))
    else:
        zoom = smooth(t, 11.57, 12.65)
        width = mix(2760, 3100, zoom) if vertical else mix(1830, 2085, zoom)
        y = mix(263 if vertical else 282, 274 if vertical else 285, zoom)
        close_up(c, art, sky, t, w, h, "cold", round((t - 11.57) * FPS), width, (180, y))


def record(c, art, sky, t, w, h):
    vertical = w < h
    if t < CHECK:
        # Enter the checklist via its real row, where the open circle was before the walk.
        n = round((t - CHECK) * FPS) + 65
        close_up(c, art, sky, t, w, h, "cold", n, 1120 if vertical else 1390, (180, 328))
    elif t < SAVED:
        n = round((t - CHECK) * FPS)
        k = smooth(t, CHECK, CHECK + 1.17)
        width = 1062 + k * 32 if vertical else 1548 + k * 138
        y = 207 if vertical else 106 + k * 11
        close_up(c, art, sky, t, w, h, "check", n, width, (180 - 5 * k, y))
    else:
        n = round((t - SAVED) * FPS)
        flare = smooth(t, SAVED + 0.31, SAVED + 0.65)
        step = smooth(t, SAVED + 0.2, TOMORROW)
        width = (1080 - step * 47) if vertical else (1260 - step * 102)
        close_up(c, art, sky, t, w, h, "saved", n, width, (180, 279 if vertical else 322 - 9 * step), flare)


def home_time(c, t, w, h, sky, art):
    air = t - AD.launch
    fade = smooth(air, 0.91, 1.82)
    if t < BLOCK:
        apartment(c, sky, w, h, 0.27, 0, 0, 1.0 + 0.056 * (t - TOMORROW), empty=True)
        return
    if fade < 1:
        street(c, sky, t - BLOCK, air, w, h)
        # Same framing, same ring. This time the reminder stays up.
        if t < AD.launch + 0.74:
            lift = 1 - smooth(t, BLOCK + 0.05, BLOCK + 0.48)
            drop = smooth(air, 0.32, 0.74)
            alert(c, w, h, OPENING_NIGHTS[0], -1, t - 23.62, 0.1, 0.31, lift + drop)
        if fade:
            c.drawColor(rgba(GROUND, fade))
    else:
        c.clear(rgba(GROUND))
    signature(c, art, air, w, h)


def signature(c, art, air, w, h):
    trail(c, air, w, h)
    hero(c, art, air, w, h)
    vertical = w < h
    line(
        c,
        "Momentum with Mo",
        w / 2,
        1370 if vertical else 868,
        104 if vertical else 152,
        smooth(air, 2.37, 2.93),
        tracking=-0.042,
    )
    line(
        c,
        "Habit tracker for Android",
        w / 2,
        1460 if vertical else 966,
        55 if vertical else 61,
        smooth(air, 2.76, 3.25),
        ink=HONEY,
        weight="semibold",
    )


class Ad(Film):
    def draw(self, c, t, w, h):
        if t < 3.45:
            opening(c, t, w, h, self.sky)
        elif t < 7.72:
            introduce(c, t, self.art, w, h, self.sky)
        elif t < UP:
            neglect(c, self.art, self.sky, t, w, h)
        elif t < CHECK - 0.49:
            gait = self.edit.walk_time(t)
            self.sky.draw(c, gait, -2, 8.3, evening=True)
            ascent(c, self.art, gait, w, h, -2, 8.3)
        elif t < TOMORROW:
            record(c, self.art, self.sky, t, w, h)
        else:
            home_time(c, t, w, h, self.sky, self.art)


if __name__ == "__main__":
    main(Ad, edit=AD, name="walk", description=__doc__)

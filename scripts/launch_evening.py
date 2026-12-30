#!/usr/bin/env python3
"""The sofa wins. A thirty-second spot for Momentum.

    ANDROID_HOME=~/Android/Sdk ./gradlew :app:testDebugUnitTest --rerun \
        --tests '*WalkAdTest.firstWalk' --tests '*LaunchStoryTest*' -Pmo.acts.out=<art>
    uv run --python 3.12 --with skia-python --with numpy --with imageio-ffmpeg \
        scripts/launch_evening.py <art> <out> [--audio mix.wav]

The checklist created in the opening is the only one in the story. The exported
days.txt, taps.csv and actual UI frames live below <art>/first/walk.
"""

import csv
from dataclasses import dataclass
from functools import lru_cache

import skia

from launch_ad import CHECK as WALK_CHECK
from launch_ad import close_up, record, signature, studio
from launch_phone import app, box, launcher, path, phone, stroke
from launch_scene import (
    AMBER,
    BLUE,
    DEEP,
    FPS,
    FROST,
    GLINT,
    GROUND,
    HONEY,
    NIGHT,
    PAPER,
    ascent,
    climber,
    glow,
    gradient,
    living_room,
    paint,
    rgba,
    tint,
)
from launch_story import Edit, Film, line, main
from launch_street import street
from launch_trainers import mat, on_foot, sock, step_out
from launch_walk import boot, curve, mix, outline, progress, smooth

OPEN = 3.25
ICON = 4.57
SETUP = 5.0
DASHBOARD = SETUP + 84 / FPS
WIDGET = 9.16
TUESDAY = 12.02
WEDNESDAY = 13.34
LOOK = 14.33
UP = 16.04
SHOES = 17.53
CLIMB = 18.13
CHECK = 20.25
RETURN = CHECK - 0.49
SAVED = CHECK + 1.93
EMPTY = 23.97
OUTSIDE = 24.97


@dataclass(frozen=True)
class EveningEdit(Edit):
    def walk_time(self, t):
        # Cut on the moving foot. The step through the door elides the walk to the first stair.
        if t < CLIMB:
            return 1.08 + max(0, t - UP) * 1.26 + 0.446 * smooth(t, UP, UP + 0.89)
        return 5.185 + (min(t, RETURN) - CLIMB) * 1.31


AD = EveningEdit(30, 24.96)


def oval(c, x, y, rx, ry, ink):
    c.drawOval(skia.Rect.MakeLTRB(x - rx, y - ry, x + rx, y + ry), ink)


def supper(c, elapsed):
    """The plate and fork stay put when the sofa is empty."""
    glow(c, 0, 0, 67, 9.8, NIGHT, 0.79, add=False)
    for x, end in [(-23, -29), (22, 27), (10, 4)]:
        path(c, stroke(DEEP, 3.0), (x, -41), (end, 0))
        path(c, stroke(FROST, 0.36, 0.38), (x + 1.32, -40), (end + 1.32, -1.56))
    oval(c, 0, -41, 37, 6.7, paint((44, 35, 40)))
    oval(c, 0, -43, 37, 6.7, gradient((-37, -43), (37, -43), [(0, (138, 83, 51)), (1, (56, 49, 48))]))
    oval(c, 4.5, -42, 24, 4.6, paint(NIGHT, 0.43))
    steel = (173, 194, 192)
    c.drawPath(
        outline((-18, -47), (21, -47), (16, -41, 14, -41), (-10, -41), (-14, -41, -18, -47)),
        gradient((-17, -45), (19, -45), [(0, (199, 175, 148)), (0.61, steel), (1, (97, 122, 135))]),
    )
    oval(c, 1.5, -47, 19.5, 3.05, paint(GLINT))
    oval(c, 1.5, -47, 15, 2.42, paint((185, 171, 148)))
    c.save()
    c.translate(-3, -47)
    c.rotate(curve(elapsed, (0, -32), (0.12, -14), (0.18, -18), (0.26, -14)))
    path(c, stroke(GLINT, 1.69), (1, 0), (26, -2))
    for j in (-1, 0, 1):
        path(c, stroke((97, 106, 117), 0.73), (-4, j * 1.1), (0, j * 1.1), (2, 0))
    c.restore()
    # Condensation and a crescent of light at the top of a water glass.
    c.drawPath(outline((-29, -64), (-18, -64), (-19, -46), (-28, -46)), paint(FROST, 0.29))
    c.drawPath(outline((-28.65, -55), (-18.44, -55), (-19, -46), (-28, -46)), paint(FROST, 0.24))
    path(c, stroke(GLINT, 0.61, 0.73), (-28.1, -63.7), (-27.3, -47.7))
    oval(c, -23.5, -64, 5.6, 1.06, stroke(GLINT, 0.48, 0.8))
    oval(c, -23.5, -46.6, 4.74, 0.94, paint(GLINT, 0.23))


def hallway(c, sky, elapsed, w, h, *, empty=False, rising=None):
    portrait = h > w
    slide = smooth(elapsed, 0.02, 3.83) if not empty else 0.47 * (1 - smooth(elapsed, 0, 1.46))
    # He gets as far as planting his feet, then sinks back into the cushion.
    pose = (
        3.39
        if empty
        else curve(
            elapsed, (0, 0.63), (0.36, 1.15), (1.18, 2.24), (1.49, 2.29), (2.47, 0.76), (2.78, 0.87), (3.36, 0.91)
        )
    )
    if rising is not None:
        pose = rising
        slide = 0.58 - 0.53 * smooth(elapsed, 0, SHOES - UP)
    sky.draw(c, pose, -2, 8, evening=True)
    c.save()
    wroom = (4.38 if portrait else 3.86) * (1 + 0.075 * slide)
    seat = w * ((0.477 if portrait else 0.345) + 0.033 * slide)
    floor = h * ((0.530 if portrait else 0.672) + 0.029 * slide)
    if rising is not None:
        # Follow the shoulders before he straightens. Leave room for his forward lean on a phone.
        if portrait:
            seat -= 59 * smooth(elapsed, 0.12, 0.91)
        else:
            floor += 69 * smooth(elapsed, 0.52, 1.43)
    c.translate(seat, floor)
    c.scale(wroom, wroom)
    c.translate(149, 0)
    living_room(c, pose, portrait, empty=empty)
    if not empty:
        climber(c, pose, -2, footwear=lambda canvas, near: sock(canvas, pose, near))
    c.save()
    c.translate(-216, 18)
    supper(c, elapsed if not empty and rising is None else 1)
    c.restore()
    c.restore()

    # Low, oblique entry light. The mat passes the lens faster than the sofa behind it.
    x = w * ((0.399 if portrait else 0.672) + (0.087 if portrait else 0.067) * slide)
    y = h * ((0.779 if portrait else 0.786) + 0.067 * slide)
    unit = (19.8 if portrait else 17.1) * (1.0 + 0.097 * slide)
    door = w * (0.929 + 0.063 * slide)
    glow(c, x + unit * 13, y, unit * 62, unit * 25, AMBER, 0.17)
    c.drawPath(
        outline((door, floor - 17), (w + 5, floor - 15), (w + 5, h + 3), (x - 34 * unit, h + 3)),
        gradient((x, h), (door, floor), [(0, HONEY, 0), (1, HONEY, 0.17)]),
    )
    c.save()
    c.translate(x, y)
    c.scale(unit, unit)
    mat(c, empty)
    c.restore()
    c.drawRect(
        skia.Rect.MakeLTRB(door, -4, w + 8, h + 6),
        gradient((door, 0), (door + 63, 0), [(0, (55, 53, 56)), (0.36, (23, 30, 41)), (1, NIGHT)]),
    )
    c.drawLine(door - 1, 0, door - 1, h, stroke(HONEY, 3.8, 0.37))
    c.drawLine(door + 29, 0, door + 29, h, stroke(DEEP, 12))
    glow(c, door, floor, 119, 775, AMBER, 0.08)


@lru_cache(maxsize=1)
def typing(art):
    with (art / "walk/typing.csv").open(newline="") as src:
        return {int(row["frame"]): row["key"].lower() for row in csv.DictReader(src)}


def keyboard(c, art, frame):
    """The OS keyboard lives below the real Compose viewport."""
    c.save()
    c.translate(0, 416)
    box(c, 0, 0, 360, 396, 0, paint(DEEP))
    keys = typing(art)
    first = frame < min(keys)
    last = max((k for k in keys if k <= frame), default=-100)
    press = 1 - smooth(frame - last, 0.13, 3.2)
    for i, letters in enumerate(("qwertyuiop", "asdfghjkl", "zxcvbnm")):
        y = 81 + i * 72
        for j, char in enumerate(letters):
            x = 180 + (j - len(letters) * 0.5 + 0.5) * 35.4
            hot = press if char == keys.get(last) else 0
            box(c, x - 15.85, y - 32, 31.7, 64, 8, paint(tint((40, 58, 71), FROST, hot)))
            line(c, char.upper() if first else char, x, y + 6, 21, 1, ink=tint(PAPER, DEEP, hot), weight="semibold")
    special = (30, 50, 67)
    for x, y, width in [(4, 193, 47), (309, 193, 47), (4, 265, 55), (63, 265, 29), (268, 265, 28), (300, 265, 56)]:
        box(c, x, y, width, 64, 10, paint(FROST if x == 300 else special))
    pen = stroke(PAPER, 1.7)
    path(c, pen, (17, 225), (28, 214), (39, 225), (33, 225), (33, 235), (23, 235), (23, 225), (17, 225))
    path(c, pen, (320, 225), (327, 216), (344, 216), (344, 234), (327, 234), (320, 225))
    path(c, pen, (330, 221), (338, 229))
    path(c, pen, (330, 229), (338, 221))
    line(c, "?123", 31.5, 302, 14, 1)
    line(c, ",", 77.5, 302, 20, 1)
    line(c, ".", 282.5, 302, 20, 1)
    hot = press if keys.get(last) == " " else 0
    box(c, 96, 265, 168, 64, 12, paint(tint((40, 58, 71), FROST, hot)))
    path(c, stroke(DEEP, 2), (339, 290), (339, 299), (317, 299), (323, 293))
    path(c, stroke(DEEP, 2), (317, 299), (323, 305))
    # A clean suggestion rail with no invented completion or personal suggestions.
    for i in range(3):
        for j in range(3):
            c.drawCircle(15 + i * 5, 18 + j * 5, 1.55, paint(FROST))
        c.drawCircle(328 + i * 6, 23, 1.55, paint(FROST))
    c.restore()


def setup(c, t, art, w, h, sky):
    portrait = w < h
    enter = smooth(t, OPEN, OPEN + 0.33)
    focus = smooth(t, OPEN, ICON)
    studio(c, t, w, h, sky, 0.47)
    tx = w / 2 if portrait else 507
    line(c, "Momentum", tx, 176 if portrait else 511, 155 if portrait else 153, enter, tracking=-0.047)
    line(c, "Habit tracker for Android", tx, 262 if portrait else 605, 55, enter, ink=HONEY, weight="semibold")
    x = w / 2 if portrait else 1404
    if t < SETUP:
        width = (924 if portrait else 835) + 32 * focus
        y = (368 if portrait else -443) + 54 * (1 - enter) - 53 * focus

        def content():
            launcher(c, art, "Monday", widget=False, touch_time=t - ICON)
    else:
        age = t - SETUP
        frame = round(age * FPS)
        width = (915 if portrait else 837) + 22 * smooth(age, 0, 2.8)
        y = (346 if portrait else 48) - 18 * smooth(age, 0, 2.8)

        def content():
            app(c, art, "setup", frame)
            keyboard(c, art, frame)

    glow(c, x, y + width * 0.64, width * 1.01, width * 1.15, NIGHT, 0.81, add=False)
    phone(c, x, y, width, 0, content)


def first_days(c, t, art, w, h, sky):
    portrait = w < h
    if t < WIDGET:
        age = t - DASHBOARD
        push = smooth(age, 0, 1.66)
        width = mix(1030, 1080, push) if portrait else mix(860, 876, push)
        y = mix(259, 269, push) if portrait else (h / 2 + 57) * 360 / width
        close_up(c, art, sky, t, w, h, "intro", round(age * FPS), width, (180, y), 0.42)
    elif t < LOOK:
        age = t - WIDGET
        day = "Monday" if t < TUESDAY else "Tuesday" if t < WEDNESDAY else "Wednesday"
        slide = smooth(age, 0.06, 1.58)
        push = smooth(t, WIDGET + 1.18, LOOK)
        studio(c, t, w, h, sky, 0.56 * (1 - push))
        if portrait:
            width = 805 + 222 * slide + 242 * push
            y = 106 + 100 * slide - 163 * push
        else:
            width = 619 + 252 * slide + 201 * push
            y = 4 + 16 * slide - 88 * push
        drag = age if day == "Monday" else None
        phone(c, w / 2, y, width, 0, lambda: launcher(c, art, day, touch_time=t - 14.02, drag=drag))
    else:
        age = t - LOOK
        pause = smooth(age, 0, 1.18)
        width = mix(2730, 3040, pause) if portrait else mix(1840, 2085, pause)
        y = mix(263 if portrait else 282, 274 if portrait else 285, pause)
        # Linger on his stare before the falling snowflake crosses his pupil.
        close_up(c, art, sky, t, w, h, "cold", round(age * 20), width, (180, y))


def threshold(c, gait, w, h):
    """Match the laces left on the mat to the same pair in motion."""
    u = progress(gait)
    advance = smooth(gait, 3.38, 4.36)
    c.drawPaint(gradient((0, 0), (0, h), [(0, DEEP), (0.32, BLUE), (0.89, (92, 85, 72)), (1, NIGHT)]))
    unit = (24.3 if w < h else 26.8) * (1 - 0.045 * advance)
    floor = h * 0.72
    # Keep the moving trainer in frame even as the heel of the other one falls behind.
    x = w * 0.49 - unit * (-94 + 47 * smooth(gait, 3.53, 4.08))
    # A strip of light from the open door crosses the floor behind the feet.
    jamb = x - unit * 49
    box(
        c,
        jamb,
        0,
        w,
        floor - unit * 8,
        0,
        gradient((jamb, 0), (jamb + unit * 39, 0), [(0, HONEY, 0.64), (0.04, GLINT, 0.44), (1, FROST, 0.09)]),
    )
    path(c, stroke(HONEY, 7.9, 0.51), (jamb - 5, 0), (jamb - 5, floor - unit * 8.6))
    c.drawPath(
        outline((jamb, floor - 8 * unit), (w + 5, floor - 8 * unit), (w + 5, h), (jamb - 64 * unit, h)),
        gradient((jamb, floor - unit * 8), (jamb, h), [(0, HONEY, 0.48), (1, AMBER, 0.07)]),
    )
    glow(c, jamb, floor - unit * 9, 790, 996, AMBER, 0.21)
    c.save()
    c.translate(x, floor)
    c.scale(unit, unit)
    c.save()
    c.translate(-98, -7)
    mat(c, empty=True)
    c.restore()
    for near in (False, True):
        shoe = boot(near, u, gait)
        planted = 1 - smooth(-shoe.ankle[1], 6.9, 12.5)
        glow(c, shoe.ankle[0] + 8, 0.18, 19.5, 2.8, NIGHT, 0.95 * planted, add=False)
    step_out(c, gait)
    c.restore()


def celebration(c, art, sky, t, w, h):
    # Frame the full arc of this jump, from the tip of his flame to the completed row.
    age = t - SAVED
    settle = smooth(age, 0.12, 0.87)
    if w < h:
        width, centre = 1080 - 47 * settle, 279
    else:
        width, centre = 1090 + 74 * settle, 305 + 11 * settle
    heat = 0.15 + 0.85 * smooth(age, 0, 0.32)
    close_up(c, art, sky, t, w, h, "saved", 13 + round(age * FPS), width, (180, centre), heat)


class Evening(Film):
    def draw(self, c, t, w, h):
        capture = self.art / "first"
        if t < OPEN:
            hallway(c, self.sky, t, w, h)
        elif t < DASHBOARD:
            setup(c, t, capture, w, h, self.sky)
        elif t < UP:
            first_days(c, t, capture, w, h, self.sky)
        elif t < SHOES:
            hallway(c, self.sky, t - UP, w, h, rising=self.edit.walk_time(t))
        elif t < CLIMB:
            threshold(c, self.edit.walk_time(t), w, h)
        elif t < RETURN:
            gait = self.edit.walk_time(t)
            end = self.edit.walk_time(RETURN)
            self.sky.draw(c, gait, -2, end, evening=True)
            ascent(
                c,
                self.art,
                gait,
                w,
                h,
                -2,
                end,
                footwear=lambda canvas, near: on_foot(canvas, boot(near, progress(gait), gait), near),
            )
        elif t < SAVED:
            record(c, capture, self.sky, t - CHECK + WALK_CHECK, w, h)
        elif t < EMPTY:
            celebration(c, capture, self.sky, t, w, h)
        elif t < OUTSIDE:
            hallway(c, self.sky, t - EMPTY, w, h, empty=True)
        else:
            air = t - self.edit.launch
            fade = smooth(air, 0.91, 1.82)
            if fade < 1:
                street(c, self.sky, t - OUTSIDE, air, w, h, trainers=on_foot)
                if fade:
                    c.drawColor(rgba(GROUND, fade))
            else:
                c.clear(rgba(GROUND))
            signature(c, self.art, air, w, h)


if __name__ == "__main__":
    main(Evening, edit=AD, name="evening", description=__doc__)

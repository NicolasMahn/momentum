"""The prop phone. Only the lock screen, wallpaper and launcher are illustrations.
The app and widget come from WalkAdTest, in the same 360 dp coordinate space.
"""

import csv
from functools import lru_cache
from math import sin
from random import Random

import skia

from launch_scene import (
    BLUE,
    DEEP,
    FPS,
    FROST,
    GLINT,
    GROUND,
    HONEY,
    NIGHT,
    PAPER,
    glow,
    glint,
    gradient,
    load_image,
    paint,
    tint,
)
from launch_story import ROOT, face, line
from launch_walk import curve, outline, smooth

WIDTH, HEIGHT = 360, 812
REMINDER = "18:45"
WAITING = "19:30"
BACK_HOME = "19:50"
INK = (14, 33, 54)
SHELL = (6, 11, 18)
STEEL = (133, 166, 183)
GLASS = (87, 115, 144)
TWILIGHT = (76, 99, 150)
LILAC = (161, 168, 206)
ROSE = (237, 159, 144)
AQUA = (82, 222, 203)
BELL = (172, 92, 12)
SWIPES = (0.90, 1.99, 2.92)


def box(c, x, y, w, h, r, ink):
    c.drawRoundRect(skia.Rect.MakeXYWH(x, y, w, h), r, r, ink)


def stroke(rgb, width, opacity=1):
    return paint(rgb, opacity, Style=skia.Paint.kStroke_Style, StrokeWidth=width, StrokeCap=skia.Paint.kRound_Cap)


def path(c, ink, *xy):
    c.drawPath(skia.Path().addPoly([skia.Point(*p) for p in xy], False), ink)


def label(c, text, x, y, size, colour, weight="extrabold"):
    font = skia.Font(face(weight), size)
    font.setHinting(skia.FontHinting.kNone)
    font.setSubpixel(True)
    font.setLinearMetrics(True)
    c.drawString(text, x, y, font, paint(colour))


def blit(c, image, x, y, w, h):
    c.drawImageRect(image, skia.Rect.MakeXYWH(x, y, w, h), skia.SamplingOptions(skia.FilterMode.kLinear))


@lru_cache(maxsize=16)
def picture(art, name):
    return skia.Image.open(str(art / name))


def phone(c, cx, top, width, tilt, content):
    """Frame in screen units. The outer rim and its glints orbit the same glass as the picture."""
    c.save()
    c.translate(cx, top)
    c.scale(width / WIDTH, width / WIDTH)
    c.rotate(tilt)
    c.translate(-WIDTH / 2, 0)
    # The rim is lit along its curved corners. The dark edge next to it separates the glass.
    rim = gradient(
        (-6, -7),
        (336, 156),
        [(0, STEEL), (0.12, GLASS), (0.24, FROST), (0.38, GLASS), (0.71, INK), (0.97, STEEL), (1, INK)],
    )
    for y, h in [(115, 50), (198, 83)]:
        box(c, 367.5, y, 4, h, 2, paint(GLASS))
        box(c, 368, y + 2, 2.5, h - 4, 1.2, paint(INK))
    box(c, -9, -9, 378, 830, 47, rim)
    box(c, -7.5, -7.5, 375, 827, 45, paint(SHELL))
    box(c, -5, -5, 370, 822, 43, stroke(NIGHT, 1))
    c.save()
    c.clipRRect(skia.RRect.MakeRectXY(skia.Rect.MakeWH(WIDTH, HEIGHT), 38, 38), True)
    content()
    c.restore()
    box(c, 0, 0, WIDTH, HEIGHT, 38, stroke(STEEL, 0.65, 0.32))
    c.drawCircle(180, 15, 6, paint(SHELL))
    c.drawCircle(180, 15, 3.8, paint(INK))
    c.drawCircle(179.1, 13.9, 1.65, paint(STEEL, 0.36))
    box(c, 124, 800, 112, 3.4, 1.7, paint(PAPER, 0.86))
    c.restore()


def status(c, time=None):
    if time:
        label(c, time, 24, 20, 12.5, PAPER, "semibold")
    # Keep the radiating lobes small enough to read as radio status at phone size.
    c.drawPath(outline((292, 20), (285, 11), (292, 6.5, 299, 11)), paint(PAPER, 0.95))
    c.drawPath(outline((301, 19.5), (311, 9.5), (311, 19.5)), paint(PAPER, 0.95))
    box(c, 316, 10.1, 16, 8.6, 2.3, stroke(PAPER, 1.05))
    box(c, 317.6, 11.6, 11, 5.6, 1.1, paint(PAPER))
    box(c, 333.5, 12.5, 1.2, 3.5, 0.6, paint(PAPER))


def wallpaper(c, cool=0.0):
    c.drawRect(
        skia.Rect.MakeWH(WIDTH, HEIGHT),
        gradient(
            (0, -3),
            (0, 812),
            [
                (0, INK),
                (0.21, tint(TWILIGHT, BLUE, cool)),
                (0.55, tint(ROSE, GLASS, cool)),
                (0.74, tint(HONEY, BLUE, cool)),
                (1, NIGHT),
            ],
        ),
    )
    glow(c, 85, 263, 296, 235, (133, 126, 202), 0.22)
    rng = Random(87)
    for i in range(90):
        x, y = rng.uniform(0, WIDTH), rng.uniform(0, 342)
        if i % 13 == 0:
            glint(c, x, y, 2.36, PAPER, 0.71)
        else:
            c.drawCircle(x, y, rng.uniform(0.18, 0.88), paint(PAPER, rng.uniform(0.18, 0.77)))
    glow(c, 289, 412, 178, 159, GLINT, 0.56)
    c.drawCircle(289, 412, 33, paint(GLINT, 0.93))
    for j, (level, ink) in enumerate([(435, TWILIGHT), (493, BLUE), (522, DEEP), (579, NIGHT)]):
        ridge = skia.Path().moveTo(-5, HEIGHT)
        for x in range(-5, WIDTH + 15, 5):
            k = 1 if j % 2 else -1
            base = level - k * (x - 180) * 0.26
            y = base + 15 * sin(x / 39 + j * 2) + 7 * sin(x / 18 + j) + rng.uniform(-5, 5)
            ridge.lineTo(x, y)
        ridge.lineTo(370, HEIGHT).close()
        c.drawPath(ridge, gradient((0, level - 75), (0, 811), [(0, ink), (1, GROUND)]))
    for i in range(48):
        x = rng.uniform(0, WIDTH)
        y = 538 + 12 * sin(x / 23) + rng.uniform(0, 41)
        box(c, x, y, rng.uniform(0.5, 2.3), rng.uniform(0.3, 1.05), 0.25, paint(GLINT, rng.uniform(0.3, 0.9)))


def touch(c, age, x, y, *, scale=1, pressed=0.116):
    if not 0 <= age < pressed + 0.32:
        return
    pressure = smooth(age, 0, 0.065) * (1 - smooth(age, pressed, pressed + 0.13))
    spread = smooth(age, pressed - 0.025, pressed + 0.32)
    c.drawCircle(x, y, scale * (11.5 + 21 * spread), stroke(PAPER, 1.45 * scale, 0.91 * (1 - spread)))
    if pressure:
        c.drawCircle(x, y, 9.4 * scale * pressure, paint(PAPER, 0.8))
        c.drawCircle(x, y, 10.4 * scale * pressure, stroke(INK, 1.25, 0.62))


def reminder(c, swipe, arrival):
    appear = curve(arrival, (0, -1), (0.18, 0.048), (0.31, 0))
    travel = curve(swipe, (-0.06, 0), (0.03, -0.024), (0.24, 0.62), (0.43, 1.58))
    if travel > 1 or appear <= -1:
        return
    c.save()
    c.translate(13 + 351 * travel, 211 + 89 * appear)
    c.saveLayer(None, skia.Paint(Alphaf=smooth(arrival, 0, 0.16) * (1 - smooth(travel, 0.02, 0.92))))
    for r in (3, 6, 9):
        box(c, -r, 3 - r, 334 + 2 * r, 91 + 2 * r, 23 + r, paint(NIGHT, 0.07))
    box(c, 0, 0, 334, 91, 23, paint(PAPER, 0.988))
    bell = outline(
        (19.5, 31.7),
        (21.5, 29.2, 22.2, 28.1, 22.2, 24.9),
        (22.2, 17.6, 32.8, 17.6, 32.8, 24.9),
        (32.8, 27.8, 33.2, 29.4, 35.5, 31.7),
    )
    c.drawPath(bell, paint(BELL))
    c.drawCircle(27.5, 32, 2.5, paint(BELL))
    c.drawCircle(27.5, 19.6, 1.75, paint(BELL))
    label(c, "Reminders", 44, 32, 14.4, BELL)
    c.drawCircle(128, 27.2, 1.5, paint(GLASS))
    label(c, "now", 136, 32, 13.9, GLASS, "semibold")
    label(c, "Walk after dinner", 19, 68, 26.4, INK)
    touch(c, swipe + 0.09, 225, 42, pressed=0.17)
    c.restore()
    c.restore()


def lock_screen(c, day, swipe, arrival, cool):
    wallpaper(c, cool)
    status(c)
    line(c, day, 180, 85, 22.5, 1, weight="semibold")
    line(c, REMINDER, 180, 164, 80, 1, tracking=-0.045)
    reminder(c, swipe, arrival)


def launcher(c, art, day, *, touch_time=None, widget=True, drag=None):
    """The widget stays still until a new day. Mo moves once the app is open."""
    cool = {"Monday": 0.06, "Tuesday": 0.32, "Wednesday": 0.6, "Thursday": 0.81, "Friday": 1.0}.get(day, 0)
    wallpaper(c, cool)
    status(c)
    line(c, REMINDER if day == "Monday" else WAITING, 180, 90, 51, 1, tracking=-0.04)
    line(c, day, 180, 122, 21, 1, weight="semibold")
    if widget and drag is None:
        blit(c, picture(art, f"walk/widget/{day.lower()}.png"), 88, 147, 184, 212)
    if widget and touch_time is not None:
        touch(c, touch_time, 209, 287)
    c.drawRect(
        skia.Rect.MakeLTRB(0, 360, 360, 580),
        gradient((0, 360), (0, 580), [(0, NIGHT, 0), (0.44, NIGHT, 0.68), (1, NIGHT, 0)]),
    )
    # A fictional uncluttered launcher, with Momentum's real adaptive icon.
    for i, x in enumerate((57, 139, 221, 303)):
        c.save()
        c.translate(x, 417)
        fill = ((79, 131, 215), (50, 123, 123), GROUND, (117, 92, 163))[i]
        if i == 2 and not widget and touch_time is not None:
            pulse = smooth(touch_time, -1.04, -0.34) * (1 - smooth(touch_time, 0, 0.38))
            glow(c, 0, 0, 58, 58, HONEY, 0.74 * pulse)
            c.drawCircle(0, 0, 27, stroke(HONEY, 1.5, 0.83 * pulse))
        c.drawCircle(0, 0, 24.7, paint(fill))
        if i == 0:
            box(c, -13.6, -9.6, 27.2, 19.2, 3.2, stroke(PAPER, 2.15))
            path(c, stroke(PAPER, 2.15), (-12, -8), (0, 1), (12, -8))
        elif i == 1:
            box(c, -12.7, -13, 25.4, 25.4, 4.7, paint(PAPER))
            box(c, -12.7, -12.8, 25.4, 5.2, 2, paint(AQUA))
            line(
                c, str(2 + ("Monday", "Tuesday", "Wednesday", "Thursday", "Friday").index(day)), 0, 8.5, 16, 1, ink=INK
            )
        elif i == 2:
            c.save()
            c.clipPath(skia.Path.Circle(0, 0, 24.5), True)
            blit(c, picture(ROOT, "app/src/main/res/drawable-nodpi/mo_icon.webp"), -36, -36, 72, 72)
            c.restore()
        else:
            c.drawCircle(0, 0, 13, stroke(PAPER, 2.1))
            path(c, stroke(PAPER, 2.1), (0, -8), (0, 0), (6.2, 3.8))
        name = ("Mail", "Calendar", "Momentum", "Clock")[i]
        line(c, name, 0, 41.5, 12, 0.4, ink=INK)
        line(c, name, 0, 41, 12, 1)
        c.restore()
    if not widget and touch_time is not None:
        touch(c, touch_time, 221, 417)
    if widget and drag is not None:
        # A finger brings the actual widget up onto the wallpaper and lets go.
        moving = 1 - smooth(drag, 0.03, 0.87)
        press = 1 - smooth(drag, 0.81, 1.08)
        x, y = 180 + moving * 32, 253 + moving * 219
        if press > 0:
            box(c, 86, 145, 188, 216, 26, stroke(PAPER, 1.2, 0.55 * press))
            glow(c, x, y + 9, 170, 192, NIGHT, 0.52 * press, add=False)
        scale = 1 + 0.075 * press
        blit(
            c, picture(art, f"walk/widget/{day.lower()}.png"), x - 92 * scale, y - 106 * scale, 184 * scale, 212 * scale
        )
        touch(c, drag + 0.15, x + 47, y + 63, pressed=1.05)


@lru_cache(maxsize=1)
def taps(art):
    """Keep the tap flashes on the controls Compose actually touched."""
    with (art / "walk/taps.csv").open(newline="") as src:
        return [(row["scene"], int(row["frame"]), float(row["x"]), float(row["y"])) for row in csv.DictReader(src)]


def app(c, art, sequence, frame):
    c.drawRect(skia.Rect.MakeWH(WIDTH, HEIGHT), paint(GROUND))
    time = REMINDER if sequence in ("intro", "setup") else WAITING if sequence == "cold" and frame < 49 else BACK_HOME
    status(c, time)
    top = 28
    blit(c, load_image(art / "walk", sequence, frame), 0, top, WIDTH, 760)
    for shot, down, x, y in taps(art):
        if shot == sequence:
            touch(c, (frame - down) / FPS, x, top + y)

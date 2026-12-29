#!/usr/bin/env python3
"""Film the climb and the spark, in portrait and landscape.

    ANDROID_HOME=~/Android/Sdk ./gradlew :app:testDebugUnitTest --rerun --tests '*LaunchStoryTest*' -Pmo.acts.out=<art>
    uv run --python 3.12 --with skia-python --with numpy --with imageio-ffmpeg scripts/launch_story.py <art> <out>

The app renders both the small fires and Mo. All other motion is evaluated at the frame's time
so the same edit can be scrubbed with --at, drafted at --size 0.4, or rendered in parallel.
The optional --audio mix.wav must match the edit (20 seconds, or 15 with --short).
"""

import argparse
import math
import random
import subprocess
import wave
from dataclasses import dataclass
from functools import lru_cache
from math import cos, pi, sin
from multiprocessing import Pool
from pathlib import Path

import imageio_ffmpeg
import numpy as np
import skia

from launch_scene import (
    AMBER,
    FIRE,
    FPS,
    GLINT,
    HONEY,
    PAPER,
    STAR,
    Sky,
    ascent,
    draw_image,
    glint,
    glow,
    load_image,
    paint,
)
from launch_walk import check_stride, mix, point, smooth

ROOT = Path(__file__).resolve().parents[1]
# Flight time starts when the spark enters from screen left.
APPEAR, WAVE = 1.78, 2.56


@dataclass(frozen=True)
class Edit:
    length: int
    launch: float
    short_lead: bool = False

    def walk_time(self, t):
        # Save a second on the couch while keeping the climb at its natural speed.
        return t + 0.38 + 0.62 * smooth(t, 0.18, 3.52) if self.short_lead else t


STORY = Edit(20, 10.32)
SHORT = Edit(15, 6.82, short_lead=True)


def flight(t, w, h):
    """The spark moves independently of the stairs. Each knot gives position and velocity in frame units."""
    if w < h:
        keys = [
            (0, -0.08, 0.76, 0.96, -0.46),
            (0.56, 0.31, 0.52, 0.44, -0.52),
            (1.14, 0.73, 0.285, 0.77, 0.04),
            (1.46, 0.91, 0.415, -0.03, 0.61),
            (APPEAR, 0.69, 0.568, -0.90, 0.08),
            (2.29, 0.465, 0.396, 0.02, 0.02),
            (WAVE, 0.50, 0.402, 0, 0),
        ]
    else:
        keys = [
            (0, -0.06, 0.90, 1.06, -0.39),
            (0.56, 0.383, 0.539, 0.48, -0.86),
            (1.14, 0.682, 0.146, 0.54, 0.08),
            (1.46, 0.798, 0.369, -0.04, 1.13),
            (APPEAR, 0.666, 0.605, -0.60, 0.13),
            (2.29, 0.48, 0.328, 0.02, 0.04),
            (WAVE, 0.5, 0.354, 0, 0),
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
    if t < 0 or t >= APPEAR + 0.78:
        return
    approach = smooth(t, 0.56, APPEAR + 0.24)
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
        born = i * 0.013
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
    arrive = smooth(t, APPEAR, 2.37)
    x, y = flight(t, w, h)
    full = 868 if w < h else 584
    size = mix(52, full, arrive)
    ground = h * (0.402 if w < h else 0.354) + full * 187 / 343
    glow(c, w / 2, ground + 2, size * 0.55, size * 0.065, AMBER, 0.27 * arrive)
    light = smooth(t, APPEAR, 2.03)
    glow(c, x, y + size * 0.09, size * 1.2, size * 1.2, AMBER, 0.12 * light)
    glow(c, x, y + size * 0.1, size * 0.61, size * 0.63, FIRE, 0.27 * light)
    for i in range(20):
        start = 2.11 + i % 4 * 0.038
        k = (t - start) / (1.2 + 0.12 * (i % 5))
        if not 0 < k < 1:
            continue
        angle = i * (2 * pi / 20) + 0.07 * sin(i)
        distance = size * (0.21 + (0.49 + 0.061 * (i % 3)) * (2 - k) * k)
        px, py = x + distance * cos(angle), y + distance * sin(angle) * 0.86 + size * (0.23 * k * k - 0.18 * k)
        glint(c, px, py, size * (0.017 + i % 3 * 0.008) * (1 - k), HONEY if i % 2 else STAR, 1 - k)
    for i, (sx, sy) in enumerate([(-0.49, -0.23), (0.46, -0.36), (0.55, 0.07), (-0.55, 0.16)]):
        strength = (0.67 + 0.33 * sin(5.3 * t + i * 2.7)) * smooth(t, 2.68, 3.48) * (1 - smooth(t, 4.8, 7.4))
        glint(c, x + size * sx, y + size * sy, size * 0.042 * strength, HONEY if i % 2 else GLINT, strength)
    mo = load_image(art, "spark", round((t - APPEAR) * FPS))
    draw_image(c, mo, x, y, size * 480 / 343, smooth(t, APPEAR, APPEAR + 0.10))


@lru_cache(maxsize=2)
def face(weight):
    path = ROOT / f"app/src/main/res/font/nunito_{weight}.ttf"
    return skia.Typeface.MakeFromFile(str(path))


def line(c, text, x, y, size, alpha, *, ink=PAPER, weight="extrabold", tracking=-0.022):
    if alpha <= 0:
        return
    font = skia.Font(face(weight), size)
    font.setHinting(skia.FontHinting.kNone)
    font.setLinearMetrics(True)
    font.setSubpixel(True)
    widths = font.getWidths(font.textToGlyphs(text))
    positions = np.cumsum([0.0] + [n + tracking * size for n in widths[:-1]])
    positions -= (positions[-1] + widths[-1]) / 2
    blob = skia.TextBlob.MakeFromPosTextH(text, positions, 0, font)
    c.drawTextBlob(blob, x, y, paint(ink, alpha))


def lettering(c, t, w, h):
    # The name has one position for the whole shot. Even Mo’s feet clear its ascenders.
    upright = w < h
    appear = smooth(t, 2.50, 3.09)
    line(c, "Momentum", w / 2, 1425 if upright else 901, 172 if upright else 194, appear, tracking=-0.044)
    line(
        c,
        "Your routines keep Mo warm.",
        w / 2,
        1525 if upright else 994,
        59 if upright else 56,
        smooth(t, 3.06, 3.62),
        ink=HONEY,
        weight="semibold",
    )


class Film:
    def __init__(self, art, width, height, edit):
        self.edit = edit
        self.art, self.w, self.h = art, width, height
        self.design = (1080, 1920) if width < height else (1920, 1080)
        self.sky = Sky(*self.design)
        info = skia.ImageInfo.Make(width, height, skia.ColorType.kRGBA_F16_ColorType, skia.AlphaType.kPremul_AlphaType)
        self.surface = skia.Surface.MakeRaster(info)
        self.buff = np.empty((height, width, 4), np.float16)
        self.info = info
        self.grain = np.random.default_rng(42).random((height, width, 1), np.float32)

    def draw(self, c, t, w, h):
        walk = self.edit.walk_time(t)
        air = t - self.edit.launch
        launch = self.edit.walk_time(self.edit.launch)
        self.sky.draw(c, walk, air, launch)
        if air < 1.88:
            fade = smooth(air, 1.08, 1.88)
            if fade:
                c.saveLayer(None, skia.Paint(Alphaf=1 - fade))
            ascent(c, self.art, walk, w, h, air, launch)
            if fade:
                c.restore()
        trail(c, air, w, h)
        hero(c, self.art, air, w, h)
        lettering(c, air, w, h)

    def frame(self, t):
        w, h = self.design
        c = self.surface.getCanvas()
        c.save()
        c.scale(self.w / w, self.h / h)
        self.draw(c, t, w, h)
        c.restore()
        self.surface.readPixels(self.info, self.buff, self.w * 8, 0, 0)
        # One fixed grain pattern keeps the gradients free of bands without shimmer on the hold.
        rgb = self.buff[:, :, :3].astype(np.float32)
        rgb *= 255
        rgb += self.grain * 2.2 - 0.6
        return np.clip(rgb, 0, 255).astype(np.uint8)


def begin(film_class, *args):
    global film
    film = film_class(*args)


def drawn(index):
    return film.frame(index / FPS).tobytes()


def still(job):
    t, path = job
    rgba = np.dstack([film.frame(t), np.full((film.h, film.w), 255, np.uint8)])
    skia.Image.fromarray(rgba, skia.ColorType.kRGBA_8888_ColorType).save(str(path))


def soundtrack(path, edit):
    if path is None:
        return []
    with wave.open(str(path), "rb") as track:
        if track.getnframes() != edit.length * track.getframerate():
            raise ValueError(f"{path} must be exactly {edit.length} seconds long")
    return [
        "-i",
        str(path),
        "-map",
        "0:v:0",
        "-map",
        "1:a:0",
        "-c:a",
        "aac",
        "-b:a",
        "192k",
        "-ar",
        "48000",
        "-metadata:s:a:0",
        "language=eng",
    ]


def encode(path, w, h, frames, threads, audio):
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
        *audio,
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


def main(film_class=Film, *, edit=None, name="mo-story", description=__doc__):
    parser = argparse.ArgumentParser(description=description, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("pictures", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("--only", choices=["upright", "wide"])
    output = parser.add_mutually_exclusive_group()
    output.add_argument("--at", type=float, nargs="+", help="save these moments as pictures instead of a film")
    output.add_argument("--audio", type=Path, help="English narration and effects mixed as a PCM WAV")
    if edit is None:
        parser.add_argument("--short", action="store_true", help="15-second cut with a shorter lead-in")
    parser.add_argument("--name", default=name)
    parser.add_argument("--size", type=float, default=1.0, help="part of the full size, for a draft")
    parser.add_argument("--jobs", type=int, default=8, help="how many frames are drawn at once")
    args = parser.parse_args()
    if args.size < 0.01 or args.jobs < 1:
        parser.error("--size must be at least 0.01 and --jobs must be positive")
    if edit is None:
        edit = SHORT if args.short else STORY
    if args.at and not all(0 <= t < edit.length for t in args.at):
        parser.error("--at must be within the film")
    try:
        audio = soundtrack(args.audio, edit)
    except (OSError, EOFError, wave.Error, ValueError) as error:
        parser.error(f"--audio: {error}")
    if not args.at:
        check_stride(edit.walk_time(edit.launch + 1.88), FPS)
    args.out.mkdir(parents=True, exist_ok=True)
    for shape in [args.only] if args.only else ["upright", "wide"]:
        design = (1920, 1080) if shape == "wide" else (1080, 1920)
        w, h = (int(side * args.size) // 2 * 2 for side in design)
        with Pool(args.jobs, begin, (film_class, args.pictures, w, h, edit)) as pool:
            if args.at:
                pool.map(still, [(t, args.out / f"{args.name}-{shape}-{t:05.2f}.png") for t in args.at], chunksize=1)
            else:
                frames = pool.imap(drawn, range(edit.length * FPS), chunksize=1)
                encode(args.out / f"{args.name}-{shape}.mp4", w, h, frames, min(5, args.jobs), audio)


if __name__ == "__main__":
    main()

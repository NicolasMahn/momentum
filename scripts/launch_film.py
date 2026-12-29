#!/usr/bin/env python3
"""Put the launch video together, upright and wide, from pictures the app's own code has drawn.

    ANDROID_HOME=~/Android/Sdk ./gradlew :app:testDebugUnitTest --rerun --tests '*LaunchFilmTest*' \
        -Pmo.acts.out=<dir> -Pmo.acts.step=3 -Pmo.acts.font=1
    uv run --with pillow --with numpy --with imageio-ffmpeg scripts/launch_film.py <dir> <out>

`mo.acts.step` is the size of a picture in pixels to one unit of his box, and `mo.acts.font` draws
only every so many frames, for a draft. This script takes any of both.

Mo and the checklist row are the app's. The phone's home screen, the week and the touch are drawn
here, and nobody's records are in them. The film begins and ends on the same picture, so it loops.
"""

import argparse
import math
import subprocess
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path

import imageio_ffmpeg
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
FPS = 30
LENGTH = 15.0

# The app's own values: GeneratedPalette.kt and MoPalette.kt.
GROUND = (13, 24, 30)
SLATE, OUTLINE, ON_SURFACE, ON_VARIANT = (51, 69, 80), (97, 117, 129), (236, 243, 248), (172, 186, 195)
TEAL, TEAL_LEDGE, TEAL_INK = (15, 211, 195), (13, 158, 146), (0, 38, 34)
WARM_GLOW, WARM_MID, COIN = (106, 58, 14), (44, 26, 10), (255, 201, 40)

# His box in the pictures, in its own units, and the empty margin round it.
BOX_W, BOX_H, SIDE, TOP, FLOOR = 320, 432, 160, 110, 426

# When each picture of him takes over from the last, in seconds of the film, and how tall his body is in it.
CLIPS = [("blazing", 0.0, 343.0), ("steady", 3.9, 291.5), ("dimming", 5.5, 205.8), ("cold", 7.3, 171.5), ("flare", 10.75, 343.0), ("again", 14.2, 343.0)]
CHANGES = 0.3
NAME, LINE = "Momentum", "a tiny flame who judges you"
TICK = 10.6
# Monday is kept, Tuesday to Friday are not, Saturday is.
DAY_BEGINS = [0.0, 2.2, 3.9, 5.5, 7.3, 9.1]


def ease(x):
    x = min(max(x, 0.0), 1.0)
    return x * x * (3 - 2 * x)


def ramp(t, start, seconds):
    return ease((t - start) / seconds)


def font(weight, size):
    return ImageFont.truetype(str(ROOT / f"app/src/main/res/font/nunito_{weight}.ttf"), int(size))


def faded(picture, alpha):
    if alpha >= 1:
        return picture
    picture = picture.copy()
    picture.putalpha(picture.getchannel("A").point(lambda a: int(a * alpha)))
    return picture


class Film:
    def __init__(self, pictures, wide):
        self.dir, self.wide = pictures, wide
        self.w, self.h = (1920, 1080) if wide else (1080, 1920)
        # Pixels to a unit of his box while he has the stage, where his feet are, and the week's middle.
        self.unit, self.feet, self.week_at = (2.25, (560, 930), (1400, 540)) if wide else (2.85, (540, 1290), (540, 1530))

    # ---- Mo

    @lru_cache(maxsize=12)
    def picture(self, clip, frame):
        found = self.frames(clip)
        at = max((f for f in found if f <= frame), default=found[0])
        return Image.open(self.dir / ("wide" if self.wide else "upright") / clip / f"{at:04d}.png").convert("RGBA")

    @lru_cache(maxsize=None)
    def frames(self, clip):
        return sorted(int(p.stem) for p in (self.dir / ("wide" if self.wide else "upright") / clip).glob("*.png"))

    def mo(self, canvas, t, unit, feet):
        index = max(i for i, clip in enumerate(CLIPS) if clip[1] <= t)
        name, start, tall = CLIPS[index]
        change = (t - start) / CHANGES
        if index == 0 or change >= 1:
            self.place(canvas, self.picture(name, round((t - start) * FPS)), unit, feet)
            return
        # The next body comes up through him from the ground while both are drawn equally tall.
        before, began, was = CLIPS[index - 1]
        amount = ease(change)
        height = was + (tall - was) * amount
        old = self.layer(canvas.size, self.picture(before, round((t - began) * FPS)), unit * height / was, feet)
        new = self.layer(canvas.size, self.picture(name, round((t - start) * FPS)), unit * height / tall, feet)
        rows = np.arange(canvas.height)[:, None]
        edge = feet[1] - (height * 1.35 * amount * 1.2 - 40) * unit
        mask = np.clip((rows - edge) / (14 * unit) + 0.5, 0, 1)
        a, b = np.asarray(old, float), np.asarray(new, float)
        pa, pb = a[..., 3:] / 255 * (1 - mask[..., None]), b[..., 3:] / 255 * mask[..., None]
        alpha = pa + pb
        colour = (a[..., :3] * pa + b[..., :3] * pb) / np.maximum(alpha, 1e-6)
        canvas.alpha_composite(Image.fromarray(np.dstack([colour, alpha * 255]).astype("uint8"), "RGBA"))

    def layer(self, size, picture, unit, feet):
        layer = Image.new("RGBA", size)
        self.place(layer, picture, unit, feet)
        return layer

    @staticmethod
    def place(canvas, picture, unit, feet):
        native = picture.width / (BOX_W + 2 * SIDE)
        ratio = unit / native
        # Taken from the picture at the exact place, so a slow move does not go in steps of a pixel.
        left, top = feet[0] - (SIDE + BOX_W / 2) * unit, feet[1] - (TOP + FLOOR) * unit
        x, y = math.floor(left), math.floor(top)
        w, h = math.ceil(picture.width * ratio) + 2, math.ceil(picture.height * ratio) + 2
        source = picture if ratio > 0.55 else picture.reduce(max(1, int(1 / ratio)))
        r = source.width / picture.width
        moved = source.transform((w, h), Image.Transform.AFFINE, (r / ratio, 0, (x - left) * r / ratio, 0, r / ratio, (y - top) * r / ratio), Image.Resampling.BICUBIC)
        box = (max(0, x), max(0, y), min(canvas.width, x + w), min(canvas.height, y + h))
        if box[0] < box[2] and box[1] < box[3]:
            canvas.alpha_composite(moved.crop((box[0] - x, box[1] - y, box[2] - x, box[3] - y)), box[:2])

    # ---- the phone's home screen

    @lru_cache(maxsize=1)
    def home(self):
        """Icons of no app in particular round the place where he stands, at twice the size. Returns the picture and his unit and feet in it."""
        w, h = (1080, 1920)
        s = 2
        picture = Image.new("RGBA", (w * s, h * s))
        draw = ImageDraw.Draw(picture)
        draw.text((w * s / 2, 300 * s), "9:41", font=font("extrabold", 190 * s), fill=ON_SURFACE, anchor="mm")
        dull = [(47, 66, 80), (58, 60, 84), (44, 72, 72), (70, 62, 66), (52, 62, 92), (42, 74, 84), (66, 58, 80), (60, 70, 66)]

        def icon(x, y, colour, glyph):
            r = 74
            draw.rounded_rectangle([(x - r) * s, (y - r) * s, (x + r) * s, (y + r) * s], 46 * s, fill=colour)
            ink = tuple(min(255, c + 62) for c in colour)
            if glyph == 0:
                draw.ellipse([(x - 30) * s, (y - 30) * s, (x + 30) * s, (y + 30) * s], outline=ink, width=11 * s)
            elif glyph == 1:
                for k in (-22, 0, 22):
                    draw.line([(x - 30) * s, (y + k) * s, (x + 30) * s, (y + k) * s], fill=ink, width=10 * s)
            elif glyph == 2:
                draw.polygon([((x - 18) * s, (y - 28) * s), ((x - 18) * s, (y + 28) * s), ((x + 30) * s, y * s)], fill=ink)
            else:
                draw.rounded_rectangle([(x - 30) * s, (y - 22) * s, (x + 30) * s, (y + 22) * s], 10 * s, outline=ink, width=10 * s)

        columns = [165, 415, 665, 915]
        for k, (x, y) in enumerate([(165, 590), (165, 830), (915, 590), (915, 830), *((x, 1130) for x in columns), *((x, 1370) for x in columns), *((x, 1700) for x in columns)]):
            icon(x, y, dull[(k * 3) % 8], (k * 7 + k // 4) % 4)
        return picture, 1.13, (540, 925)

    def draw_home(self, canvas, near, t):
        """[near] is 0 with all of the phone in sight and 1 with him on the stage. Returns where he stands and how large."""
        picture, unit, feet = self.home()
        shown = 0.92 if self.wide else 1.0
        base = self.h / 1920 * shown
        if self.wide:
            middle = (960, 540)
            origin = (middle[0] - 540 * base, middle[1] - 960 * base)
        else:
            origin = (0, 0)
        far_unit, far_feet = unit * base, (origin[0] + feet[0] * base, origin[1] + feet[1] * base)
        now_unit = far_unit * (self.unit / far_unit) ** near
        # What he passes on his way in is a function of his size, so the move is one move and not two.
        way = (now_unit - far_unit) / (self.unit - far_unit)
        now = tuple(a + (b - a) * way for a, b in zip(far_feet, self.feet))
        alpha = 1 - ease(near / 0.75)
        if alpha > 0:
            zoom = now_unit / unit
            left, top = now[0] - feet[0] * zoom, now[1] - feet[1] * zoom
            k = 2 / zoom
            canvas.alpha_composite(faded(picture.transform(canvas.size, Image.Transform.AFFINE, (k, 0, -left * k, 0, k, -top * k), Image.Resampling.BICUBIC), alpha))
            if self.wide:
                ImageDraw.Draw(canvas).rounded_rectangle([left, top, left + 1080 * zoom, top + 1920 * zoom], 90 * zoom, outline=(*SLATE, int(255 * alpha)), width=max(2, int(9 * zoom)))
        return now_unit, now

    # ---- the week and the task

    def week(self, canvas, t, alpha):
        if alpha <= 0:
            return
        s = 3
        cell, gap = (88, 14) if self.wide else (112, 16)
        total = 7 * cell + 6 * gap
        strip = Image.new("RGBA", ((total + 40) * s, (cell + 100) * s))
        draw = ImageDraw.Draw(strip)
        today = sum(1 for begins in DAY_BEGINS if begins <= t) - 1
        for day, letter in enumerate("MTWTFSS"):
            x, y = 20 + day * (cell + gap), 60
            kept = ramp(t, 1.55, 0.12) if day == 0 else 0
            grow = 1 + (0.16 * math.sin(math.pi * min(max((t - 1.55) / 0.3, 0), 1)) if day == 0 else 0)
            if day == 5:
                kept = ramp(t, TICK, 0.12)
            half = cell / 2 * grow
            cx, cy = x + cell / 2, y + cell / 2
            box = [(cx - half) * s, (cy - half) * s, (cx + half) * s, (cy + half) * s]
            to_come = day > today
            face = tuple(int(a + (b - a) * kept) for a, b in zip(SLATE, TEAL)) + (70 if to_come else 255,)
            if kept > 0:
                draw.rounded_rectangle([box[0], box[1] + 8 * s, box[2], box[3] + 8 * s], cell * 0.2 * s, fill=(*TEAL_LEDGE, int(255 * kept)))
            draw.rounded_rectangle(box, cell * 0.2 * s, fill=face, outline=None if to_come else (*OUTLINE, int(255 * (1 - kept))), width=2 * s)
            if kept > 0.3:
                draw.line([((cx + a * cell) * s, (cy + b * cell) * s) for a, b in ((-0.22, 0.02), (-0.06, 0.18), (0.24, -0.16))], fill=TEAL_INK, width=int(cell * 0.1 * s), joint="curve")
            if day == today:
                draw.rounded_rectangle([box[0] - 7 * s, box[1] - 7 * s, box[2] + 7 * s, box[3] + (15 if kept > 0.5 else 7) * s], cell * 0.26 * s, outline=ON_SURFACE, width=4 * s)
            draw.text((cx * s, 22 * s), letter, font=font("extrabold", 34 * s), fill=(*(ON_SURFACE if day == today else ON_VARIANT), 110 if to_come else 255), anchor="mm")
        strip = strip.resize((strip.width // s, strip.height // s), Image.Resampling.LANCZOS)
        canvas.alpha_composite(faded(strip, alpha), (int(self.week_at[0] - strip.width / 2), int(self.week_at[1] - 60 - cell / 2)))

    def task(self, canvas, t):
        alpha = ramp(t, 9.25, 0.3) * (1 - ramp(t, 11.15, 0.25))
        if alpha <= 0:
            return
        # The row's own pictures begin 7 frames before the finger lets go, which is when it is ticked.
        frame = min(max(round((t - TICK) * FPS) + 7, 0), 29)
        row = Image.open(self.dir / "row" / f"{frame:04d}.png").convert("RGBA")
        k = 0.8 if self.wide else 0.98
        row = row.resize((int(row.width * k), int(row.height * k)), Image.Resampling.LANCZOS)
        drawn = Image.open(self.dir / "row" / "0000.png").convert("RGBA").getchannel("A").point(lambda a: 255 * (a > 40)).getbbox()
        x = int(self.week_at[0] - (drawn[0] + drawn[2]) / 2 * k)
        y = int(self.week_at[1] + (70 if self.wide else 75) + 60 * (1 - ramp(t, 9.25, 0.35)))
        canvas.alpha_composite(faded(row, alpha), (x, y))
        # The touch: a soft disc that comes down on the box and lets go.
        touch = ramp(t, TICK - 0.42, 0.25) * (1 - ramp(t, TICK + 0.06, 0.22))
        if touch > 0:
            at = (x + (drawn[0] + 56) * k, y + row.height / 2)
            radius = 78 * k * (1.5 - 0.5 * ramp(t, TICK - 0.42, 0.3))
            layer = Image.new("RGBA", canvas.size)
            ImageDraw.Draw(layer).ellipse([at[0] - radius, at[1] - radius, at[0] + radius, at[1] + radius], fill=(255, 255, 255, int(80 * touch)), outline=(255, 255, 255, int(170 * touch)), width=4)
            canvas.alpha_composite(layer)

    def words(self, canvas, t):
        """The only words of the film, said while he looks at you."""
        for text, weight, size, below, starts in ((NAME, "extrabold", 124, 0, 12.6), (LINE, "semibold", 54, 112, 12.8)):
            alpha = ramp(t, starts, 0.25) * (1 - ramp(t, 14.05, 0.2))
            if alpha > 0:
                layer = Image.new("RGBA", canvas.size)
                at = (self.week_at[0], self.week_at[1] - 30 + below + 24 * (1 - ramp(t, starts, 0.3)))
                ImageDraw.Draw(layer).text(at, text, font=font(weight, size), fill=(*(ON_SURFACE if below == 0 else ON_VARIANT), int(255 * alpha)), anchor="mm")
                canvas.alpha_composite(layer)

    # ---- the light of the stage he comes back on

    @lru_cache(maxsize=1)
    def glow(self):
        """The app's warm stage, gone before it reaches an edge, so the film's ground is the page's."""
        y, x = np.mgrid[0:self.h, 0:self.w]
        middle = (self.feet[0], self.feet[1] - 170 * self.unit)
        reach = 0.98 * min(self.w - middle[0], middle[0]) if not self.wide else 620
        far = np.clip(np.hypot(x - middle[0], y - middle[1]) / reach, 0, 1)
        out = np.where(far < 0.5, far / 0.5, 1)[..., None]
        colour = np.array(WARM_GLOW) * (1 - out) + np.array(WARM_MID) * out
        alpha = (1 - far) ** 0.8
        return Image.fromarray(np.dstack([colour, alpha * 255]).astype("uint8"), "RGBA")

    def frame(self, t):
        canvas = Image.new("RGBA", (self.w, self.h), GROUND)
        coming, leaving = ramp(t, 0.45, 0.75), ramp(t, 14.1, 0.6)
        near = coming * (1 - leaving)
        warm = ramp(t, 10.95, 0.35) * (1 - ramp(t, 13.6, 0.6))
        if warm > 0:
            canvas.alpha_composite(faded(self.glow(), warm))
        unit, feet = self.draw_home(canvas, near, t) if near < 1 else (self.unit, self.feet)
        # The camera creeps up on him while he is small and grey, and is back in time for the leap.
        creep = 1 + 0.32 * ramp(t, 7.5, 2.6) * (1 - ramp(t, 10.75, 0.3))
        self.week(canvas, t, ramp(t, 1.1, 0.3) * (1 - ramp(t, 12.3, 0.3)))
        self.task(canvas, t)
        self.words(canvas, t)
        self.mo(canvas, t, unit * creep, feet)
        return canvas.convert("RGB")


def begin(pictures, wide):
    global film
    film = Film(pictures, wide)


def drawn(index):
    return film.frame(index / FPS).tobytes()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("pictures", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("--only", choices=["upright", "wide"])
    parser.add_argument("--at", type=float, nargs="+", help="save these moments as pictures instead of a film")
    parser.add_argument("--name", default="mo-launch")
    parser.add_argument("--jobs", type=int, default=6, help="how many frames are drawn at once")
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    for shape in [args.only] if args.only else ["upright", "wide"]:
        film = Film(args.pictures, shape == "wide")
        if args.at:
            for t in args.at:
                film.frame(t).save(args.out / f"{args.name}-{shape}-{t:05.2f}.png")
            continue
        encoder = subprocess.Popen(
            [imageio_ffmpeg.get_ffmpeg_exe(), "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{film.w}x{film.h}", "-r", str(FPS), "-i", "-",
             "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-preset", "slow", "-crf", "17", "-pix_fmt", "yuv420p",
             "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", str(args.out / f"{args.name}-{shape}.mp4")],
            stdin=subprocess.PIPE,
        )
        with Pool(args.jobs, begin, (args.pictures, shape == "wide")) as pool:
            for frame in pool.imap(drawn, range(int(LENGTH * FPS)), chunksize=5):
                encoder.stdin.write(frame)
        encoder.stdin.close()
        if encoder.wait():
            raise SystemExit("ffmpeg failed")
        print(args.out / f"{args.name}-{shape}.mp4")


if __name__ == "__main__":
    main()

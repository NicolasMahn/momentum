#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.11"
# dependencies = ["pillow", "numpy", "imageio-ffmpeg"]
# ///
"""Mo's part in the website's front page: one film the page jumps about in, and a still of him.

    scripts/website_film.py                       draw him, and put film and still into the website
    scripts/website_film.py --pictures <dir>      the same from pictures that are already drawn

`WebsiteFilmTest` draws him with the app's own code, which takes a few minutes. This script turns
the pictures into `docs/store/website/home/mo/` and prints where the parts of the film begin; those
seconds are `FILM` in `docs/store/website/home/story.js`.

    neglect   he burns, is left alone, judges, sulks and goes grey
    wait      grey, looking at you and at the day; it loops without a seam
    revive    the day is ticked, he bursts into flame; its end is the beginning of `neglect`
    company   in the corner of the page he watches what goes by; it loops, and begins as `neglect` does

No film format carries transparency in every browser, so each picture holds him twice: his colours
above, already multiplied by how solid he is, and how solid he is below. The page's shader puts the
two together.
"""

import argparse
import json
import math
import subprocess
import sys
import tempfile
from concurrent.futures import ProcessPoolExecutor
from functools import lru_cache, partial
from pathlib import Path

import imageio_ffmpeg
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "docs/store/website/home/mo"
FPS = 30
SIZE = (880, 1030)

# His box in the pictures, in its own units, and the empty margin round it, as WebsiteFilmTest has them.
BOX_W, SIDE, TOP, FLOOR = 320, 80, 110, 426
UNIT = SIZE[0] / (BOX_W + 2 * SIDE)
FEET = ((SIDE + BOX_W / 2) * UNIT, (TOP + FLOOR) * UNIT)

# He goes grey, and the day is ticked at TICK. When each picture of him takes over from the last, in
# seconds, and how tall his body is in it. He is back at the first when the two poses are most alike.
TICK = 10.6
CLIPS = [("blazing", 0.0, 343.0), ("steady", 3.9, 291.5), ("dimming", 5.5, 205.8), ("cold", 7.3, 171.5), ("flare", 10.75, 343.0), ("again", 14.05, 343.0)]
CHANGES = 0.3
COLD, AGAIN = CLIPS[3][1], CLIPS[5][1]

# The parts of the film in pictures. A loop goes on for a moment past its end, for a browser that
# notices the end late, and the pictures at its SEAM run into each other.
NEGLECT = 230
WAIT = 96
SPARE = 8
SEAM = 10
REVIVE = round((AGAIN + 0.5 - TICK) * FPS)
COMPANY = round(4.75 * FPS)
COUNT = NEGLECT + WAIT + SPARE + REVIVE + COMPANY + SPARE
WAIT_FROM, REVIVE_FROM = NEGLECT, NEGLECT + WAIT + SPARE
COMPANY_FROM = REVIVE_FROM + REVIVE
# A leap for somebody who ticks while he still burns: past the moment his body changes.
LEAP_FROM = REVIVE_FROM + 15


def ease(x):
    x = min(max(x, 0.0), 1.0)
    return x * x * (3 - 2 * x)


class Film:
    def __init__(self, pictures):
        self.dir = pictures

    @lru_cache(maxsize=12)
    def picture(self, clip, frame):
        return Image.open(self.dir / clip / f"{frame:04d}.png").convert("RGBA")

    def at(self, t):
        """He at a moment of the week, one body turning into the next."""
        index = max(i for i, clip in enumerate(CLIPS) if clip[1] <= t)
        name, start, tall = CLIPS[index]
        change = (t - start) / CHANGES
        now = self.picture(name, round((t - start) * FPS))
        if index == 0 or change >= 1:
            return placed(now)
        # The next body comes up through him from the ground while both are drawn equally tall.
        before, began, was = CLIPS[index - 1]
        amount = ease(change)
        height = was + (tall - was) * amount
        old = placed(self.picture(before, round((t - began) * FPS)), height / was)
        new = placed(now, height / tall)
        rows = np.arange(SIZE[1])[:, None]
        edge = FEET[1] - (height * 1.35 * amount * 1.2 - 40) * UNIT
        mask = np.clip((rows - edge) / (50 * UNIT) + 0.5, 0, 1)[..., None]
        a, b = np.asarray(old, float), np.asarray(new, float)
        pa, pb = a[..., 3:] / 255 * (1 - mask), b[..., 3:] / 255 * mask
        alpha = pa + pb
        colour = (a[..., :3] * pa + b[..., :3] * pb) / np.maximum(alpha, 1e-6)
        return Image.fromarray(np.dstack([colour, alpha * 255]).astype("uint8"), "RGBA")

    def acted(self, clip, frame):
        return solid(placed(self.picture(clip, frame)))

    def frame(self, index):
        if index < WAIT_FROM:
            return solid(self.at(index / FPS))
        if index < REVIVE_FROM:
            # Its last pictures turn into the ones before its first.
            index = (index - WAIT_FROM) % WAIT
            begins = NEGLECT - round(COLD * FPS)
            into = max(0, (index - (WAIT - SEAM) + 1) / (SEAM + 1))
            here = self.acted("waiting", begins + index)
            return here * (1 - into) + self.acted("waiting", begins + index - WAIT) * into if into else here
        if index < COMPANY_FROM:
            return solid(self.at(TICK + (index - REVIVE_FROM) / FPS))
        # This one is drawn from its own beginning, so its first pictures come out of the ones after its last.
        index = (index - COMPANY_FROM) % COMPANY
        into = (index + 1) / (SEAM + 1)
        here = self.acted("company", index)
        return here if into >= 1 else here * into + self.acted("company", COMPANY + index) * (1 - into)


def placed(picture, grown=1.0):
    """The picture on the film's canvas, his feet where they belong and he [grown] times his size."""
    canvas = Image.new("RGBA", SIZE)
    unit = UNIT * grown
    ratio = unit * (BOX_W + 2 * SIDE) / picture.width
    left, top = FEET[0] - (SIDE + BOX_W / 2) * unit, FEET[1] - (TOP + FLOOR) * unit
    x, y = math.floor(left), math.floor(top)
    w, h = math.ceil(picture.width * ratio) + 2, math.ceil(picture.height * ratio) + 2
    source = picture if ratio > 0.55 else picture.reduce(max(1, int(1 / ratio)))
    r = source.width / picture.width
    moved = source.transform((w, h), Image.Transform.AFFINE, (r / ratio, 0, (x - left) * r / ratio, 0, r / ratio, (y - top) * r / ratio), Image.Resampling.BICUBIC)
    box = (max(0, x), max(0, y), min(canvas.width, x + w), min(canvas.height, y + h))
    canvas.alpha_composite(moved.crop((box[0] - x, box[1] - y, box[2] - x, box[3] - y)), box[:2])
    return canvas


def solid(picture):
    """His colours multiplied by how solid he is, and that, from 0 to 1."""
    a = np.asarray(picture, float) / 255
    return np.dstack([a[..., :3] * a[..., 3:], a[..., 3]])


def drawn(pictures, indices):
    film = Film(pictures)
    out = []
    for index in indices:
        a = film.frame(index)
        out.append((np.vstack([a[..., :3], np.repeat(a[..., 3:], 3, axis=2)]) * 255 + 0.5).astype("uint8").tobytes())
    return out


def draw(pictures):
    gradle = [str(ROOT / "gradlew"), "-q", ":app:testDebugUnitTest", "--rerun", "--tests", "*WebsiteFilmTest", f"-Pmo.acts.out={pictures}"]
    if subprocess.run(gradle, cwd=ROOT).returncode:
        sys.exit(f"drawing failed; the test report is in {ROOT / 'app/build/reports/tests'}")


def encode(pictures, out, workers):
    # The page jumps to these, so each can be shown without the ones before it.
    keys = "expr:" + "+".join(f"eq(n,{at})" for at in (0, WAIT_FROM, REVIVE_FROM, LEAP_FROM, COMPANY_FROM))
    encoder = subprocess.Popen(
        [imageio_ffmpeg.get_ffmpeg_exe(), "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{SIZE[0]}x{SIZE[1] * 2}", "-r", str(FPS), "-i", "-",
         "-vf", "scale=out_color_matrix=bt709:out_range=tv,setparams=colorspace=bt709:color_primaries=bt709:color_trc=bt709:range=tv", "-c:v", "libx264", "-preset", "slow", "-crf", "23", "-pix_fmt", "yuv420p", "-threads", "6",
         "-force_key_frames", keys, "-movflags", "+faststart", str(out)],
        stdin=subprocess.PIPE,
    )
    parts = [range(start, min(start + 12, COUNT)) for start in range(0, COUNT, 12)]
    with ProcessPoolExecutor(workers) as pool:
        for frames in pool.map(partial(drawn, pictures), parts):
            for frame in frames:
                encoder.stdin.write(frame)
    encoder.stdin.close()
    if encoder.wait():
        sys.exit("ffmpeg failed")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--pictures", type=Path, help="pictures WebsiteFilmTest has drawn before")
    parser.add_argument("--out", type=Path, default=OUT)
    parser.add_argument("--workers", type=int, default=8)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as fresh:
        pictures = args.pictures or Path(fresh)
        if not args.pictures:
            draw(pictures)
        args.out.mkdir(parents=True, exist_ok=True)
        Film(pictures).at(0).save(args.out / "mo.webp", quality=88)
        encode(pictures, args.out / "mo.mp4", args.workers)
    parts = {"wait": WAIT_FROM, "waitEnds": WAIT_FROM + WAIT, "revive": REVIVE_FROM, "leap": LEAP_FROM, "company": COMPANY_FROM, "companyEnds": COMPANY_FROM + COMPANY}
    # In the middle of each picture: a browser that rounds a little down would show the one before.
    print(json.dumps({name: round((at + 0.5) / FPS, 4) for name, at in parts.items()}))


if __name__ == "__main__":
    main()

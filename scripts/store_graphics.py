#!/usr/bin/env python3
"""The pictures Momentum's Google Play listing needs, drawn from the app's own parts.

Mo is drawn by the app's own code, the colours are the app's, the type is the app's Nunito, so the
store cannot show a Momentum the app does not have. Sizes are Play's.

    scripts/store_graphics.py icon <directory>                  icon.png, 512 x 512
    scripts/store_graphics.py feature <stills> <directory>      <language>/feature-graphic.png, 1024 x 500
    scripts/store_graphics.py screenshots <raw> <directory>     <language>/NN-name.png, 1080 x 1920
    scripts/store_graphics.py film <raw> <directory>            <language>/preview.mp4, 1080 x 1920

`<stills>` is what `scripts/mo_acts.py stills` draws: Mo's looks, large and on nothing.

`screenshots` frames full-screen shots of the debug build, taken with made-up data and never from
anyone's records. The debug gallery's "Store picture" buttons fill the app: `hot`, `cold` and
`forgiven` have one each, `rekindled` is the cold one after a finished task, and `workout` and
`statistics` are screens of the hot one. It expects `<raw>/<language>/NN-name.png` and puts each
under the caption that `CAPTIONS` holds for its name.

`film` cuts recordings of the debug build into the video Play shows in front of the screenshots,
under the same captions. `<raw>/film.json` names the cuts, in order, for each language:
`{"en": [["hot", "en-hot.mp4", 0.5, 3.0], ...]}`, each a caption's name, a recording or a still beside
it, where the cut starts and how many seconds it lasts. The captions `done` and `open` are the banner's. Play wants
at least four fifths of the video to be the app itself, and plays only its first 30 seconds unasked.

The pictures are drawn by Chrome without a window, which has to be installed. They are not kept
in the repository: draw them again when the app or a caption changes.
"""

import argparse
import html
import json
import re
import shutil
import struct
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import website

FONTS = website.RESOURCES / "font"
CHROME = ("google-chrome", "chromium", "chromium-browser")
# How much of a shot's height the status bar takes on the test emulator.
STATUS_BAR = 0.05
# The app's part of a framed picture, inside the border: left, top, width and height.
SCREEN = (87, 352, 906, 1568)
# Android's recorder darkens what is nearly black, which would leave the app's ground darker than the
# frame around it. This lifts it back to what a screenshot shows.
LIFT = "format=rgb24,lutrgb=" + ":".join(f"{channel}='val+max(0,4*(1-val/64))'" for channel in "rgb")

# The banner's two halves, over a delighted Mo and a sad one. It has to be funny to someone who has
# never heard of him. The preview video ends on the same two lines.
LINES = {"en": ("All habits ticked.", "“I’ll do it tomorrow.”"), "de": ("Alles abgehakt.", "„Mach ich morgen.“")}

# What each screenshot says above the screen, in the order of the page: first Mo's story, then the
# tools. Play allows no "best", "free" or "new" here, no call to action, and at most a fifth of the
# picture for words.
CAPTIONS = {
    "en": {
        "hot": "Keep going, and Mo burns",
        "cold": "Slack off, and he goes cold",
        "rekindled": "One task warms him up again",
        "forgiven": "Bad day? A freeze saves your streak",
        "workout": "Workouts, one exercise at a time",
        "statistics": "See what keeping at it does",
    },
    "de": {
        "hot": "Bleibst du dran, brennt Mo",
        "cold": "Lässt du nach, wird er kalt",
        "rekindled": "Eine Aufgabe wärmt ihn wieder",
        "forgiven": "Schlechter Tag? Ein Freeze rettet den Streak",
        "workout": "Training, eine Übung nach der anderen",
        "statistics": "Sieh, was Dranbleiben bringt",
    },
}

# The ground behind each screenshot, top to bottom, and its ink, by their names in colors.xml and
# MoPalette.kt. In a row of small pictures the colour tells Mo's story before anyone reads a word.
GROUNDS = {
    "hot": ("mo_icon_belly", "mo_icon_middle", "mo_icon_ink"),
    "cold": ("MoSlate", "MoSlateLedge", "mo_icon_eye"),
    "rekindled": ("mo_icon_middle", "MoSlateLedge", "mo_icon_ink"),
    "forgiven": ("mo_icon_ice_front", "mo_icon_ice_ledge", "mo_icon_background"),
    "workout": ("mo_icon_middle", "mo_icon_outer", "mo_icon_ink"),
    "statistics": ("mo_icon_belly", "mo_icon_middle", "mo_icon_ink"),
}


def mo(view):
    """Mo alone, cut to `view` of the launcher icon's 108-unit square."""
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{view}">{website.mo_figure()}</svg>'


def named_colors():
    """The app's named colours, those in resources and those only Mo's own palette has."""
    palette = (website.ROOT / "app/src/main/java/de/nicolasmahn/momentum/core/ui/theme/MoPalette.kt").read_text(encoding="utf-8")
    return website.app_colors() | {name: f"#{value}" for name, value in re.findall(r"val (\w+) = Color\(0xFF(\w{6})\)", palette)}


def sheet(body, style=""):
    colors = named_colors()
    faces = "".join(
        f'@font-face {{ font-family: Nunito; font-weight: {weight}; src: url("{(FONTS / file).as_uri()}"); }}'
        for weight, file in ((500, "nunito_medium.ttf"), (600, "nunito_semibold.ttf"), (800, "nunito_extrabold.ttf"))
    )
    return f"""<!doctype html>
<meta charset="utf-8">
<style>
{faces}
:root {{ --ground: {colors["mo_icon_background"]}; --middle: {colors["mo_icon_middle"]}; --belly: {colors["mo_icon_belly"]};
    --ink: {colors["mo_icon_ink"]}; --slate: {colors["MoSlateGloss"]}; --slate-deep: {colors["MoSlate"]}; --eye: {colors["mo_icon_eye"]}; }}
html, body {{ margin: 0; height: 100%; overflow: hidden; }}
body {{ background: {colors["mo_icon_background"]}; color: {colors["mo_icon_gloss"]}; font-family: Nunito, sans-serif; }}
{style}
</style>
{body}
"""


def draw(page, width, height, target):
    chrome = next((found for name in CHROME if (found := shutil.which(name))), None)
    if chrome is None:
        sys.exit(f"Drawing needs Chrome without a window; none of {', '.join(CHROME)} is installed.")
    target.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as directory:
        source = Path(directory) / "page.html"
        source.write_text(page, encoding="utf-8")
        subprocess.run(
            [
                chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars",
                "--force-device-scale-factor=1", f"--user-data-dir={directory}/profile",
                f"--window-size={width},{height}", f"--screenshot={target}", source.as_uri(),
            ],
            check=True, capture_output=True,
        )


def icon(directory):
    # The launcher shows the middle 72 units and Mo fills them. Play rounds the corners itself,
    # so the store icon shows 88 units and leaves him air on every side.
    page = sheet(mo("10 10 88 88"), "svg { display: block; width: 512px; height: 512px; }")
    draw(page, 512, 512, directory / "icon.png")
    print(directory / "icon.png")


def feature(stills, directory):
    # With a video on the page, Play lays its play button over the middle, so words and faces keep clear of it.
    style = """
body { background: linear-gradient(97deg, var(--belly) 0%, var(--middle) 50%, var(--slate) 50.15%, var(--slate-deep) 100%); }
img { position: absolute; }
.hot { height: 480px; left: 62px; bottom: -62px; }
.cold { height: 800px; right: -50px; bottom: -78px; }
p { position: absolute; top: 30px; margin: 0; width: 440px; text-align: center; font-size: 54px; line-height: 1; font-weight: 800; letter-spacing: -1.2px; }
p:lang(de) { font-size: 50px; }
.done { left: 32px; color: var(--ink); }
.open { right: 24px; color: var(--eye); }
"""
    for language, (done, not_done) in LINES.items():
        body = (
            f'<img class="hot" src="{(stills / "blazing.png").resolve().as_uri()}"><img class="cold" src="{(stills / "cold.png").resolve().as_uri()}">'
            f'<p class="done" lang="{language}">{html.escape(done)}</p><p class="open" lang="{language}">{html.escape(not_done)}</p>'
        )
        target = directory / language / "feature-graphic.png"
        draw(sheet(body, style), 1024, 500, target)
        print(target)


def size(png):
    """A PNG's width and height, read from its header."""
    with png.open("rb") as file:
        header = file.read(24)
    return struct.unpack(">II", header[16:24])


FRAME = """
body { display: flex; flex-direction: column; align-items: center; background: linear-gradient(var(--top), var(--bottom)); color: var(--ink); }
p { margin: 0; height: 340px; padding: 0 70px; box-sizing: border-box; display: flex; align-items: center; flex: none;
    text-align: center; font-size: 84px; line-height: 1.08; font-weight: 800; letter-spacing: -1.5px; text-wrap: balance; }
div { width: 930px; flex: none; overflow: hidden; border-radius: 64px; border: 12px solid var(--ground); background: var(--ground); box-sizing: border-box; min-height: 1700px; }
img { display: block; width: 100%; }
"""


def framed(caption, ground, picture=""):
    """The page of one screenshot: a caption over the app's screen, on the scene's own ground."""
    top, bottom, ink = (named_colors()[color] for color in GROUNDS[ground])
    colors = f"body {{ --top: {top}; --bottom: {bottom}; --ink: {ink}; }}"
    return sheet(f"<p>{html.escape(caption)}</p><div>{picture}</div>", FRAME + colors)


def caption_of(language, name, source):
    caption = CAPTIONS.get(language, {}).get(name)
    if caption is None:
        sys.exit(f"{source} has no caption: add '{name}' for '{language}' to CAPTIONS.")
    return caption


def screenshots(raw, directory):
    shots = sorted(raw.glob("*/*.png"))
    if not shots:
        sys.exit(f"No screenshots in {raw}: expected <language>/NN-name.png.")
    for shot in shots:
        language, name = shot.parent.name, shot.stem.split("-", 1)[-1]
        width, height = size(shot)
        # The status bar shows the device's clock and icons, so the frame starts under it.
        hidden = round(height * STATUS_BAR)
        picture = f'<img style="margin-top: -{hidden / width:.4%}" src="{shot.resolve().as_uri()}">'
        draw(framed(caption_of(language, name, shot), name, picture), 1080, 1920, directory / language / shot.name)
        print(directory / language / shot.name)


def film(raw, directory):
    plan = json.loads((raw / "film.json").read_text(encoding="utf-8"))
    _, _, width, height = SCREEN
    for language, cuts in plan.items():
        with tempfile.TemporaryDirectory() as made:
            made = Path(made)
            # White where the app shows: its upper corners are round and it runs off the bottom.
            mask = made / "mask.png"
            draw(sheet("<div></div>", f"body {{ background: black; }} div {{ background: white; height: {height + 200}px; border-radius: 52px; }}"),
                 width, height, mask)
            pieces = [made / f"{number:02}.mp4" for number in range(len(cuts))]
            with ThreadPoolExecutor(max_workers=4) as workers:
                list(workers.map(lambda piece, cut: film_cut(raw, language, cut, mask, piece), pieces, cuts))
            listing = made / "pieces.txt"
            listing.write_text("".join(f"file '{piece}'\n" for piece in pieces), encoding="utf-8")
            target = directory / language / "preview.mp4"
            target.parent.mkdir(parents=True, exist_ok=True)
            run_ffmpeg("-f", "concat", "-safe", "0", "-i", listing, "-c", "copy", "-movflags", "+faststart", target)
            print(target)


def film_cut(raw, language, cut, mask, target):
    name, source, start, seconds = cut
    left, top, width, height = SCREEN
    still = Path(source).suffix == ".png"
    ground = target.with_suffix(".png")
    if name in ("done", "open"):
        caption, scene = LINES[language][name == "open"], {"done": "hot", "open": "cold"}[name]
    else:
        caption, scene = caption_of(language, name, source), name
    draw(framed(caption, scene), 1080, 1920, ground)
    # A recording holds no frames while nothing moves, so it is cut only once the gaps are filled.
    app = "" if still else f"fps=60,trim=start={start},setpts=PTS-STARTPTS,{LIFT},"
    screen = (f"[1]{app}scale={width}:-2:flags=lanczos,crop={width}:{height}:0:ih*{STATUS_BAR},format=rgba[app];"
              "[2]format=gray[mask];[app][mask]alphamerge[screen];"
              f"[0][screen]overlay={left}:{top}:format=auto,format=yuv420p")
    loop = ["-loop", "1", "-framerate", "60"] if still else []
    run_ffmpeg("-loop", "1", "-framerate", "60", "-i", ground, *loop, "-i", raw / source, "-loop", "1", "-framerate", "60", "-i", mask,
               "-filter_complex", screen, "-t", seconds, "-r", "60", "-c:v", "libopenh264", "-b:v", "20M", "-threads", "4", target)


def run_ffmpeg(*arguments):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *map(str, arguments)], check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("icon").add_argument("directory", type=Path)
    banner = commands.add_parser("feature")
    banner.add_argument("stills", type=Path)
    banner.add_argument("directory", type=Path)
    framed = commands.add_parser("screenshots")
    framed.add_argument("raw", type=Path)
    framed.add_argument("directory", type=Path)
    filmed = commands.add_parser("film")
    filmed.add_argument("raw", type=Path)
    filmed.add_argument("directory", type=Path)
    arguments = parser.parse_args()
    if arguments.command == "icon":
        icon(arguments.directory)
    elif arguments.command == "feature":
        feature(arguments.stills, arguments.directory)
    elif arguments.command == "film":
        film(arguments.raw, arguments.directory)
    else:
        screenshots(arguments.raw, arguments.directory)


if __name__ == "__main__":
    main()

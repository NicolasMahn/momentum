#!/usr/bin/env python3
"""The pictures Momentum's Google Play listing needs, drawn from the app's own parts.

Mo is drawn by the app's own code, the colours are the app's, the type is the app's Nunito, so the
store cannot show a Momentum the app does not have. Sizes are Play's.

    scripts/store_graphics.py icon <directory>                  icon.png, 512 x 512
    scripts/store_graphics.py feature <stills> <directory>      <language>/feature-graphic.png, 1024 x 500
    scripts/store_graphics.py screenshots <raw> <directory>     <language>/NN-name.png, 1080 x 1920

`<stills>` is what `scripts/mo_acts.py stills` draws: Mo's looks, large and on nothing.

`screenshots` frames full-screen shots of the debug build, taken with made-up data and never from
anyone's records. The debug gallery's "Store picture" buttons fill the app for each of them. It
expects `<raw>/<language>/NN-name.png` and puts each under the caption that `CAPTIONS` holds for
its name.

The pictures are drawn by Chrome without a window, which has to be installed. They are not kept
in the repository: draw them again when the app or a caption changes.
"""

import argparse
import html
import re
import shutil
import struct
import subprocess
import sys
import tempfile
from pathlib import Path

import website

FONTS = website.RESOURCES / "font"
CHROME = ("google-chrome", "chromium", "chromium-browser")
# How much of a shot's height the status bar takes on the test emulator.
STATUS_BAR = 0.05

# The banner's one line. It has to say what the app does to someone who has never heard of Mo.
LINES = {"en": "Mo runs on your habits.", "de": "Mo lebt von deinen Gewohnheiten."}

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
    --ink: {colors["mo_icon_ink"]}; --slate: {colors["MoSlateGloss"]}; --slate-deep: {colors["MoSlate"]}; }}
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
    print(target)


def icon(directory):
    # The launcher shows the middle 72 units and Mo fills them. Play rounds the corners itself,
    # so the store icon shows 88 units and leaves him air on every side.
    page = sheet(mo("10 10 88 88"), "svg { display: block; width: 512px; height: 512px; }")
    draw(page, 512, 512, directory / "icon.png")


def feature(stills, directory):
    # Play may cut the edges off and lay its own controls over them, so the words and he stay clear of
    # them. Behind him stands what he comes to when nothing gets done, on the same floor and to scale.
    style = """
body { background: linear-gradient(100deg, var(--belly) 34%, var(--middle) 73%, var(--slate) 73.1%, var(--slate-deep) 100%); color: var(--ink); }
img { position: absolute; height: 470px; bottom: 6px; }
.hot { left: 40px; }
.husk { right: -48px; }
p { position: absolute; left: 398px; top: 0; height: 100%; width: 360px; display: flex; align-items: center; margin: 0; font-size: 80px; line-height: 1.02; font-weight: 800; letter-spacing: -1.5px; }
p:lang(de) { font-size: 52px; }
"""
    for language, line in LINES.items():
        body = (
            f'<div class="glow"></div><img class="hot" src="{(stills / "blazing.png").resolve().as_uri()}">'
            f'<img class="husk" src="{(stills / "husk.png").resolve().as_uri()}"><p lang="{language}">{html.escape(line)}</p>'
        )
        draw(sheet(body, style), 1024, 500, directory / language / "feature-graphic.png")


def size(png):
    """A PNG's width and height, read from its header."""
    with png.open("rb") as file:
        header = file.read(24)
    return struct.unpack(">II", header[16:24])


def screenshots(raw, directory):
    style = """
body { display: flex; flex-direction: column; align-items: center; background: linear-gradient(var(--top), var(--bottom)); color: var(--ink); }
p { margin: 0; height: 340px; padding: 0 70px; box-sizing: border-box; display: flex; align-items: center; flex: none;
    text-align: center; font-size: 84px; line-height: 1.08; font-weight: 800; letter-spacing: -1.5px; text-wrap: balance; }
div { width: 930px; flex: none; overflow: hidden; border-radius: 64px; border: 12px solid var(--ground); background: var(--ground); }
img { display: block; width: 100%; }
"""
    shots = sorted(raw.glob("*/*.png"))
    if not shots:
        sys.exit(f"No screenshots in {raw}: expected <language>/NN-name.png.")
    colors = named_colors()
    for shot in shots:
        language, name = shot.parent.name, shot.stem.split("-", 1)[-1]
        caption = CAPTIONS.get(language, {}).get(name)
        if caption is None:
            sys.exit(f"{shot} has no caption: add '{name}' for '{language}' to CAPTIONS.")
        top, bottom, ink = (colors[color] for color in GROUNDS[name])
        width, height = size(shot)
        # The status bar shows the device's clock and icons, so the frame starts under it.
        hidden = round(height * STATUS_BAR)
        picture = f'<img style="margin-top: -{hidden / width:.4%}" src="{shot.resolve().as_uri()}">'
        ground = f"body {{ --top: {top}; --bottom: {bottom}; --ink: {ink}; }}"
        page = sheet(f"<p>{html.escape(caption)}</p><div>{picture}</div>", style + ground)
        draw(page, 1080, 1920, directory / language / shot.name)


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
    arguments = parser.parse_args()
    if arguments.command == "icon":
        icon(arguments.directory)
    elif arguments.command == "feature":
        feature(arguments.stills, arguments.directory)
    else:
        screenshots(arguments.raw, arguments.directory)


if __name__ == "__main__":
    main()

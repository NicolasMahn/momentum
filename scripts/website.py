#!/usr/bin/env python3
"""Momentum's website: a front page, the privacy policy and the legal notice.

The privacy policy and the legal notice exist once per language, in
`app/src/main/assets/privacy/`. The app shows those files under Settings, About Momentum, and the
pages here are built from them, so the two cannot say different things.

The front page is in `docs/store/website/home/`: its words once per language, its layout and its
style. Mo lives through a few days in a scene of his own, and comes along when somebody scrolls to
the pictures of the app. It has one button.
`ON_GOOGLE_PLAY` below says where that leads: to the steps a tester takes, or straight to Google Play.

`docs/store/website/review/` is served as it is, under `/review/`. It holds what Google Play's
reviewers are sent to: the video the foreground-service declaration in the Play Console links to.

    scripts/website.py build <directory>    write the site into a directory, to look at it
    scripts/website.py publish              build it and put it on the web server
    scripts/website.py icons                draw the icon's pixel files again, after Mo's icon changed
                                            (needs Pillow)

`publish` makes the texts public. It refuses while one still holds a blank such as
`<postal code>`; `--unfinished` publishes the finished texts and leaves the others out.

The site is static files in `/opt/momentum-site/public` on the web server, served by a small
container (`deploy/website/docker-compose.yml`). The web server's Caddy belongs to the devops
repository; its `web-server/caddy/sites/momentum.caddy` sends `momentum.nicolas-mahn.de` to that
container.
"""

import argparse
import base64
import html
import os
import posixpath
import re
import shutil
import subprocess
import sys
import tempfile
import tomllib
import urllib.parse
import xml.etree.ElementTree as ElementTree
from pathlib import Path
from string import Template

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "app/src/main/res"
COMPOSE = ROOT / "deploy/website/docker-compose.yml"
CADDYFILE = ROOT / "deploy/website/Caddyfile"
REVIEW = ROOT / "docs/store/website/review"

HOME = ROOT / "docs/store/website/home"

# Turn this to True on the day Google Play shows Momentum to everyone, and publish.
ON_GOOGLE_PLAY = False

STORE_LINK = "https://play.google.com/store/apps/details?id=de.nicolasmahn.momentum"
OPT_IN_LINK = "https://play.google.com/apps/testing/de.nicolasmahn.momentum"
# By way of Google's sign-in, which lets a signed-in person straight through. Someone who is signed
# out sees no way to join on the group's own page, only a button to write to its owner.
JOIN_LINK = "https://accounts.google.com/ServiceLogin?passive=true&continue=" + urllib.parse.quote(
    "https://groups.google.com/g/momentum-with-mo-testers", safe=""
)

# Mo's film, a still of him, and the picture a shared link shows, which is the banner of the store
# page. They are under his own license; see NOTICE. `scripts/website_film.py` makes film and still.
MO = HOME / "mo"
MO_SIZE = (800, 936)
# The icon in pixels, beside `icon.svg`: Safari before 26 shows no SVG icon, an iPhone's home screen
# takes only a PNG, and much that is not a browser asks for /favicon.ico without reading a page.
FAVICON = MO / "favicon.ico"
TOUCH_ICON = MO / "apple-touch-icon.png"
# Pictures of the app's screens, one file per language.
SCREENS = HOME / "app"

SITE_URL = "https://momentum.nicolas-mahn.de/"
SERVER = os.environ.get("MOMENTUM_SITE_SERVER", "root@momentum.nicolas-mahn.de")
SERVER_KEY = Path(os.environ.get("MOMENTUM_SITE_KEY", Path.home() / ".ssh/av_stuttgart_hetzner"))
SERVER_DIRECTORY = "/opt/momentum-site"

# Where the front page sits by language.
HOME_PATHS = {"en": "", "de": "de/"}
# Each text: where its two files are, and where its page sits by language.
TEXTS = {
    "privacy-policy": (ROOT / "app/src/main/assets/privacy", {"en": "privacy/", "de": "de/datenschutz/"}),
    "legal-notice": (ROOT / "app/src/main/assets/privacy", {"en": "legal-notice/", "de": "de/impressum/"}),
}
LANGUAGES = {"en": "English", "de": "Deutsch"}

# The same blank `checkPrivacyPolicyIsFinal` in app/build.gradle.kts looks for.
BLANK = re.compile(r"<[a-z][a-z ]*>")
EMAIL = re.compile(r"[\w.+-]+@[\w-]+(\.[\w-]+)+")


def app_colors():
    """The app's named colors, so the site wears them and not a copy of them."""
    colors = ElementTree.parse(RESOURCES / "values/colors.xml").getroot()
    return {color.get("name"): color.text.strip() for color in colors.iter("color")}


def mo_figure():
    """Mo as the launcher icon shows him, in its square of 108 units."""
    picture = base64.b64encode((RESOURCES / "drawable-nodpi/mo_icon.webp").read_bytes()).decode()
    return f'<image href="data:image/webp;base64,{picture}" width="108" height="108"/>'


def icon_svg():
    """The launcher icon as an SVG: Mo on the app's background, with rounded corners."""
    # A launcher shows the middle 72 of the icon's 108 units; the rest is room for its mask.
    return (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" role="img" aria-label="Mo">'
        f'<rect x="18" y="18" width="72" height="72" rx="16" fill="{app_colors()["mo_icon_background"]}"/>'
        f"{mo_figure()}</svg>"
    )


def icon_links(root):
    """What a page's head says about the icon. [root] is the way from the page to the site's top."""
    # Without its size, Chrome would take the .ico over the sharper SVG.
    return (
        f'<link rel="icon" href="{root}{FAVICON.name}" sizes="32x32">\n'
        f'<link rel="icon" href="{root}icon.svg" type="image/svg+xml">\n'
        f'<link rel="apple-touch-icon" href="{root}{TOUCH_ICON.name}">'
    )


def draw_icons():
    """Draws the icon's pixel files from the picture `icon_svg` shows, cut the same way."""
    from PIL import Image, ImageDraw

    with Image.open(RESOURCES / "drawable-nodpi/mo_icon.webp") as picture:
        mo = picture.convert("RGBA")
    unit = mo.width / 108
    square = Image.new("RGBA", mo.size, app_colors()["mo_icon_background"])
    square.alpha_composite(mo)
    square = square.crop([round(edge * unit) for edge in (18, 18, 90, 90)])

    # An iPhone rounds the corners itself and turns see-through ones black.
    square.convert("RGB").resize((180, 180), Image.Resampling.LANCZOS).save(TOUCH_ICON, optimize=True)

    corners = Image.new("L", square.size)
    ImageDraw.Draw(corners).rounded_rectangle((0, 0, square.width - 1, square.height - 1), 16 * unit, fill=255)
    square.putalpha(corners)
    square.save(FAVICON, sizes=[(16, 16), (32, 32), (48, 48)])


def style():
    colors = app_colors()
    return f"""
:root {{ color-scheme: dark; }}
body {{ margin: 0; background: {colors["mo_icon_background"]}; color: {colors["mo_icon_gloss"]}; font: 1.05rem/1.6 system-ui, sans-serif; }}
main {{ max-width: 40rem; margin: 0 auto; padding: 1.5rem 1.25rem 4rem; }}
nav {{ display: flex; flex-wrap: wrap; gap: 0.25rem 1.25rem; font-size: 0.9rem; }}
h1 {{ font-size: 1.7rem; line-height: 1.25; margin: 2rem 0 1rem; }}
h2 {{ font-size: 1.15rem; margin: 2rem 0 0.5rem; }}
a {{ color: {colors["mo_icon_middle"]}; }}
code {{ font: inherit; }}
ul {{ padding-left: 1.25rem; }}
li {{ margin: 0.35rem 0; }}
""".strip()


def source(text, language):
    directory, _ = TEXTS[text]
    return (directory / f"{text}-{language}.md").read_text(encoding="utf-8")


def blanks(markdown):
    return [match.group() for match in BLANK.finditer(markdown)]


def inline(text):
    """One line as HTML: `**bold**`, code marks, and a mail address a reader can tap."""
    parts = html.escape(text, quote=False).split("**")
    text = "".join(f"<strong>{part}</strong>" if index % 2 else part for index, part in enumerate(parts))
    text = re.sub(r"`([^`]*)`", r"<code>\1</code>", text)
    return EMAIL.sub(lambda match: f'<a href="mailto:{match.group()}">{match.group()}</a>', text)


def body(markdown):
    """A text's blocks as HTML, and its title.

    It reads the part of Markdown the texts use, the same part the app reads in
    `feature/about/LegalTexts.kt`: a `#` title, `##` headings, `- ` bullets, and paragraphs whose
    lines stay lines.
    """
    title = ""
    blocks = []
    paragraph = []
    bullets = []

    def close():
        if paragraph:
            blocks.append("<p>" + "<br>\n".join(inline(line) for line in paragraph) + "</p>")
        if bullets:
            blocks.append("<ul>\n" + "\n".join(f"<li>{inline(item)}</li>" for item in bullets) + "\n</ul>")
        paragraph.clear()
        bullets.clear()

    for line in (line.strip() for line in markdown.splitlines()):
        if not line:
            close()
        elif line.startswith("- "):
            if paragraph:
                close()
            bullets.append(line[2:])
        elif line.startswith("## "):
            close()
            blocks.append(f"<h2>{inline(line[3:])}</h2>")
        elif line.startswith("# "):
            close()
            title = line[2:]
        else:
            if bullets:
                close()
            paragraph.append(line)
    close()
    return title, "\n".join(blocks)


def link(here, there):
    """The way from one page's folder to another's."""
    return posixpath.relpath("/" + there, "/" + here).rstrip("/") + "/"


def page(text, language, texts):
    """One page. It links to the other pages among [texts], the ones being built."""
    title, blocks = body(source(text, language))
    here = TEXTS[text][1][language]
    # The front page and the other texts in this language, then this text in the other languages.
    others = [(link(here, HOME_PATHS[language]), language, "Momentum")]
    others += [
        (link(here, TEXTS[other][1][language]), language, body(source(other, language))[0])
        for other in texts
        if other != text
    ]
    others += [(link(here, path), code, LANGUAGES[code]) for code, path in TEXTS[text][1].items() if code != language]
    links = "\n".join(f'<a href="{href}" lang="{code}" hreflang="{code}">{html.escape(name)}</a>' for href, code, name in others)
    return f"""<!doctype html>
<html lang="{language}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(title)}</title>
{icon_links(link(here, ""))}
<style>
{style()}
</style>
</head>
<body>
<main>
<nav>
{links}
</nav>
<h1>{inline(title)}</h1>
{blocks}
</main>
</body>
</html>
"""


def home(language, texts):
    """The front page. It links to the texts among [texts], the ones being built."""
    words = tomllib.loads((HOME / f"{language}.toml").read_text(encoding="utf-8"))
    here = HOME_PATHS[language]
    way = words["store" if ON_GOOGLE_PLAY else "test"]
    others = {code: path for code, path in HOME_PATHS.items() if code != language}
    # An attribute takes the plain words, so quotes are escaped too and nothing becomes a link.
    values = {name: html.escape(words[name]) for name in ("title", "description", "headline", "mo", "film", "days", "back", "next", "done")}
    values |= {
        "language": language,
        "address": SITE_URL + here,
        "card": f"{SITE_URL}home/card-{language}.jpg",
        "root": posixpath.relpath("/", "/" + here) + "/",
        "icons": icon_links(posixpath.relpath("/", "/" + here) + "/"),
        "film_width": MO_SIZE[0],
        "film_height": MO_SIZE[1],
        "button": inline(way["button"]),
        "button_link": STORE_LINK if ON_GOOGLE_PLAY else "#test",
        "note": inline(way["note"]),
        "pictures": "\n".join(picture(language, here, **one) for one in words["pictures"]),
        "steps": "" if ON_GOOGLE_PLAY else test_steps(way, SITE_URL + here),
        "alternates": "\n".join(
            f'<link rel="alternate" hreflang="{code}" href="{SITE_URL}{path}">' for code, path in HOME_PATHS.items()
        ),
        "languages": "\n".join(
            f'<a href="{link(here, path)}" lang="{code}" hreflang="{code}">{LANGUAGES[code]}</a>'
            for code, path in others.items()
        ),
        "texts": "\n".join(
            f'<a href="{link(here, TEXTS[text][1][language])}">{inline(words[text.replace("-", "_")])}</a>'
            for text in texts
        ),
    }
    return Template((HOME / "page.html").read_text(encoding="utf-8")).substitute(values)


def picture(language, here, file, caption, alt):
    """One screen of the app, with what it is about."""
    name = f"{file}-{language}.webp"
    width, height = webp_size(SCREENS / name)
    return (
        f'<figure><img src="{link(here, "home")}{name}" width="{width}" height="{height}" loading="lazy" alt="{html.escape(alt)}">'
        f"<figcaption>{inline(caption)}</figcaption></figure>"
    )


def webp_size(file):
    """Width and height of a picture in WebP's plain form, so the page keeps its place while it loads."""
    head = file.read_bytes()[:30]
    if head[12:16] != b"VP8 ":
        raise ValueError(f"{file} is not a plain lossy WebP")
    return tuple(int.from_bytes(head[at : at + 2], "little") & 0x3FFF for at in (26, 28))


def test_steps(words, address):
    """What a tester does before Google Play shows them the app."""
    links = {"join_link": JOIN_LINK, "opt_in_link": OPT_IN_LINK, "store_link": STORE_LINK, "address": address}
    values = {name: inline(text) for name, text in words.items()}
    values |= {name: html.escape(target) for name, target in links.items()}
    return Template((HOME / "test-steps.html").read_text(encoding="utf-8")).substitute(values)


def build_home(directory, texts):
    for language, path in HOME_PATHS.items():
        target = directory / path / "index.html"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(home(language, texts), encoding="utf-8")

    parts = directory / "home"
    parts.mkdir(parents=True, exist_ok=True)
    colors = "".join(f"  --{name}: {color};\n" for name, color in app_colors().items())
    tick = f"<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='{app_colors()['mo_icon_ink']}' stroke-width='4' stroke-linecap='round' stroke-linejoin='round'><path d='M5 13l5 5L19 7'/></svg>"
    colors += f'  --tick: url("data:image/svg+xml,{urllib.parse.quote(tick)}");\n'
    css = (HOME / "page.css").read_text(encoding="utf-8")
    (parts / "page.css").write_text(f":root {{\n{colors}}}\n{css}", encoding="utf-8")
    icons = (FAVICON, TOUCH_ICON)
    for file in icons:
        shutil.copyfile(file, directory / file.name)
    pictures = [file for file in MO.iterdir() if file not in icons]
    for file in (*HOME.glob("*.js"), *pictures, *SCREENS.glob("*.webp")):
        shutil.copyfile(file, parts / file.name)
    for font in ("nunito_medium.ttf", "nunito_extrabold.ttf"):
        shutil.copyfile(RESOURCES / "font" / font, parts / font)
    # The typeface's license asks to travel with it.
    shutil.copyfile(ROOT / "app/src/main/assets/licenses/ofl-1.1-nunito.txt", parts / "nunito-license.txt")


def unfinished():
    """The texts that still hold a blank, with what is open in each."""
    open_ = {}
    for text, (_, paths) in TEXTS.items():
        found = [f"{text}-{language}.md: {blank}" for language in paths for blank in blanks(source(text, language))]
        if found:
            open_[text] = found
    return open_


def build(directory, texts=TEXTS):
    directory = Path(directory)
    for text in texts:
        for language, path in TEXTS[text][1].items():
            target = directory / path / "index.html"
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(page(text, language, texts), encoding="utf-8")
    build_home(directory, texts)
    (directory / "icon.svg").write_text(icon_svg(), encoding="utf-8")
    shutil.copytree(REVIEW, directory / "review", dirs_exist_ok=True)


def run(*command):
    subprocess.run(command, check=True)


def publish(allow_unfinished):
    open_ = unfinished()
    if open_ and not allow_unfinished:
        sys.exit("The texts are not final:\n" + "\n".join(f"  {line}" for lines in open_.values() for line in lines))

    # A first connection learns the server's key; a changed key stops the deploy.
    options = ["-i", str(SERVER_KEY), "-o", "BatchMode=yes", "-o", "StrictHostKeyChecking=accept-new"]
    ssh = " ".join(["ssh", *options])
    with tempfile.TemporaryDirectory() as work:
        build(work, [text for text in TEXTS if text not in open_])
        run("ssh", *options, SERVER, f"mkdir -p {SERVER_DIRECTORY}/public")
        run("rsync", "--archive", "--delete", "--chmod=D755,F644", "--rsh", ssh, f"{work}/", f"{SERVER}:{SERVER_DIRECTORY}/public/")
    run("rsync", "--chmod=F644", "--rsh", ssh, str(COMPOSE), f"{SERVER}:{SERVER_DIRECTORY}/docker-compose.yml")
    run("rsync", "--chmod=F644", "--rsh", ssh, str(CADDYFILE), f"{SERVER}:{SERVER_DIRECTORY}/Caddyfile")
    # A changed Caddyfile is read on start, so the container is recreated when it changes.
    run("ssh", *options, SERVER, f"cd {SERVER_DIRECTORY} && docker compose up --detach --quiet-pull --force-recreate")

    print(f"Published. {SITE_URL}")
    for lines in open_.values():
        for line in lines:
            print(f"Left out: {line}")


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("build", help="write the site into a directory").add_argument("directory")
    commands.add_parser("publish", help="put the site on the web server").add_argument(
        "--unfinished", action="store_true", help="publish the finished texts and leave out those with a blank"
    )
    commands.add_parser("icons", help="draw the icon's pixel files again")
    arguments = parser.parse_args()
    if arguments.command == "build":
        build(arguments.directory)
    elif arguments.command == "icons":
        draw_icons()
    else:
        publish(arguments.unfinished)


if __name__ == "__main__":
    main()

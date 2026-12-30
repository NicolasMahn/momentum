import base64
import html
import re
import sys
import tempfile
import tomllib
import unittest
import xml.etree.ElementTree as ElementTree
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import website


class WebsiteTest(unittest.TestCase):
    def test_the_parts_of_markdown_the_texts_use_become_html(self):
        title, blocks = website.body(
            "# The title\n\nFirst line.\nSecond line.\n\n## A heading\n\n- one\n- **two** in `a.json`\n\nAfter."
        )

        self.assertEqual("The title", title)
        self.assertEqual(
            "<p>First line.<br>\nSecond line.</p>\n"
            "<h2>A heading</h2>\n"
            "<ul>\n<li>one</li>\n<li><strong>two</strong> in <code>a.json</code></li>\n</ul>\n"
            "<p>After.</p>",
            blocks,
        )

    def test_text_cannot_become_markup(self):
        self.assertEqual("a &lt;b&gt; &amp; c", website.inline("a <b> & c"))

    def test_a_contact_address_can_be_tapped(self):
        self.assertEqual(
            'Contact: <a href="mailto:app@example.org">app@example.org</a>',
            website.inline("Contact: app@example.org"),
        )

    def test_a_blank_still_to_fill_in_is_found(self):
        self.assertEqual(["<contact address>"], website.blanks("Contact: `<contact address>`\n<B> stays."))

    def test_every_text_is_built_in_both_languages_and_the_pages_link_to_each_other(self):
        with tempfile.TemporaryDirectory() as directory:
            website.build(directory)
            built = {
                (text, language): (Path(directory) / path / "index.html").read_text(encoding="utf-8")
                for text, (_, paths) in website.TEXTS.items()
                for language, path in paths.items()
            }

        imprint = built["legal-notice", "de"]
        self.assertIn('<html lang="de">', imprint)
        self.assertIn("<h1>Impressum</h1>", imprint)
        self.assertIn('<a href="../" lang="de" hreflang="de">Momentum</a>', imprint)
        self.assertIn('<a href="../datenschutz/" lang="de" hreflang="de">Datenschutzerklärung für Momentum</a>', imprint)
        self.assertIn('<a href="../../legal-notice/" lang="en" hreflang="en">English</a>', imprint)
        self.assertIn('<link rel="icon" href="../../icon.svg"', imprint)
        # Every block of the source reaches the page: nothing the app shows is missing here.
        for (text, language), page in built.items():
            source = website.source(text, language)
            self.assertEqual(source.count("\n## "), page.count("<h2>"))
            self.assertEqual(sum(line.startswith("- ") for line in source.splitlines()), page.count("<li>"))

    def test_the_front_page_links_to_the_texts_and_to_the_other_language(self):
        english = website.home("en", website.TEXTS)
        german = website.home("de", website.TEXTS)

        self.assertIn('<html lang="en">', english)
        self.assertIn('<a href="privacy/">Privacy policy</a>', english)
        self.assertIn('<a href="legal-notice/">Legal notice</a>', english)
        self.assertIn('<a href="de/" lang="de" hreflang="de">Deutsch</a>', english)
        self.assertIn('<html lang="de">', german)
        self.assertIn('<a href="datenschutz/">Datenschutz</a>', german)
        self.assertIn('<a href="impressum/">Impressum</a>', german)
        self.assertIn('<a href="../" lang="en" hreflang="en">English</a>', german)

    def test_every_file_the_front_page_loads_is_built(self):
        with tempfile.TemporaryDirectory() as directory:
            website.build(directory)
            for path in website.HOME_PATHS.values():
                folder = Path(directory) / path
                page = (folder / "index.html").read_text(encoding="utf-8")
                for file in re.findall(r'(?:src|data-film|href)="([^":#]*\.\w+)"', page):
                    self.assertTrue((folder / file).is_file(), file)
                [card] = re.findall(rf'og:image" content="{website.SITE_URL}(.+?)"', page)
                self.assertTrue((Path(directory) / card).is_file(), card)
            for script in (Path(directory) / "home").glob("*.js"):
                for file in re.findall(r'from "\./(.+?)"', script.read_text(encoding="utf-8")):
                    self.assertTrue((script.parent / file).is_file(), file)
            css = (Path(directory) / "home/page.css").read_text(encoding="utf-8")
            for file in re.findall(r"url\(([^\":]*?)\)", css):
                self.assertTrue((Path(directory) / "home" / file).is_file(), file)
            for color in re.findall(r"var\(--(mo_\w+)\)", css):
                self.assertIn(f"--{color}: #", css)

    def test_the_languages_show_the_same_screens_and_name_every_day_of_the_week(self):
        words = {language: tomllib.loads((website.HOME / f"{language}.toml").read_text(encoding="utf-8")) for language in website.HOME_PATHS}

        for text in words.values():
            self.assertEqual(7, len(set(text["days"].split())))
            self.assertEqual([one["file"] for one in words["en"]["pictures"]], [one["file"] for one in text["pictures"]])

    def test_a_tester_joins_the_group_before_opting_in_and_installs_last(self):
        for language in website.HOME_PATHS:
            with mock.patch.object(website, "ON_GOOGLE_PLAY", False):
                page = website.home(language, website.TEXTS)

            self.assertIn('class="button" href="#test"', page)
            links = [html.escape(link) for link in (website.JOIN_LINK, website.OPT_IN_LINK, website.STORE_LINK)]
            places = [page.index(f'href="{link}"') for link in links]
            self.assertEqual(sorted(places), places)

    def test_on_google_play_the_button_leads_to_the_store_and_the_test_is_gone(self):
        for language in website.HOME_PATHS:
            with mock.patch.object(website, "ON_GOOGLE_PLAY", True):
                page = website.home(language, website.TEXTS)

            self.assertIn(f'class="button" href="{website.STORE_LINK}"', page)
            self.assertNotIn('id="test"', page)
            self.assertNotIn(website.OPT_IN_LINK, page)
            self.assertNotIn("accounts.google.com", page)

    def test_the_video_the_play_console_links_to_keeps_its_address(self):
        with tempfile.TemporaryDirectory() as directory:
            website.build(directory)
            # A folder that already holds a build is built into again.
            website.build(directory)

            self.assertTrue((Path(directory) / "review/gps-recording.mp4").is_file())

    def test_an_address_keeps_its_lines(self):
        _, blocks = website.body(website.source("legal-notice", "de"))

        self.assertIn("<p>Nicolas Mahn<br>\n", blocks)

    def test_a_text_left_out_is_neither_built_nor_linked(self):
        with tempfile.TemporaryDirectory() as directory:
            website.build(directory, ["privacy-policy"])

            self.assertFalse((Path(directory) / "legal-notice").exists())
            self.assertNotIn("legal-notice", (Path(directory) / "index.html").read_text(encoding="utf-8"))

    def test_every_page_names_icons_that_are_built(self):
        with tempfile.TemporaryDirectory() as directory:
            website.build(directory)
            # Asked for at the top of the site, without a page naming it.
            self.assertTrue((Path(directory) / "favicon.ico").is_file())
            pages = list(Path(directory).rglob("*.html"))
            self.assertEqual(6, len(pages))
            for page in pages:
                icons = re.findall(r'<link rel="(?:icon|apple-touch-icon)" href="(.+?)"', page.read_text(encoding="utf-8"))
                self.assertEqual(["favicon.ico", "icon.svg", "apple-touch-icon.png"], [Path(icon).name for icon in icons])
                for icon in icons:
                    self.assertTrue((page.parent / icon).is_file(), f"{page}: {icon}")

    def test_the_icon_holds_the_picture_of_the_launcher_icon(self):
        icon = ElementTree.fromstring(website.icon_svg())

        [mo] = icon.iter("{http://www.w3.org/2000/svg}image")
        picture = (website.RESOURCES / "drawable-nodpi/mo_icon.webp").read_bytes()
        self.assertEqual(f"data:image/webp;base64,{base64.b64encode(picture).decode()}", mo.get("href"))


if __name__ == "__main__":
    unittest.main()

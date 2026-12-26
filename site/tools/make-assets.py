#!/usr/bin/env python3
"""
Builds the generated assets of the website from the app's own sources, so the site never drifts from the app:

  * assets/screens/*.webp            the store screenshots, resized for the web
  * assets/ui/*.webp                 single cards cut out of the same screenshots, with transparent corners
  * assets/screens/home_ember.webp and the widget, notification and backup pieces in assets/ui: from other captures of
    the app, which are not in the repository. Pass their folder with --captures; without it the committed files stay.
  * assets/themes.js                 the 12 themes (dark and light) read from the generated Kotlin palettes
  * assets/og.png, apple-touch-icon.png   the link preview image and the home-screen icon

Run from the repository root:  python site/tools/make-assets.py
Needs: pip install fonttools brotli pillow

assets/fonts/mona-sans.woff2 (SIL OFL) is vendored as published, not generated.
"""
import json
import math
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SITE = ROOT / "site"
SHOTS = ROOT / "fastlane/metadata/android/en-US/images/phoneScreenshots"
PALETTES = ROOT / "ui/design/src/main/kotlin/io/github/khaledbahaaeldin/emberbyte/ui/design/theme/palette/GeneratedPalettes.kt"

NAMES = {
    "dusk": "Dusk", "ember": "Ember", "monochrome": "Monochrome", "catppuccin": "Catppuccin", "gruvbox": "Gruvbox",
    "nord": "Nord", "rosepine": "Rosé Pine", "solarized": "Solarized", "dracula": "Dracula",
    "tokyonight": "Tokyo Night", "everforest": "Everforest", "kanagawa": "Kanagawa",
}
ROLES = ["background", "surface", "surface2", "text", "muted", "primary", "onPrimary", "accent", "onAccent",
         "warn", "onWarn", "danger", "onDanger", "track"]


def screens():
    from PIL import Image
    for name in ["1_home", "2_apps", "3_plans", "4_what_if", "5_plan_flow", "6_app_detail", "7_themes", "8_light"]:
        img = Image.open(SHOTS / f"{name}.png").convert("RGB")
        w = 760
        img = img.resize((w, round(img.height * w / img.width)), Image.LANCZOS)
        out = SITE / "assets/screens" / f"{name}.webp"
        img.save(out, "WEBP", quality=82, method=6)
        print("screen", out.name, out.stat().st_size // 1024, "KB")


# Cards cut from the 1080 x 2400 screenshots: file, source, (left, top, right, bottom). They are real pixels.
CARDS = [
    ("each_day", "6_app_detail", (42, 1477, 1038, 2285)),
]


def cards():
    """Cuts single cards out and makes the page background around their rounded corners transparent."""
    from PIL import Image, ImageDraw
    for name, src, box in CARDS:
        img = Image.open(SHOTS / f"{src}.png").convert("RGB").crop(box)
        w, h = img.size
        bg = (0x11, 0x0F, 0x19)
        far = lambda p: sum(abs(a - b) for a, b in zip(p, bg))
        # flood fill the page background from every edge pixel that has it
        fill = Image.new("L", (w + 2, h + 2), 0)
        px = img.load()
        fp = fill.load()
        for x in range(w + 2):
            for y in range(h + 2):
                inside = 0 < x <= w and 0 < y <= h
                fp[x, y] = 255 if inside and far(px[x - 1, y - 1]) > 9 else 0
        ImageDraw.floodfill(fill, (0, 0), 128)
        alpha = Image.new("L", (w, h), 255)
        ap = alpha.load()
        for x in range(w):
            for y in range(h):
                if fp[x + 1, y + 1] == 128:
                    ap[x, y] = 0
        # soften the anti-aliased rim: a pixel next to the outside takes its neighbour's card colour and partial alpha
        rim = [(x, y) for x in range(w) for y in range(h) if ap[x, y] and any(
            not (0 <= x + dx < w and 0 <= y + dy < h) or ap[x + dx, y + dy] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        for x, y in rim:
            sx = min(max(x + (6 if x < w / 2 else -6), 0), w - 1)
            sy = min(max(y + (6 if y < h / 2 else -6), 0), h - 1)
            full = px[sx, sy]
            ap[x, y] = min(255, round(255 * far(px[x, y]) / max(1, far(full))))
            px[x, y] = full
        img.putalpha(alpha)
        img = img.crop(alpha.getbbox())
        out = SITE / "assets/ui" / f"{name}.webp"
        out.parent.mkdir(exist_ok=True)
        img.save(out, "WEBP", quality=84, method=6)
        print("card", out.name, img.size, out.stat().st_size // 1024, "KB")


def rounded(img, radii):
    """Gives an image transparent rounded corners: (top left, top right, bottom right, bottom left)."""
    from PIL import Image, ImageDraw
    w, h = img.size
    big = Image.new("L", (w * 4, h * 4), 255)
    d = ImageDraw.Draw(big)
    for (x, y), r in zip(((0, 0), (1, 0), (1, 1), (0, 1)), radii):
        r *= 4
        d.rectangle((x * (w * 4 - r), y * (h * 4 - r), x * (w * 4 - r) + r, y * (h * 4 - r) + r), fill=0)
        cx, cy = (w * 4 - r if x else r), (h * 4 - r if y else r)
        d.ellipse((cx - r, cy - r, cx + r - 1, cy + r - 1), fill=255)
    img = img.convert("RGB")
    img.putalpha(big.resize((w, h), Image.LANCZOS))
    return img


def save_ui(name, img, quality=86):
    out = SITE / "assets/ui" / f"{name}.webp"
    out.parent.mkdir(exist_ok=True)
    img.save(out, "WEBP", quality=quality, method=6)
    print("ui", out.name, img.size, out.stat().st_size // 1024, "KB")


def pace():
    """
    The plan that runs out early, cut into the warning (top of the card) and the what-if (bottom of the card).
    The two bars are saved apart from the card, so the page can fill them; stacked, they are the screenshot again.
    """
    from PIL import Image
    shot = Image.open(SHOTS / "4_what_if.png").convert("RGB")
    card, track = shot.getpixel((60, 1149)), shot.getpixel((900, 1149))
    corners = (90, 90, 90, 28)
    top = Image.new("RGB", (996, 1080), card)
    top.paste(shot.crop((42, 412, 1038, 1452)), (0, 0))
    for name, y, end in (("bar_time", 1134, 540), ("bar_data", 1240, 726)):
        bar = shot.crop((84, y, end, y + 32))
        save_ui(name, rounded(bar, (16, 16, 16, 16)), 92)
        fill = bar.getpixel((60, 16))
        span = sum(abs(a - b) for a, b in zip(fill, card))
        for x in range(84, end):
            for yy in range(y, y + 32):
                a = 1 if x > 101 else min(1, sum(abs(p - q) for p, q in zip(shot.getpixel((x, yy)), card)) / span)
                top.putpixel((x - 42, yy - 412), tuple(round(c + (t - c) * a) for c, t in zip(card, track)))
    save_ui("plan_warning", rounded(top, corners))
    what_if = Image.new("RGB", (996, 534), card)
    what_if.paste(shot.crop((42, 1654, 1038, 2106)), (0, 40))
    save_ui("plan_what_if", rounded(what_if, corners))


# Pieces for the grid of small things. Screens that are not store screenshots come from a folder given with --captures.
def pieces(captures):
    from PIL import Image
    shot = lambda f: Image.open(f).convert("RGB")
    save_ui("live_speed", rounded(shot(SHOTS / "1_home.png").crop((42, 1410, 527, 1981)), (84, 84, 28, 84)))
    if not captures:
        print("skipped the hero phone and the widget, notification and backup pieces: no --captures folder")
        return
    img = shot(captures / "theme_ember_dark.png")
    img = img.resize((760, round(img.height * 760 / img.width)), Image.LANCZOS)
    img.save(SITE / "assets/screens/home_ember.webp", "WEBP", quality=84, method=6)
    for name, src, box, r in PIECES:
        save_ui(name, rounded(shot(captures / f"{src}.png").crop(box), (r, r, r, r)))


PIECES = [
    ("widget_today", "widgets_1", (71, 763, 1009, 1093), 74),
    ("widget_dashboard", "widgets_2", (71, 999, 1009, 1824), 74),
    ("notification", "notification", (45, 673, 1035, 1030), 74),
    ("backup", "backup", (66, 769, 1014, 1572), 80),
]


def themes():
    text = PALETTES.read_text(encoding="utf-8")
    consts = {}
    for m in re.finditer(r"internal val (\w+) = EmberbytePalette\((.*?)\n\)", text, re.S):
        roles = dict(re.findall(r"(\w+) = Color\(0xFF([0-9A-Fa-f]{6})\)", m.group(2)))
        consts[m.group(1)] = {k: "#" + v.upper() for k, v in roles.items()}
    out = []
    for tid, name in NAMES.items():
        dark = consts[tid.capitalize() + "Dark"]
        light = consts[tid.capitalize() + "Light"]
        assert all(r in dark and r in light for r in ROLES), tid
        out.append({"id": tid, "name": name, "dark": dark, "light": light})
    js = "// GENERATED by site/tools/make-assets.py from the app's palettes. Do not edit.\nwindow.EMBERBYTE_THEMES = " + json.dumps(out, ensure_ascii=False, separators=(",", ":")) + ";\n"
    (SITE / "assets/themes.js").write_text(js, encoding="utf-8", newline="\n")
    print("themes", len(out))


def flame_points(cx, cy, h, w_ratio=0.46, steps=120):
    pts = []
    for i in range(steps):
        t = 2 * math.pi * i / steps
        x = math.sin(t) * math.sin(t / 2) ** 1.0
        y = -math.cos(t)
        pts.append((cx + x * h * w_ratio, cy + y * h / 2))
    return pts


def draw_flame(draw, cx, cy, h):
    draw.polygon(flame_points(cx, cy, h), fill="#FF7A33")
    draw.polygon(flame_points(cx, cy + h * 0.2, h * 0.5, 0.5), fill="#FFD5B8")


def site_font(size, weight):
    """Mona Sans from the site's own woff2, at one weight."""
    from io import BytesIO
    from fontTools.ttLib import TTFont
    from PIL import ImageFont
    f = TTFont(SITE / "assets/fonts/mona-sans.woff2")
    f.flavor = None
    buf = BytesIO()
    f.save(buf)
    buf.seek(0)
    axes = [a.axisTag for a in f["fvar"].axes]
    font = ImageFont.truetype(buf, size)
    font.set_variation_by_axes([{"wdth": 100, "wght": weight}[t] for t in axes])
    return font


def social_images():
    from PIL import Image, ImageDraw
    bg, ember, text, muted = "#0E0D10", "#FF7A33", "#F3F1F4", "#A5A1AA"
    # 1200 x 630 link preview: the first screen of the site
    img = Image.new("RGB", (1200, 630), bg)
    d = ImageDraw.Draw(img)
    draw_flame(d, 84, 84, 44)
    d.text((118, 84), "Emberbyte", font=site_font(30, 650), fill=text, anchor="lm")

    def tight(x, y, s, font, track):
        for i, ch in enumerate(s):
            d.text((x, y), ch, font=font, fill=text, anchor="ls")
            x += d.textlength(s[i:i + 2], font=font) - d.textlength(s[i + 1:i + 2], font=font) + track
    head = site_font(84, 600)
    tight(60, 390, "Know where", head, -4)
    tight(60, 474, "your data goes.", head, -4)
    small = site_font(27, 400)
    d.text((64, 532), "A free, open-source data monitor", font=small, fill=muted, anchor="ls")
    d.text((64, 570), "for Android. No internet permission.", font=small, fill=muted, anchor="ls")
    # the phone, whole, with the data line running into it (same proportions as .hero in styles.css)
    pw = 256
    x0, y0, inner = 836, 38, round(pw * .95)
    shot = Image.open(SITE / "assets/screens/home_ember.webp").convert("RGB")
    shot = shot.resize((inner, round(shot.height * inner / shot.width)), Image.LANCZOS)
    pad = (pw - inner) // 2
    body = Image.new("RGB", (pw, shot.height + 2 * pad), "#060507")
    body.paste(shot, (pad, pad), rounded(shot, (round(inner * .115),) * 4).getchannel("A"))
    unit = inner / 1080
    k = 4
    line = Image.new("L", (x0 * k, 24 * k), 0)
    pts = [(x * k, (12 - 12 * unit * math.cos(2 * math.pi * ((x - x0 - pad) / unit - 38) / 42)) * k) for x in [i / 4 for i in range(x0 * 4 + 1)]]
    ImageDraw.Draw(line).line(pts, fill=255, width=round(11 * unit * k), joint="curve")
    img.paste("#FF9650", (0, round(y0 + pad + 1034 * unit) - 12), line.resize((x0, 24), Image.LANCZOS))
    r = round(pw * .135)
    d.rounded_rectangle((x0 - 1, y0 - 1, x0 + pw, y0 + body.height), radius=r, fill="#35333a")
    img.paste(body, (x0, y0), rounded(body, (r,) * 4).getchannel("A"))
    out = SITE / "assets/og.png"
    img.quantize(256, dither=Image.Dither.NONE).save(out, optimize=True)
    print("og", out.name, out.stat().st_size // 1024, "KB")
    # 180 x 180 home-screen icon
    icon = Image.new("RGB", (180, 180), "#17141f")
    draw_flame(ImageDraw.Draw(icon), 90, 92, 120)
    out = SITE / "assets/apple-touch-icon.png"
    icon.save(out, optimize=True)
    print("icon", out.name, out.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    screens()
    cards()
    pace()
    args = sys.argv[1:]
    pieces(Path(args[args.index("--captures") + 1]) if "--captures" in args else None)
    themes()
    social_images()

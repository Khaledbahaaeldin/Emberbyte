#!/usr/bin/env python3
"""
Builds the generated assets of the website from the app's own sources, so the site never drifts from the app:

  * assets/screens/*.webp            the store screenshots, resized for the web
  * assets/ui/*.webp                 single cards cut out of the same screenshots, with transparent corners
  * assets/themes.js                 the 12 themes (dark and light) read from the generated Kotlin palettes
  * assets/og.png, apple-touch-icon.png   the link preview image and the home-screen icon

Run from the repository root:  python site/tools/make-assets.py
Needs: pip install fonttools brotli pillow

assets/fonts/mona-sans.woff2 (SIL OFL) is vendored as published, not generated.
"""
import json
import re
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
    ("plan_lasts", "3_plans", (42, 412, 1038, 1658)),
    ("plan_runs_out", "4_what_if", (42, 412, 1038, 2130)),  # ends above the app's floating navigation bar
    ("each_day", "6_app_detail", (42, 1477, 1038, 2285)),
    ("most_used", "2_apps", (42, 1283, 1038, 1535)),
]


def cards():
    """Cuts single cards out and makes the page background around their rounded corners transparent."""
    from PIL import Image, ImageChops, ImageDraw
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
        if name == "plan_runs_out":
            # the card continues under the navigation bar: close it with the same corners the app gives its cards
            big = Image.new("L", (w * 4, h * 4), 0)
            d = ImageDraw.Draw(big)
            d.rounded_rectangle((0, 0, w * 4 - 1, h * 4 - 1), radius=84 * 4, fill=255, corners=(False, False, True, False))
            d.rectangle((0, h * 2, w, h * 4), fill=0)
            d.rounded_rectangle((0, h * 2, w * 2, h * 4 - 1), radius=28 * 4, fill=255, corners=(False, False, False, True))
            alpha = ImageChops.darker(alpha, big.resize((w, h), Image.LANCZOS))
        img.putalpha(alpha)
        img = img.crop(alpha.getbbox())
        out = SITE / "assets/ui" / f"{name}.webp"
        out.parent.mkdir(exist_ok=True)
        img.save(out, "WEBP", quality=84, method=6)
        print("card", out.name, img.size, out.stat().st_size // 1024, "KB")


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
    import math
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


def slab_mask(size, big, small, scale=4):
    """Three large corners and one small one (bottom left), the shape of the app's cards."""
    from PIL import Image, ImageDraw
    w, h = size[0] * scale, size[1] * scale
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle((0, 0, w - 1, h - 1), radius=big * scale, fill=255, corners=(True, True, True, False))
    d.rectangle((0, h - big * scale, big * scale, h), fill=0)
    d.rounded_rectangle((0, h - 2 * big * scale, 2 * big * scale, h - 1), radius=small * scale, fill=255, corners=(False, False, False, True))
    return m.resize(size, Image.LANCZOS)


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
    tight(60, 320, "Know where", head, -4)
    tight(60, 404, "your data goes.", head, -4)
    small = site_font(27, 400)
    d.text((64, 474), "A free, open-source data monitor", font=small, fill=muted, anchor="ls")
    d.text((64, 512), "for Android. No internet permission.", font=small, fill=muted, anchor="ls")
    panel = Image.new("RGB", (440, 582), ember)

    def phone(name, w, x, y):
        shot = Image.open(SHOTS / f"{name}.png").convert("RGB")
        pad = round(w * 0.026)
        iw = w - 2 * pad
        shot = shot.resize((iw, round(shot.height * iw / shot.width)), Image.LANCZOS)
        body = Image.new("RGB", (w, shot.height + 2 * pad), "#060507")
        big = lambda sz, r: (lambda m: (ImageDraw.Draw(m).rounded_rectangle((0, 0, sz[0] * 4 - 1, sz[1] * 4 - 1), radius=r * 4, fill=255), m.resize(sz, Image.LANCZOS))[1])(Image.new("L", (sz[0] * 4, sz[1] * 4), 0))
        body.paste(shot, (pad, pad), big(shot.size, round(w * 0.11)))
        panel.paste(body, (x, y), big(body.size, round(w * 0.135)))
    phone("3_plans", 214, 208, 170)
    phone("1_home", 254, 44, 56)
    img.paste(panel, (736, 24), slab_mask(panel.size, 40, 8))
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
    themes()
    social_images()

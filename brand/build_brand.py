#!/usr/bin/env python3
"""Generates every brand asset from one geometry definition. Run: python3 brand/build_brand.py
Needs: fonttools, cairosvg, pillow. Fonts used for OUTLINED text only (no font is shipped or referenced at runtime):
Poppins Medium (OFL) for the wordmark, DejaVu Sans (free licence) for the Cyrillic tagline in og-image."""
import io, os
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
import cairosvg
from PIL import Image

OUT = os.path.dirname(os.path.abspath(__file__))
INK_L, INK_D = "#1C1917", "#F5F5F4"
ACC_L, ACC_D = "#5B5BD6", "#8B8BF5"
TILE = "#1C1917"
POPPINS = "/usr/share/fonts/truetype/google-fonts/Poppins-Medium.ttf"
DEJAVU = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"

# ---- the mark: ">_" prompt. 32x32 grid, centred on (16,16). Chevron stroke 3 (round), cursor block 7x3.
CHEVRON = "M7.5 9L15.5 16L7.5 23"
CURSOR = dict(x=17.5, y=20.5, w=7, h=3, rx=1.5)

def cursor_rect(fill, dx=0, dy=0):
    c = CURSOR
    return f'<rect x="{c["x"]+dx}" y="{c["y"]+dy}" width="{c["w"]}" height="{c["h"]}" rx="{c["rx"]}" fill="{fill}"/>'

def chevron(stroke, sw=3):
    return f'<path d="{CHEVRON}" fill="none" stroke="{stroke}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"/>'

def theme_css(two_tone=True):
    # `color` drives currentColor; the accent is a class so it can differ per scheme. Works inside <img> too.
    return (f"<style>:root{{color:{INK_L}}}.a{{fill:{ACC_L if two_tone else 'currentColor'}}}"
            f"@media (prefers-color-scheme:dark){{:root{{color:{INK_D}}}.a{{fill:{ACC_D if two_tone else 'currentColor'}}}}}</style>")

def svg(w, h, body, vb=None, title="MobiCode"):
    vb = vb or f"0 0 {w} {h}"
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" width="{w}" height="{h}" role="img" aria-label="{title}"><title>{title}</title>{body}</svg>\n'

def mark_body(two_tone=True):
    c = CURSOR
    cur = f'<rect class="a" x="{c["x"]}" y="{c["y"]}" width="{c["w"]}" height="{c["h"]}" rx="{c["rx"]}"/>'
    return theme_css(two_tone) + chevron("currentColor") + cur

def outline(font_path, text, size, x, y, fill="currentColor"):
    f = TTFont(font_path); gs = f.getGlyphSet(); cmap = f.getBestCmap(); upm = f["head"].unitsPerEm
    s = size / upm; pen_x = x; parts = []
    for ch in text:
        g = cmap[ord(ch)]; p = SVGPathPen(gs)
        gs[g].draw(TransformPen(p, (s, 0, 0, -s, pen_x, y)))
        d = p.getCommands()
        if d: parts.append(d)
        pen_x += gs[g].width * s
    return f'<path d="{" ".join(parts)}" fill="{fill}"/>', pen_x - x

def write(name, text):
    with open(os.path.join(OUT, name), "w", encoding="utf-8") as fh: fh.write(text)

def png(svg_text, w, h, path, bg=None):
    cairosvg.svg2png(bytestring=svg_text.encode(), write_to=os.path.join(OUT, path), output_width=w, output_height=h, background_color=bg)

# ---------------------------------------------------------------- SVG set
write("logo.svg", svg(32, 32, mark_body(True)))
write("logo-mark.svg", svg(32, 32, mark_body(False)))

TEXT_X = 36   # the mark has ~7.5u of internal padding, so 36 gives a visual gap of ~13u (a literal 16u box-to-text gap looks loose)
word, ww = outline(POPPINS, "mobicode", 24, TEXT_X, 23.3)
width = TEXT_X + ww + 7.5   # right padding mirrors the mark's
write("logo-wordmark.svg", svg(round(width + 0.5), 32, mark_body(True) + word))

# favicon / app tile: dark rounded square, light chevron, accent cursor (readable at 16px on any tab colour)
tile = (f'<rect width="32" height="32" rx="7" fill="{TILE}"/>' + chevron(INK_D, 3) + cursor_rect(ACC_D))
write("favicon.svg", svg(32, 32, tile))

# ---------------------------------------------------------------- rasters
tile_sq = (f'<rect width="32" height="32" fill="{TILE}"/>' + chevron(INK_D, 3) + cursor_rect(ACC_D))   # full-bleed for apple-touch / icon-512
png(svg(32, 32, tile_sq), 180, 180, "apple-touch-icon.png")
png(svg(32, 32, tile), 512, 512, "icon-512.png")
imgs = [Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg(32, 32, tile).encode(), output_width=s, output_height=s))) for s in (16, 32, 48)]
imgs[2].save(os.path.join(OUT, "favicon.ico"), format="ICO", sizes=[(16, 16), (32, 32), (48, 48)], append_images=imgs[:2])

# og-image 1200x630, flat colours only
S = 5.2                                   # lockup scale
lw = (TEXT_X + ww) * S; lx = (1200 - lw) / 2; ly = 190
og_word, _ = outline(POPPINS, "mobicode", 24 * S, lx + TEXT_X * S, ly + 23.3 * S, INK_D)
tag, tw = outline(DEJAVU, "Агент для кодинга на вашем телефоне", 34, 0, 0, "#A8A29E")
tag, tw = outline(DEJAVU, "Агент для кодинга на вашем телефоне", 34, (1200 - tw) / 2, 470, "#A8A29E")
og = (f'<rect width="1200" height="630" fill="#0C0A09"/>'
      f'<g transform="translate({lx} {ly}) scale({S})">{chevron(INK_D, 3)}{cursor_rect(ACC_D)}</g>' + og_word + tag +
      f'<rect x="0.5" y="0.5" width="1199" height="629" fill="none" stroke="#F5F5F4" stroke-opacity=".08"/>')
png(svg(1200, 630, og, title="MobiCode"), 1200, 630, "og-image.png")
print("brand assets written to", OUT)

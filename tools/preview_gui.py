"""Makiety okien kalendarza (kompozycja tła + ikon). To NIE jest zrzut z gry - tylko poglądowy render."""
import os, sys, random
from PIL import Image, ImageDraw
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
T = f"{ROOT}/resourcepack/assets/adwent/textures"
def tex(p): return Image.open(f"{T}/{p}.png").convert("RGBA")

def mock_icon(kind):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    if kind == 0: d.ellipse((1, 5, 14, 13), fill=(196, 140, 70, 255), outline=(120, 80, 30, 255)); d.line((4, 8, 6, 6), fill=(230, 190, 120, 255))
    elif kind == 1: d.ellipse((2, 4, 13, 12), fill=(176, 70, 52, 255), outline=(100, 36, 28, 255)); d.rectangle((9, 3, 13, 5), fill=(235, 225, 205, 255))
    elif kind == 2: d.polygon([(2, 11), (5, 5), (14, 5), (11, 11)], fill=(214, 214, 222, 255), outline=(120, 120, 134, 255))
    elif kind == 3: d.polygon([(2, 11), (5, 5), (14, 5), (11, 11)], fill=(250, 210, 70, 255), outline=(170, 110, 10, 255))
    elif kind == 4: d.polygon([(8, 1), (14, 6), (11, 14), (5, 14), (2, 6)], fill=(60, 210, 110, 255), outline=(20, 110, 60, 255))
    elif kind == 5: d.rectangle((5, 5, 10, 14), fill=(150, 90, 220, 255), outline=(70, 30, 120, 255)); d.rectangle((6, 2, 9, 5), fill=(200, 170, 120, 255))
    elif kind == 6: d.polygon([(8, 1), (14, 7), (8, 15), (2, 7)], fill=(90, 230, 240, 255), outline=(30, 130, 150, 255)); d.line((8, 2, 8, 14), fill=(200, 255, 255, 255))
    else: d.polygon([(3, 14), (6, 4), (9, 4), (7, 14)], fill=(240, 150, 40, 255), outline=(150, 80, 10, 255)); d.rectangle((5, 1, 9, 4), fill=(80, 190, 90, 255))
    return im

def screen(bg_w, bg_h, scale=3):
    im = Image.new("RGBA", (bg_w, bg_h), (20, 24, 36, 255)); r = random.Random(3); d = ImageDraw.Draw(im)
    for _ in range(300): d.point((r.randint(0, bg_w-1), r.randint(0, bg_h-1)), fill=(60+r.randint(0, 30),)*3+(255,))
    return im

def put(im, icon, ox, oy, c, r, count=None):
    x, y = ox+8+18*c, oy+18+18*r; im.alpha_composite(icon, (x, y))
    if count:
        d = ImageDraw.Draw(im); s = str(count)
        from gui_art import text3, tw3
        w = tw3(s, 1); text3(d, s, x+17-w+1, y+10, 1, (40, 40, 40, 255)); text3(d, s, x+16-w+1, y+9, 1, (255, 255, 255, 255))

def hover_slots(im, ox, oy): pass

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
def states(d, today=9):
    if d < today: return "claimed"
    if d == today: return "avail"
    return "locked"

def render(tier, out, today=9):
    S = 3
    if tier == "huge":
        w, h = 376+40, 256+40; im = screen(w, h); ox, oy = 20+96, 20+24
        im.alpha_composite(tex("font/gui_huge_l"), (20, 20)); im.alpha_composite(tex("font/gui_huge_c"), (20+96, 20)); im.alpha_composite(tex("font/gui_huge_r"), (20+96+176, 20))
    else:
        bg = tex("font/gui_small" if tier == "small" else "font/gui_large"); w, h = bg.width+40, bg.height+40; im = screen(w, h); im.alpha_composite(bg, (20, 20)); ox, oy = 20, 20
    if tier == "small":
        for d in range(1, 25):
            idx = d-1; put(im, tex(f"item/ui/gift_{states(d, today)}_{d}"), ox, oy, idx % 8, idx//8)
        put(im, mock_icon(2), ox, oy, 8, 0); put(im, mock_icon(5), ox, oy, 8, 1); put(im, tex("item/ui/close"), ox, oy, 8, 2)
    else:
        for d in range(1, 25):
            idx = d-1; br, c = idx//8, idx % 8
            put(im, mock_icon((d*3) % 8), ox, oy, c, br*2, [8, 6, 8, 6, 4, 8, 2, 8][(d-1) % 8] * (2 if tier == "large" else 4) if d != 24 else 2)
            put(im, tex(f"item/ui/badge_{states(d, today)}_{d}"), ox, oy, c, br*2+1)
        put(im, mock_icon(2), ox, oy, 8, 0); put(im, mock_icon(5), ox, oy, 8, 2); put(im, tex("item/ui/close"), ox, oy, 8, 4)
    im = im.resize((im.width*S, im.height*S), Image.NEAREST); im.save(out)

def render_claim(tier, out):
    S = 3; bg = tex(f"font/claim_{tier}"); w, h = bg.width+40, bg.height+40; im = screen(w, h); im.alpha_composite(bg, (20, 20)); ox, oy = 20, 20
    for i in range(3): put(im, mock_icon(i*2+1), ox, oy, 2+i*2 if i < 3 else 0, 0, [12, 8, 1][i])
    put(im, tex("item/ui/back"), ox, oy, 0, 2); put(im, tex("item/ui/claim_avail"), ox, oy, 4, 2); put(im, tex("item/ui/close"), ox, oy, 8, 2)
    im.resize((im.width*S, im.height*S), Image.NEAREST).save(out)

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    for t in ("small", "large", "huge"): render(t, f"{out}/gui_{t}.png"); render_claim(t, f"{out}/claim_{t}.png")

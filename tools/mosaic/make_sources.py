"""Draws the original (own, license-free) source art used for the mosaic templates. Run: python3 make_sources.py OUT_DIR
All motifs are bold flat-colour pictures, so the lead lines of the finished mosaic follow the real outlines of the picture."""
import math, random, sys, os
from PIL import Image, ImageDraw, ImageFilter

GW, GH, S = 48, 36, 10          # lattice size and pixels per lattice unit
def rgb(h): return tuple(int(h[i:i+2], 16) for i in (1, 3, 5))
SKY, TEAL, BLUE, VIOLET, PINK = rgb('#54C3F0'), rgb('#14B8B0'), rgb('#2F5BD8'), rgb('#8E4FD6'), rgb('#F277B8')
GOLD, AMBER, CORAL, RUBY, GREEN, DGREEN = rgb('#FFD23F'), rgb('#F5A524'), rgb('#F2674F'), rgb('#D6334C'), rgb('#5DBB46'), rgb('#1E8A4C')
CREAM, BROWN, NAVY, MINT = rgb('#F6E7C1'), rgb('#7A4A2B'), rgb('#14275A'), rgb('#8FE3C0')

def canvas(bg): im = Image.new('RGB', (GW*S, GH*S), bg); return im, ImageDraw.Draw(im)
def ell(d, cx, cy, rx, ry, fill, rot=0.0, a0=0, a1=360):
    pts = []
    for i in range(a0, a1 + 1, 6):
        t = math.radians(i); x, y = rx*math.cos(t), ry*math.sin(t); c, s = math.cos(math.radians(rot)), math.sin(math.radians(rot))
        pts.append(((cx + x*c - y*s)*S, (cy + x*s + y*c)*S))
    d.polygon(pts, fill=fill)
def poly(d, pts, fill): d.polygon([(x*S, y*S) for x, y in pts], fill=fill)
def wave(d, y0, amp, freq, ph, fill, bottom=GH):
    pts = [(x/2, y0 + amp*math.sin(x/2/GW*2*math.pi*freq + ph)) for x in range(0, GW*2 + 1)]
    poly(d, pts + [(GW, bottom), (0, bottom)], fill)
def mirror(d, fn): fn(d, 1); fn(d, -1)

def butterfly():
    im, d = canvas(SKY)
    wave(d, 12, 4, 1.2, 0.5, TEAL); wave(d, 26, 3, 1.5, 2.0, BLUE)
    ell(d, 9, 27, 7, 4, DGREEN, -30); ell(d, 40, 31, 8, 4, GREEN, 40); ell(d, 4, 4, 6, 3, GREEN, 40); ell(d, 44, 4, 5, 3, DGREEN, -50)
    def wings(d, s):
        X = lambda x: 24 + s*(x - 24)
        ell(d, X(33), 11, 10, 5.5, VIOLET, -35*s); ell(d, X(32), 11, 8.5, 4.5, AMBER, -35*s); ell(d, X(31), 10, 6, 3, GOLD, -35*s)
        ell(d, X(32), 23, 7, 4.5, VIOLET, 40*s); ell(d, X(31), 22, 5.5, 3.5, CORAL, 40*s)
    mirror(d, wings)
    ell(d, 24, 17, 1.3, 7, BROWN)
    for i in range(5): a = math.radians(i*72 + 10); ell(d, 8 + 3*math.cos(a), 27 + 3*math.sin(a), 3.2, 1.6, PINK, i*72 + 10)
    ell(d, 8, 27, 1.5, 1.5, GOLD)
    return im

def lotus():
    im, d = canvas(TEAL)
    for k in range(8): poly(d, [(24, 18), (24 + 40*math.cos(math.radians(k*45)), 18 + 40*math.sin(math.radians(k*45))), (24 + 40*math.cos(math.radians(k*45 + 45)), 18 + 40*math.sin(math.radians(k*45 + 45)))], BLUE if k % 2 else VIOLET)
    ell(d, 24, 18, 17, 17, SKY)
    for k in range(10): ell(d, 24 + 8*math.cos(math.radians(k*36)), 18 + 8*math.sin(math.radians(k*36)), 8, 3.6, [CORAL, AMBER][k % 2], k*36)
    for k in range(10): ell(d, 24 + 5*math.cos(math.radians(k*36 + 18)), 18 + 5*math.sin(math.radians(k*36 + 18)), 5.5, 2.4, [GOLD, PINK][k % 2], k*36 + 18)
    ell(d, 24, 18, 2.6, 2.6, RUBY)
    for cx, cy in [(2, 2), (46, 2), (2, 34), (46, 34)]: ell(d, cx, cy, 6, 3, GREEN, 45 if cx < 20 else -45)
    return im

def harbor():
    im, d = canvas(SKY)
    wave(d, 6, 2, 1.5, 0, VIOLET, 14); wave(d, 10, 2.5, 1.0, 1, TEAL, 18)
    ell(d, 34, 12, 8, 8, AMBER); ell(d, 34, 12, 5.5, 5.5, GOLD)
    wave(d, 17, 2.5, 1.2, 0.3, GREEN); wave(d, 20, 2, 1.8, 2.0, DGREEN)
    wave(d, 22, 1.5, 3.0, 0, BLUE); wave(d, 26, 1.5, 3.4, 1.0, TEAL); wave(d, 30, 1.2, 4.0, 2.0, BLUE)
    poly(d, [(11, 16), (11, 4), (18, 16)], CREAM); poly(d, [(10, 16), (10, 6), (4, 16)], CREAM)
    poly(d, [(2, 18), (20, 18), (17, 21), (5, 21)], CORAL); poly(d, [(10, 4), (10.5, 4), (10.5, 18), (10, 18)], BROWN)
    ell(d, 40, 17, 1.2, 3.5, DGREEN); ell(d, 37, 18, 1.1, 3, DGREEN); poly(d, [(41, 17), (45, 17), (45, 14), (41, 14)], CREAM); poly(d, [(40, 14), (46, 14), (43, 12)], RUBY)
    ell(d, 40, 32, 8, 3.2, PINK, -20); ell(d, 8, 33, 7, 3.2, GREEN, 30); ell(d, 6, 31, 3.4, 1.8, PINK, -50)
    return im


def moontree():
    im, d = canvas(NAVY)
    wave(d, 8, 3, 1.3, 0.2, BLUE, 20); wave(d, 14, 3, 1.1, 1.5, VIOLET, 24)
    ell(d, 38, 8, 5, 5, GOLD); ell(d, 40, 7, 4, 4, BLUE)
    wave(d, 26, 2.5, 1.0, 0.0, DGREEN); wave(d, 30, 2, 1.6, 1.0, GREEN)
    poly(d, [(14, 33), (15.5, 20), (17, 20), (18.5, 33)], BROWN)
    for (x, y, r, c) in [(16, 14, 7, DGREEN), (11, 18, 5, GREEN), (21, 18, 5, GREEN), (16, 10, 4.5, MINT)]: ell(d, x, y, r, r*0.8, c)
    ell(d, 33, 28, 4, 5, TEAL, 0)
    return im

def lighthouse():
    im, d = canvas(SKY)
    ell(d, 38, 8, 5, 5, GOLD)
    wave(d, 22, 2, 1.3, 0.4, BLUE); wave(d, 27, 1.8, 1.8, 1.4, TEAL); wave(d, 31, 1.5, 2.2, 0.2, BLUE)
    poly(d, [(8, 30), (14, 24), (36, 24), (42, 30), (42, 34), (8, 34)], BROWN)
    poly(d, [(19, 25), (21, 8), (29, 8), (31, 25)], CREAM)
    poly(d, [(20, 19), (20.4, 15), (29.6, 15), (30, 19)], RUBY); poly(d, [(19.5, 24), (19.8, 21), (30.2, 21), (30.5, 24)], RUBY)
    poly(d, [(20, 8), (25, 2), (30, 8)], RUBY); poly(d, [(21, 8), (21, 5.5), (29, 5.5), (29, 8)], AMBER)
    poly(d, [(25, 5.5), (25, 8)], GOLD); ell(d, 25, 6.8, 2.2, 1.4, GOLD)
    poly(d, [(0, 10), (8, 11), (14, 6.8), (0, 6.8)], PINK); poly(d, [(36, 15), (47, 15), (47, 12), (40, 11)], PINK)
    return im

def sunset():
    im, d = canvas(VIOLET)
    poly(d, [(0, 8), (48, 8), (48, 18), (0, 18)], CORAL); poly(d, [(0, 14), (48, 14), (48, 19), (0, 19)], AMBER)
    ell(d, 24, 19, 10, 10, GOLD); ell(d, 24, 19, 7, 7, CREAM)
    ell(d, 8, 6, 6, 1.8, PINK); ell(d, 40, 11, 6, 1.6, PINK)
    poly(d, [(0, 19), (48, 19), (48, 36), (0, 36)], BLUE)
    wave(d, 22, 1.5, 3, 0.5, TEAL); wave(d, 27, 1.8, 3.5, 1.5, BLUE); wave(d, 31, 1.5, 4, 0.2, NAVY)
    return im

def koi():
    im, d = canvas(TEAL)
    for cx, cy, r in [(7, 6, 4), (42, 30, 5), (40, 6, 3)]: ell(d, cx, cy, r*1.6, r, GREEN, 20); ell(d, cx, cy, r*0.9, r*0.5, MINT, 20)
    def fish(cx, cy, rot, body, spot):
        ell(d, cx - 9*math.cos(math.radians(rot)), cy - 9*math.sin(math.radians(rot)), 5, 3, spot, rot + 25)
        ell(d, cx, cy, 10, 4.2, body, rot); ell(d, cx + 1, cy, 4, 2, spot, rot)
        ell(d, cx + 7*math.cos(math.radians(rot)), cy + 7*math.sin(math.radians(rot)), 1.2, 1.2, NAVY)
    fish(16, 14, -25, CORAL, CREAM); fish(31, 24, 160, AMBER, RUBY)
    return im

def peacock():
    im, d = canvas(NAVY)
    ell(d, 24, 36, 23, 23, DGREEN)
    for k in range(11):
        a = math.radians(190 + k*16); x, y = 24 + 15*math.cos(a), 34 + 15*math.sin(a)
        ell(d, x, y, 3.2, 4.2, TEAL, math.degrees(a) + 90); ell(d, x, y, 2.2, 3, BLUE, math.degrees(a) + 90); ell(d, x, y, 1.1, 1.6, GOLD, math.degrees(a) + 90)
    ell(d, 24, 36, 8, 12, VIOLET); ell(d, 24, 28, 3, 6, TEAL); ell(d, 24, 22, 2.4, 2.4, TEAL)
    poly(d, [(24, 20), (22.7, 17), (25.3, 17)], GOLD); ell(d, 23.3, 22, 0.7, 0.7, NAVY)
    return im

def peaks():
    im, d = canvas(SKY)
    ell(d, 37, 8, 5, 5, GOLD)
    poly(d, [(18, 28), (33, 12), (48, 24), (48, 28)], BLUE)
    poly(d, [(0, 28), (11, 8), (24, 28)], VIOLET); poly(d, [(11, 8), (8.2, 13), (10.4, 12), (11.6, 13.4), (14, 12.2)], CREAM)
    poly(d, [(33, 12), (30.4, 16), (32.8, 15), (35, 16.4)], CREAM)
    wave(d, 27, 1.5, 2, 0.5, TEAL); wave(d, 31, 1.4, 2.5, 1, GREEN)
    return im

def blossom():
    im, d = canvas(SKY)
    ell(d, 38, 6, 3.5, 3.5, GOLD)
    poly(d, [(0, 30), (0, 27), (48, 7), (48, 10)], BROWN)
    for cx, cy in [(12, 22), (24, 16), (36, 12), (6, 14), (30, 22)]:
        for k in range(5): a = math.radians(k*72 + 20); ell(d, cx + 2.6*math.cos(a), cy + 2.6*math.sin(a), 2.6, 1.7, PINK, k*72 + 20)
        ell(d, cx, cy, 1.5, 1.5, GOLD)
    for x, y in [(4, 30), (20, 30), (42, 24), (44, 4)]: ell(d, x, y, 3.2, 1.6, GREEN, 30)
    poly(d, [(0, 33), (48, 33), (48, 36), (0, 36)], DGREEN)
    return im

def tulips():
    im, d = canvas(CREAM)
    wave(d, 29, 1.2, 2, 0.3, GREEN); poly(d, [(0, 31), (48, 31), (48, 36), (0, 36)], DGREEN)
    for x, c, y in [(10, RUBY, 12), (24, AMBER, 8), (38, PINK, 13)]:
        poly(d, [(x - 0.6, y + 4), (x + 0.6, y + 4), (x + 0.6, 31), (x - 0.6, 31)], DGREEN)
        ell(d, x, y + 3, 5, 5.5, c); poly(d, [(x - 5, y + 2), (x - 3, y - 4), (x, y), (x + 3, y - 4), (x + 5, y + 2)], c)
        ell(d, x, y + 4, 2.3, 4, GOLD if c != AMBER else CORAL)
        ell(d, x - 3.5 if x < 24 else x + 3.5, 25, 4, 1.4, GREEN, -40 if x < 24 else 40)
    ell(d, 44, 4, 3, 3, GOLD); ell(d, 4, 5, 2, 2, SKY)
    return im

def owl():
    im, d = canvas(NAVY)
    ell(d, 38, 7, 5, 5, CREAM); ell(d, 40, 6, 4, 4, NAVY)
    poly(d, [(0, 27), (48, 27), (48, 22), (0, 24)], BROWN); poly(d, [(0, 28), (48, 28), (48, 36), (0, 36)], DGREEN)
    ell(d, 24, 19, 9.5, 12, AMBER); ell(d, 24, 22, 6, 8, CREAM)
    poly(d, [(15, 12), (17, 5), (21, 9)], AMBER); poly(d, [(33, 12), (31, 5), (27, 9)], AMBER)
    for k in range(3): ell(d, 24, 18 + k*3.6, 2.8, 1.5, CORAL)
    for s in (-1, 1): ell(d, 24 + s*4.6, 12.5, 3.6, 3.6, GOLD); ell(d, 24 + s*4.6, 12.5, 1.8, 1.8, NAVY)
    poly(d, [(24, 14), (22.8, 16.6), (25.2, 16.6)], RUBY)
    ell(d, 17, 21, 3, 7, BROWN, 12); ell(d, 31, 21, 3, 7, BROWN, -12)
    return im

def sunflower():
    im, d = canvas(SKY)
    poly(d, [(0, 30), (48, 30), (48, 36), (0, 36)], GREEN); wave(d, 29, 1.2, 3, 1, DGREEN)
    poly(d, [(23.2, 18), (24.8, 18), (24.8, 32), (23.2, 32)], DGREEN)
    ell(d, 18, 26, 6, 2.4, GREEN, -30); ell(d, 31, 25, 6, 2.4, DGREEN, 30)
    for k in range(14): a = math.radians(k*360/14); ell(d, 24 + 8*math.cos(a), 13 + 8*math.sin(a), 4.6, 2.2, GOLD if k % 2 else AMBER, k*360/14)
    ell(d, 24, 13, 5.4, 5.4, BROWN); ell(d, 24, 13, 2.8, 2.8, NAVY)
    ell(d, 6, 6, 4, 2, CREAM); ell(d, 43, 5, 4.5, 2, CREAM)
    return im

def seahorse():
    im, d = canvas(BLUE)
    wave(d, 6, 1.4, 2, 0.2, TEAL, 9); wave(d, 31, 1.6, 2.4, 0.6, AMBER)
    for x, y in [(6, 30), (40, 30), (44, 28)]: ell(d, x, y, 1.2, 4, CORAL, 20 if x < 24 else -20)
    ell(d, 25, 16, 8, 8.5, GOLD); ell(d, 25, 18, 4.5, 6, AMBER)
    ell(d, 20, 8, 4.5, 4, GOLD); poly(d, [(14, 8), (9, 9), (14, 10)], AMBER); ell(d, 20, 7.4, 1, 1, NAVY)
    ell(d, 27, 26, 3, 6, GOLD, 20); ell(d, 29, 32, 3.2, 3.2, GOLD); ell(d, 29, 32, 1.5, 1.5, BLUE)
    for k in range(4): ell(d, 33, 11 + k*3.8, 2.2, 1.2, CORAL, -20)
    ell(d, 40, 14, 1.4, 1.4, PINK); ell(d, 8, 20, 1.2, 1.2, PINK); ell(d, 42, 6, 1.4, 1.4, SKY)
    return im

def cottage():
    im, d = canvas(SKY)
    ell(d, 8, 7, 5, 5, GOLD); ell(d, 36, 5, 5, 1.8, CREAM)
    poly(d, [(0, 22), (48, 22), (48, 36), (0, 36)], GREEN); wave(d, 21, 2, 1.5, 0.3, DGREEN)
    poly(d, [(14, 15), (14, 30), (34, 30), (34, 15)], CREAM); poly(d, [(11, 16), (24, 6), (37, 16)], RUBY)
    poly(d, [(21, 30), (21, 22), (27, 22), (27, 30)], BROWN); poly(d, [(16, 18), (16, 22), (20, 22), (20, 18)], SKY); poly(d, [(28, 18), (28, 22), (32, 22), (32, 18)], SKY)
    poly(d, [(29, 8), (29, 4), (32, 4), (32, 10)], BROWN)
    ell(d, 6, 28, 3.6, 3.6, DGREEN); ell(d, 6, 26, 2.2, 2.2, GREEN); ell(d, 42, 29, 4, 4, DGREEN)
    for x in (10, 38): ell(d, x, 33, 1.3, 1.3, PINK)
    poly(d, [(22, 30), (26, 30), (30, 36), (18, 36)], AMBER)
    return im

ART = {k: f for k, f in [(n, globals()[n]) for n in ('butterfly', 'lotus', 'harbor', 'moontree', 'lighthouse', 'sunset', 'koi', 'peacock', 'peaks', 'blossom', 'tulips', 'owl', 'sunflower', 'seahorse', 'cottage')]}

if __name__ == '__main__':
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    for k, f in ART.items(): f().save(os.path.join(out, k + '.png'))
    names = list(ART)
    sheet = Image.new('RGB', (GW*S//2*5, GH*S//2*3))
    for i, k in enumerate(names): sheet.paste(Image.open(os.path.join(out, k + '.png')).resize((GW*S//2, GH*S//2)), ((i % 5)*GW*S//2, (i//5)*GH*S//2))
    sheet.save(os.path.join(out, 'sheet.png'))

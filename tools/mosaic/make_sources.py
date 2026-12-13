"""Draws the original (own, license-free) source art used for the mosaic templates. Run: python3 make_sources.py OUT_DIR
Group B (vector motifs) is drawn with flat fills; group C is drawn with gradients and soft noise like a real illustration,
so that prepare_template.py has to do real colour segmentation."""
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
    ell(d, 38, 8, 5, 5, CREAM); ell(d, 40, 7, 4, 4, BLUE)
    ell(d, 38, 8, 4.2, 4.2, GOLD); ell(d, 39.6, 7, 3.7, 3.7, BLUE)
    wave(d, 26, 2.5, 1.0, 0.0, DGREEN); wave(d, 30, 2, 1.6, 1.0, GREEN)
    poly(d, [(14, 33), (15.5, 20), (17, 20), (18.5, 33)], BROWN)
    for (x, y, r, c) in [(16, 14, 7, DGREEN), (11, 18, 5, GREEN), (21, 18, 5, GREEN), (16, 10, 4.5, MINT)]: ell(d, x, y, r, r*0.8, c)
    ell(d, 33, 28, 4, 5, TEAL, 0); ell(d, 6, 8, 4, 2, TEAL)
    return im

def arch():
    im, d = canvas(BLUE)
    wave(d, 30, 1.5, 2.0, 0, TEAL)
    for r, c in [(17, GOLD), (14.5, RUBY), (12, SKY), (9, NAVY)]:
        ell(d, 24, 15, r, r, c, a0=180, a1=360); poly(d, [(24 - r, 15), (24 + r, 15), (24 + r, 33), (24 - r, 33)], c)
    poly(d, [(4, 33), (44, 33), (44, 36), (4, 36)], AMBER)
    for x in (3, 43): poly(d, [(x, 10), (x + 2, 10), (x + 2, 33), (x, 33)], CREAM); ell(d, x + 1, 9, 2.2, 1.5, GOLD)
    ell(d, 24, 21, 4, 4, MINT, a0=180, a1=360); poly(d, [(20, 21), (28, 21), (28, 33), (20, 33)], MINT)
    return im

def grad(im, top, bot, y0=0, y1=GH*S):
    px = im.load()
    for y in range(y0, y1):
        t = (y - y0)/max(1, y1 - y0)
        for x in range(im.width): px[x, y] = tuple(int(top[i] + (bot[i] - top[i])*t) for i in range(3))

def finish(im, seed):
    random.seed(seed); im = im.filter(ImageFilter.GaussianBlur(2.2)); px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            n = random.randint(-9, 9); r, g, b = px[x, y]; px[x, y] = (max(0, min(255, r + n)), max(0, min(255, g + n)), max(0, min(255, b + n)))
    return im

def sunset():
    im, d = canvas(CORAL); grad(im, VIOLET, AMBER, 0, 20*S); d = ImageDraw.Draw(im)
    ell(d, 24, 18, 9, 9, GOLD); ell(d, 24, 18, 6.5, 6.5, rgb('#FFF0A0'))
    for i, c in enumerate([BLUE, TEAL, BLUE, NAVY]): wave(d, 19 + i*4.2, 1.6, 2 + i*0.7, i, c)
    ell(d, 10, 6, 7, 2, PINK); ell(d, 38, 9, 6, 1.8, PINK)
    return finish(im, 1)

def koi():
    im, d = canvas(TEAL); grad(im, rgb('#0F8FA0'), rgb('#1B5FA8')); d = ImageDraw.Draw(im)
    for x, y, r in [(6, 6, 4), (40, 30, 5), (42, 7, 3.5), (8, 31, 4.5)]: ell(d, x, y, r, r*0.85, GREEN); ell(d, x - 1, y - 1, r*0.4, r*0.3, MINT)
    for cx, cy, rot, c in [(20, 15, 25, CORAL), (30, 24, 200, AMBER)]:
        ell(d, cx, cy, 10, 3.8, c, rot); ell(d, cx + 1.2*math.cos(math.radians(rot)), cy + 1.2*math.sin(math.radians(rot)), 4.5, 2.2, CREAM, rot)
        ell(d, cx - 11*math.cos(math.radians(rot)), cy - 11*math.sin(math.radians(rot)), 4, 2.4, RUBY if c == CORAL else CORAL, rot + 20)
    return finish(im, 2)

def peacock():
    im, d = canvas(NAVY); grad(im, NAVY, rgb('#1B3F8C')); d = ImageDraw.Draw(im)
    for r, c in [(22, DGREEN), (18, TEAL), (14, BLUE), (10, VIOLET), (6, GOLD)]: ell(d, 24, 36, r*1.25, r, c, a0=180, a1=360)
    for k in range(7):
        a = math.radians(200 + k*23.3); x, y = 24 + 17*math.cos(a), 36 + 14*math.sin(a)
        ell(d, x, y, 3.2, 2.2, GOLD, math.degrees(a)); ell(d, x, y, 1.9, 1.3, BLUE, math.degrees(a))
    ell(d, 24, 30, 2.5, 4.5, TEAL); ell(d, 24, 26, 1.6, 1.6, SKY)
    return finish(im, 3)

def peaks():
    im, d = canvas(SKY); grad(im, rgb('#7A6BD6'), rgb('#FFC9A0'), 0, 24*S); d = ImageDraw.Draw(im)
    ell(d, 33, 10, 6, 6, GOLD)
    poly(d, [(0, 26), (10, 8), (22, 26)], VIOLET); poly(d, [(14, 26), (28, 12), (44, 26)], BLUE); poly(d, [(30, 26), (42, 14), (48, 20), (48, 26)], rgb('#4A74D0'))
    poly(d, [(10, 8), (7, 14), (13, 14)], CREAM); poly(d, [(28, 12), (25, 17), (31, 17)], CREAM)
    wave(d, 25, 1, 2, 0, TEAL); wave(d, 29, 1.5, 3, 1, BLUE); wave(d, 33, 1.2, 4, 2, NAVY)
    return finish(im, 4)

def blossom():
    im, d = canvas(SKY); grad(im, rgb('#9AD8F5'), rgb('#C9B7F0')); d = ImageDraw.Draw(im)
    poly(d, [(0, 30), (14, 24), (30, 18), (48, 9), (48, 12), (30, 21), (14, 27), (0, 34)], BROWN)
    for x, y in [(10, 25), (22, 20), (34, 15), (43, 10), (16, 30), (40, 22)]:
        for k in range(5):
            a = math.radians(k*72 + 20); ell(d, x + 2.6*math.cos(a), y + 2.6*math.sin(a), 2.9, 1.7, PINK if (x + y) % 2 else rgb('#FFD0E4'), k*72 + 20)
        ell(d, x, y, 1.2, 1.2, GOLD)
    for x, y, r in [(6, 16, 3), (28, 30, 3.5), (44, 31, 3)]: ell(d, x, y, r, r*0.6, GREEN, 30)
    return finish(im, 5)

ART = dict(butterfly=butterfly, lotus=lotus, harbor=harbor, moontree=moontree, arch=arch, sunset=sunset, koi=koi, peacock=peacock, peaks=peaks, blossom=blossom)
if __name__ == '__main__':
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    for k, f in ART.items(): f().save(os.path.join(out, k + '.png'))

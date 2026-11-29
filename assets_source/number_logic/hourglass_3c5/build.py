"""Stage 3C.5: builds nl_hourglass_body / nl_hourglass_sand_mask / nl_hourglass_sand_texture from collage.png.
Run: python build.py  (needs Pillow, numpy, scipy). Writes into app/src/main/res/drawable-nodpi and prints the Kotlin geometry table."""
import sys, os
import numpy as np
from PIL import Image
from scipy import ndimage as ndi

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "../../../app/src/main/res/drawable-nodpi")
CW, CH, S = 384, 592, 0.6          # canvas px, scale collage->canvas
X0, Y0 = 143, -2                   # collage coords of the canvas' top-left
CAV_ERODE = 8                      # glass wall thickness, collage px

im = Image.open(os.path.join(HERE, "collage.png")).convert("RGBA")
a = np.array(im).astype(np.float32)
H, W = a.shape[:2]

def resize_premult(rgba, w, h, box):
    """Premultiplied Lanczos resize of the crop box (may exceed the image: padded with transparent)."""
    x0, y0, x1, y1 = box
    pad = np.zeros((y1 - y0, x1 - x0, 4), np.float32)
    sx0, sy0 = max(x0, 0), max(y0, 0); sx1, sy1 = min(x1, rgba.shape[1]), min(y1, rgba.shape[0])
    pad[sy0 - y0:sy1 - y0, sx0 - x0:sx1 - x0] = rgba[sy0:sy1, sx0:sx1]
    al = pad[..., 3:4] / 255.0
    pm = np.concatenate([pad[..., :3] * al, pad[..., 3:4]], 2)
    ch = [np.array(Image.fromarray(pm[..., i]).resize((w, h), Image.LANCZOS)) for i in range(4)]
    pm = np.stack(ch, 2)
    al = np.clip(pm[..., 3:4], 0, 255) / 255.0
    rgb = np.where(al > 1e-4, pm[..., :3] / np.maximum(al, 1e-4), 0)
    return np.concatenate([np.clip(rgb, 0, 255), np.clip(pm[..., 3:4], 0, 255)], 2)

# ---- glass silhouette in collage space (low-saturation connected region = glass incl. its outline)
mx = a[..., :3].max(2); mn = a[..., :3].min(2); sat = mx - mn
bx0, bx1, by0, by1 = 250, 680, 140, 870
cand = (sat[by0:by1, bx0:bx1] < 45) & (a[by0:by1, bx0:bx1, 3] > 200)
lab, n = ndi.label(cand)
big = lab == 1 + int(np.argmax(ndi.sum(cand, lab, range(1, n + 1))))
sil_c = ndi.binary_fill_holes(ndi.binary_closing(big, iterations=4))
sil = np.zeros((H, W), bool); sil[by0:by1, bx0:bx1] = sil_c
ys, xs = np.where(sil)
cx, cy = (xs.min() + xs.max()) / 2.0, (ys.min() + ys.max()) / 2.0   # glass centre = neck
cav = ndi.binary_erosion(sil, iterations=CAV_ERODE)
# the hourglass is point-symmetric about (cx, cy): enforce it so the mask survives the 180 degree flip
yy, xx = np.where(cav)
mir = np.zeros_like(cav)
my = np.round(2 * cy - yy).astype(int); mxx = np.round(2 * cx - xx).astype(int)
ok = (my >= 0) & (my < H) & (mxx >= 0) & (mxx < W)
mir[my[ok], mxx[ok]] = True
cav = ndi.binary_closing(mir, iterations=1) & ndi.binary_closing(cav, iterations=1)
cav = ndi.binary_opening(cav, iterations=2)
print("glass centre (collage)", cx, cy)

# ---- body: clean halo, make the glass cavity see-through (keep reflections)
body = a.copy()
body[..., 3] = np.where(body[..., 3] <= 20, 0, body[..., 3])
lum = body[..., :3].mean(2)
soft = ndi.gaussian_filter(cav.astype(np.float32), 1.0)
glass_a = 0.20 + 0.80 * np.clip((lum - 75) / 120.0, 0, 1) ** 0.9
body[..., 3] = body[..., 3] * (1 - soft) + body[..., 3] * glass_a * soft
box = (X0, Y0, X0 + int(CW / S), Y0 + int(CH / S))
body_c = resize_premult(body, CW, CH, box)
Image.fromarray(body_c.astype(np.uint8), "RGBA").save(os.path.join(RES, "nl_hourglass_body.png"), optimize=True)

# ---- sand mask: same canvas, same transform
cavf = np.zeros((H, W, 4), np.float32); cavf[..., :3] = 255; cavf[..., 3] = cav * 255.0
mask_c = resize_premult(cavf, CW, CH, box)
mask_c[..., 3] = np.where(mask_c[..., 3] < 6, 0, mask_c[..., 3])
Image.fromarray(mask_c.astype(np.uint8), "RGBA").save(os.path.join(RES, "nl_hourglass_sand_mask.png"), optimize=True)

# ---- sand texture: flat region of the sand picture, mirrored 2x2 so that it tiles seamlessly
tex = a[330:490, 1040:1300, :3]
tex = tex[:160, :160]
t2 = np.concatenate([np.concatenate([tex, tex[:, ::-1]], 1), np.concatenate([tex[::-1], tex[::-1, ::-1]], 1)], 0)
Image.fromarray(t2.astype(np.uint8), "RGB").resize((256, 256), Image.LANCZOS).save(os.path.join(RES, "nl_hourglass_sand_texture.png"), optimize=True)

# ---- geometry for Kotlin (canvas units)
m = mask_c[..., 3] > 127
rows = np.where(m.any(1))[0]
top, bot = rows[0], rows[-1]
ncx = (cx - X0) * S; ncy = (cy - Y0) * S
bys, bxs = np.where(body_c[..., 3] > 20)
bcy = (bys.min() + bys.max()) / 2.0
widths = m.sum(1).astype(float)
left = np.array([np.where(m[r])[0].min() if m[r].any() else 0 for r in range(CH)])
right = np.array([np.where(m[r])[0].max() if m[r].any() else 0 for r in range(CH)])
print("CANVAS", CW, CH, "cavity rows", top, bot, "centre", ncx, ncy, "body centre y", bcy)
print("cavity x", left[widths > 0].min(), right[widths > 0].max(), "neck width", widths[widths > 0].min())
neck = int(round(ncy))
# distance from the neck (going outward in the upper chamber) at which the cumulative area reaches k/N of the chamber
N = 32
up = widths[top:neck + 1][::-1]                # neck -> top
cum = np.cumsum(up); cum /= cum[-1]
D = [float(np.searchsorted(cum, k / N)) for k in range(N + 1)]
print("D =", ", ".join(f"{d:.1f}f" for d in D))
print("HALF_W =", [float(x) for x in (right - left)[[top, (top + neck) // 2, neck - 20, neck]] / 2])

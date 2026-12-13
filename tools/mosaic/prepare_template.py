"""Content-preparation pipeline (runs on a desktop, never on the phone):
   source image -> colour quantisation -> 48x36 label map (majority per cell) -> small-island clean-up -> Kotlin snippet.
   Usage: python3 prepare_template.py IMAGE KEY [COLORS]   -> prints  "KEY" to TemplateData(...)  entry.
Only the label map and the palette ship in the app; the source image never does."""
import sys
from collections import Counter
from PIL import Image

GW, GH = 48, 36
LETTERS = "abcdefghijklmnopqrstuvwxyz"

def prepare(path, colors=9):
    im = Image.open(path).convert('RGB')
    q = im.quantize(colors=colors, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    pal = q.getpalette()[:colors*3]
    w, h = q.size; bw, bh = w // GW, h // GH
    px = q.load()
    grid = [[Counter(px[x*bw + i, y*bh + j] for i in range(bw) for j in range(bh)).most_common(1)[0][0] for x in range(GW)] for y in range(GH)]
    for _ in range(2):  # remove isolated cells so the later region repair has less to do
        for y in range(GH):
            for x in range(GW):
                nb = [grid[yy][xx] for xx, yy in ((x+1, y), (x-1, y), (x, y+1), (x, y-1)) if 0 <= xx < GW and 0 <= yy < GH]
                c = Counter(nb).most_common(1)[0]
                if grid[y][x] not in nb and c[1] >= 2: grid[y][x] = c[0]
    used = sorted({v for r in grid for v in r}, key=lambda i: -sum(r.count(i) for r in grid))
    letter = {idx: LETTERS[n] for n, idx in enumerate(used)}
    rows = [''.join(letter[v] for v in r) for r in grid]
    pal_out = {letter[i]: (0xFF << 24) | (pal[i*3] << 16) | (pal[i*3+1] << 8) | pal[i*3+2] for i in used}
    return rows, pal_out

def kotlin(key, rows, pal):
    p = ', '.join(f"'{k}' to 0x{v:08X}.toInt()" for k, v in pal.items())
    r = ',\n            '.join(f'"{x}"' for x in rows)
    return f'        "{key}" to TemplateData(\n            listOf(\n            {r},\n            ),\n            mapOf({p}),\n        ),\n'

if __name__ == '__main__':
    rows, pal = prepare(sys.argv[1], int(sys.argv[3]) if len(sys.argv) > 3 else 9)
    print(kotlin(sys.argv[2], rows, pal))

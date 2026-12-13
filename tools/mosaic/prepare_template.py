"""Content-preparation pipeline (runs on a desktop, never on the phone):
   flat-colour source image -> 48x36 label map (majority colour per cell) -> small-island clean-up -> Kotlin snippet.
   Usage: python3 prepare_template.py IMAGE KEY   -> prints  "KEY" to TemplateData(...)  entry.
Only the label map and the palette ship in the app; the source image never does."""
import sys
from collections import Counter
from PIL import Image

GW, GH = 48, 36
LETTERS = "abcdefghijklmnopqrstuvwxyz"

def prepare(path, colors=None):
    """Flat-colour source art: every distinct colour becomes one label, majority colour per 48x36 cell."""
    im = Image.open(path).convert('RGB')
    w, h = im.size; bw, bh = w // GW, h // GH
    px = im.load()
    grid = [[Counter(px[x*bw + i, y*bh + j] for i in range(bw) for j in range(bh)).most_common(1)[0][0] for x in range(GW)] for y in range(GH)]
    for _ in range(2):  # remove isolated cells so the later region repair has less to do
        for y in range(GH):
            for x in range(GW):
                nb = [grid[yy][xx] for xx, yy in ((x+1, y), (x-1, y), (x, y+1), (x, y-1)) if 0 <= xx < GW and 0 <= yy < GH]
                c = Counter(nb).most_common(1)[0]
                if grid[y][x] not in nb and c[1] >= 2: grid[y][x] = c[0]
    cnt = Counter(v for r in grid for v in r)
    used = [c for c, _ in cnt.most_common()]
    letter = {c: LETTERS[n] for n, c in enumerate(used)}
    rows = [''.join(letter[v] for v in r) for r in grid]
    pal_out = {letter[c]: (0xFF << 24) | (c[0] << 16) | (c[1] << 8) | c[2] for c in used}
    return rows, pal_out

def kotlin(key, rows, pal):
    p = ', '.join(f"'{k}' to 0x{v:08X}.toInt()" for k, v in pal.items())
    r = ',\n            '.join(f'"{x}"' for x in rows)
    return f'        "{key}" to TemplateData(\n            listOf(\n            {r},\n            ),\n            mapOf({p}),\n        ),\n'

if __name__ == '__main__':
    rows, pal = prepare(sys.argv[1])
    print(kotlin(sys.argv[2], rows, pal))

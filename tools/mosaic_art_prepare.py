#!/usr/bin/env python3
"""Offline preparation of the 15 Mosaic artistic compositions (never runs on the phone).

Input : the owner's SVG pack (mosaic_art_svg_code.txt): axis-aligned 1-px stair-step contours produced by raster vectorisation.
Output: app/src/main/resources/mosaic/art/<key>.mz  (compact planar graph of cubic Bezier edges, see MosaicArtData.kt)

Pipeline
 1. rasterise every piece (even-odd) into a label grid and check that every pixel is covered exactly once;
 2. repair the grid: no 8-pinch points, split disconnected components, cut ring-shaped pieces (holes) with a straight cut
    into two same-colour pieces, merge specks smaller than MIN_PX into the neighbour sharing the longest border;
 3. trace the planar graph: every border between two regions is ONE chain between junctions, smoothed and fitted ONCE
    (Gaussian smoothing + Douglas-Peucker + Catmull-Rom cubics); both neighbours reference the same edge, one of them reversed;
 4. verify (closed rings, orientation, area sum == board area, no chord crossings) and write the resource.

Usage: python3 tools/mosaic_art_prepare.py <mosaic_art_svg_code.txt> [outDir] [--preview preview.png]
"""
import math, os, re, sys
from collections import defaultdict
import numpy as np

KEYS = ["cat", "tulips", "sailboat", "clownfish", "sunflowers", "lake", "hummingbird", "sakura", "turtle",
        "peacock", "village", "reef", "tree", "castle", "phoenix"]
MIN_PX = 10        # smaller specks are merged into a neighbour (reported)
SIGMA = 1.6        # smoothing (in lattice steps)
DP_EPS = 0.6      # Douglas-Peucker tolerance after smoothing (pixels)
DEC = 2            # decimals stored


def parse(path):
    comps, cur, mode = [], None, None
    for l in open(path, encoding="utf-8").read().split("\n"):
        m = re.match(r"<!-- (D\d_\d\d) (.*) -->", l)
        if m:
            cur = {"id": m.group(1), "name": m.group(2), "pieces": []}; comps.append(cur); mode = "art"; continue
        if l.startswith("<!-- numbered"): mode = "num"; continue
        if mode != "art": continue
        m = re.match(r'<svg .*viewBox="0 0 (\d+) (\d+)"', l)
        if m: cur["w"], cur["h"] = int(m.group(1)), int(m.group(2))
        m = re.match(r'<path id="(\w+)" fill="(#\w+)"[^>]* d="([^"]*)"', l)
        if m:
            subs = []
            for s in re.split(r"(?=M)", m.group(3)):
                n = list(map(float, re.findall(r"-?\d+\.?\d*", s)))
                if n: subs.append(list(zip(n[0::2], n[1::2])))
            cur["pieces"].append((m.group(1), m.group(2)[1:].upper(), subs))
    return comps


def rasterise(c):
    w, h = c["w"], c["h"]
    lab = np.full((h, w), -1, dtype=np.int32); cover = np.zeros((h, w), dtype=np.int32)
    for i, (_, _, subs) in enumerate(c["pieces"]):
        tog = np.zeros((h, w + 1), dtype=np.int32)
        for s in subs:
            for k in range(len(s)):
                (x0, y0), (x1, y1) = s[k], s[(k + 1) % len(s)]
                if x0 == x1 and y0 != y1:
                    ya, yb = int(min(y0, y1)), int(max(y0, y1)); tog[ya:yb, int(x0)] ^= 1
        inside = (np.cumsum(tog, axis=1) & 1)[:, :w]  # pixel x is inside when an odd number of vertical edges lie at xe <= x
        lab[inside == 1] = i; cover += inside
    assert (cover == 1).all(), f"{c['id']}: coverage problem {np.unique(cover, return_counts=True)}"
    return lab


def comps4(lab, mask):
    h, w = mask.shape; seen = np.zeros_like(mask); out = []
    for y in range(h):
        for x in range(w):
            if mask[y, x] and not seen[y, x]:
                st = [(x, y)]; seen[y, x] = True; cells = []
                while st:
                    cx, cy = st.pop(); cells.append((cx, cy))
                    for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
                        if 0 <= nx < w and 0 <= ny < h and mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True; st.append((nx, ny))
                out.append(cells)
    return out


def split_components(lab, colors):
    nxt = lab.max() + 1
    for l in sorted(set(lab.flatten())):
        parts = comps4(lab, lab == l)
        parts.sort(key=len, reverse=True)
        for p in parts[1:]:
            for x, y in p: lab[y, x] = nxt
            colors[nxt] = colors[l]; nxt += 1


def has_hole(lab, l):
    h, w = lab.shape
    pad = np.pad(lab != l, 1, constant_values=True)
    seen = np.zeros_like(pad); st = [(0, 0)]; seen[0, 0] = True
    while st:
        x, y = st.pop()
        for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= nx < w + 2 and 0 <= ny < h + 2 and pad[ny, nx] and not seen[ny, nx]:
                seen[ny, nx] = True; st.append((nx, ny))
    return bool((pad & ~seen).any())


def cut_holes(lab, colors, log):
    changed = True
    while changed:
        changed = False
        for l in sorted(set(lab.flatten())):
            if not has_hole(lab, l): continue
            h, w = lab.shape
            ys, xs = np.nonzero(lab == l)
            pad = np.pad(lab != l, 1, constant_values=True)
            # hole cells: not-l cells unreachable from the outside
            seen = np.zeros_like(pad); st = [(0, 0)]; seen[0, 0] = True
            while st:
                x, y = st.pop()
                for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                    if 0 <= nx < w + 2 and 0 <= ny < h + 2 and pad[ny, nx] and not seen[ny, nx]:
                        seen[ny, nx] = True; st.append((nx, ny))
            hy, hx = np.nonzero((pad & ~seen)[1:-1, 1:-1])
            cxm, cym = int(hx.mean()), int(hy.mean())
            done = False
            for axis in (0, 1):
                for off in sorted(range(-6, 7), key=abs):
                    t = lab.copy(); n = lab.max() + 1
                    if axis == 0: sel = (lab == l) & (np.arange(w)[None, :] >= cxm + off)
                    else: sel = (lab == l) & (np.arange(h)[:, None] >= cym + off)
                    if not sel.any() or sel.sum() == (lab == l).sum(): continue
                    t[sel] = n; tc = dict(colors); tc[n] = colors[l]
                    split_components(t, tc)
                    ids = [k for k in set(t[lab == l].flatten())]
                    if all(not has_hole(t, k) for k in ids):
                        lab[:] = t; colors.update(tc); log.append(f"hole piece {l} cut {'x' if axis == 0 else 'y'}={cxm + off if axis == 0 else cym + off}")
                        done = True; break
                if done: break
            assert done, f"cannot cut hole of {l}"
            changed = True; break


def border_len(lab, a, b):
    n = (lab[:, 1:] == a) & (lab[:, :-1] == b); n2 = (lab[:, 1:] == b) & (lab[:, :-1] == a)
    m = (lab[1:] == a) & (lab[:-1] == b); m2 = (lab[1:] == b) & (lab[:-1] == a)
    return int(n.sum() + n2.sum() + m.sum() + m2.sum())


def merge_small(lab, colors, log):
    while True:
        ids, cnt = np.unique(lab, return_counts=True)
        small = [(c, i) for i, c in zip(ids, cnt) if c < MIN_PX]
        if not small: return
        c, i = min(small)
        best, bl = None, -1
        for j in ids:
            if j != i:
                b = border_len(lab, i, j)
                if b > bl: bl, best = b, j
        log.append(f"speck {i} ({c}px) merged into {best}")
        lab[lab == i] = best


def fix_pinches(lab, colors, log):
    h, w = lab.shape
    for _ in range(50):
        ch = False
        for y in range(h - 1):
            for x in range(w - 1):
                a, b, c, d = lab[y, x], lab[y, x + 1], lab[y + 1, x], lab[y + 1, x + 1]
                if a == d and a != b and a != c:
                    # a touches itself diagonally; give the pixel b to a (or c, whichever is smaller)
                    tgt = (x + 1, y) if (lab == b).sum() <= (lab == c).sum() else (x, y + 1)
                    lab[tgt[1], tgt[0]] = a; ch = True
                elif b == c and b != a and b != d:
                    tgt = (x, y) if (lab == a).sum() <= (lab == d).sum() else (x + 1, y + 1)
                    lab[tgt[1], tgt[0]] = b; ch = True
        if not ch: return
    raise AssertionError("pinches remain")


def repair(lab, colors, log):
    for _ in range(30):
        fix_pinches(lab, colors, log)
        n0 = len(set(lab.flatten()))
        split_components(lab, colors)
        merge_small(lab, colors, log)
        cut_holes(lab, colors, log)
        fix_pinches(lab, colors, log)
        if all(len(comps4(lab, lab == l)) == 1 and not has_hole(lab, l) for l in set(lab.flatten())) and not _pinch(lab): break
    else:
        raise AssertionError("repair did not converge")
    dense = {l: i for i, l in enumerate(sorted(set(lab.flatten())))}
    out = np.vectorize(dense.get)(lab); col = {dense[l]: colors[l] for l in dense}
    return out, col


def _pinch(lab):
    a, b, c, d = lab[:-1, :-1], lab[:-1, 1:], lab[1:, :-1], lab[1:, 1:]
    return bool(((a == d) & (a != b) & (a != c)).any() or ((b == c) & (b != a) & (b != d)).any())


# ---------------------------------------------------------------- graph
def trace(lab):
    h, w = lab.shape
    def cell(x, y): return -1 if x < 0 or y < 0 or x >= w or y >= h else int(lab[y, x])
    adj = defaultdict(list)  # vertex -> neighbours across existing border edges
    for y in range(h + 1):
        for x in range(w):
            if cell(x, y - 1) != cell(x, y): adj[(x, y)].append((x + 1, y)); adj[(x + 1, y)].append((x, y))
    for y in range(h):
        for x in range(w + 1):
            if cell(x - 1, y) != cell(x, y): adj[(x, y)].append((x, y + 1)); adj[(x, y + 1)].append((x, y))
    corners = {(0, 0), (w, 0), (0, h), (w, h)}
    junction = {v for v, n in adj.items() if len(n) != 2 or v in corners}
    used = set()
    def key(u, v): return (u, v) if u < v else (v, u)
    chains = []
    def walk(start, first):
        path = [start, first]; used.add(key(start, first))
        while path[-1] not in junction and path[-1] != start:
            cur = path[-1]; prev = path[-2]
            nxt = [n for n in adj[cur] if n != prev][0]
            used.add(key(cur, nxt)); path.append(nxt)
        return path
    for v in sorted(junction):
        for n in adj[v]:
            if key(v, n) not in used: chains.append(walk(v, n))
    for v in sorted(adj):
        for n in adj[v]:
            if key(v, n) not in used:
                junction.add(v); chains.append(walk(v, n))
    def right(u, v):
        dx, dy = v[0] - u[0], v[1] - u[1]
        px, py = (u[0] + v[0]) / 2 - dy * 0.5, (u[1] + v[1]) / 2 + dx * 0.5
        return cell(math.floor(px), math.floor(py))
    return chains, right


def gauss(path, sigma=None):
    SIGMA_ = sigma or SIGMA
    n = len(path)
    if n <= 3: return [(float(x), float(y)) for x, y in path]
    r = int(math.ceil(3 * SIGMA_)); ker = [math.exp(-0.5 * (k / SIGMA_) ** 2) for k in range(-r, r + 1)]
    def at(i):
        if i < 0: return (2 * path[0][0] - path[min(-i, n - 1)][0], 2 * path[0][1] - path[min(-i, n - 1)][1])
        if i >= n: j = max(2 * (n - 1) - i, 0); return (2 * path[-1][0] - path[j][0], 2 * path[-1][1] - path[j][1])
        return path[i]
    out = []
    for i in range(n):
        sx = sy = sw = 0.0
        for k, wgt in zip(range(-r, r + 1), ker):
            px, py = at(i + k); sx += px * wgt; sy += py * wgt; sw += wgt
        out.append((sx / sw, sy / sw))
    out[0] = (float(path[0][0]), float(path[0][1])); out[-1] = (float(path[-1][0]), float(path[-1][1]))
    return out


def dp(pts, eps):
    if len(pts) < 3: return list(range(len(pts)))
    a, b = pts[0], pts[-1]; dx, dy = b[0] - a[0], b[1] - a[1]; L = math.hypot(dx, dy)
    best, bi = -1, 0
    for i in range(1, len(pts) - 1):
        d = math.hypot(pts[i][0] - a[0], pts[i][1] - a[1]) if L == 0 else abs(dx * (a[1] - pts[i][1]) - dy * (a[0] - pts[i][0])) / L
        if d > best: best, bi = d, i
    if best <= eps: return [0, len(pts) - 1]
    l = dp(pts[:bi + 1], eps); r = dp(pts[bi:], eps)
    return l + [bi + i for i in r[1:]]


def rnd(v): return round(v, DEC)


def fit(path, w, h, level=0):
    a, b = path[0], path[-1]
    on_frame = all(p[0] == 0 for p in path) or all(p[0] == w for p in path) or all(p[1] == 0 for p in path) or all(p[1] == h for p in path)
    if on_frame or len(path) <= 2:
        return [(a, a, b, b)]
    # level 0 = normal; 1 = weaker smoothing (used when the normal fit crosses a neighbour); 2 = raw lattice polyline
    sm = gauss(path, (SIGMA, 0.7)[min(level, 1)]) if level < 2 else [(float(x), float(y)) for x, y in path]
    keep = dp(sm, (DP_EPS, 0.2, 0.0)[level]); P = [sm[i] for i in keep]
    P[0] = (float(a[0]), float(a[1])); P[-1] = (float(b[0]), float(b[1]))
    P = [(rnd(x), rnd(y)) for x, y in P]
    segs = []
    for s in range(len(P) - 1):
        p0 = P[max(s - 1, 0)]; p1 = P[s]; p2 = P[s + 1]; p3 = P[min(s + 2, len(P) - 1)]
        if level >= 2:  # straight cubic: cannot overshoot
            segs.append((p1, (rnd(p1[0] + (p2[0] - p1[0]) / 3), rnd(p1[1] + (p2[1] - p1[1]) / 3)), (rnd(p1[0] + 2 * (p2[0] - p1[0]) / 3), rnd(p1[1] + 2 * (p2[1] - p1[1]) / 3)), p2)); continue
        c1 = (rnd(p1[0] + (p2[0] - p0[0]) / 6), rnd(p1[1] + (p2[1] - p0[1]) / 6))
        c2 = (rnd(p2[0] - (p3[0] - p1[0]) / 6), rnd(p2[1] - (p3[1] - p1[1]) / 6))
        segs.append((p1, c1, c2, p2))
    return segs


def build(lab, colors, tr, levels):
    h, w = lab.shape
    chains, right = tr
    edges = []  # list of segs
    byRegion = defaultdict(list)  # region -> list of (edge idx, forward, start vertex, end vertex)
    for ch in chains:
        r = right(ch[0], ch[1]); l = right(ch[1], ch[0])
        segs = fit(ch, w, h, levels.get(len(edges), 0)); idx = len(edges); edges.append(segs)
        if r >= 0: byRegion[r].append((idx, True, ch[0], ch[-1]))
        if l >= 0: byRegion[l].append((idx, False, ch[-1], ch[0]))
    faces = []
    for r in range(len(colors)):
        items = byRegion[r]; start = {}
        for it in items:
            assert it[2] not in start, f"region {r}: branching at {it[2]}"
            start[it[2]] = it
        first = min(items, key=lambda i: i[2]); ring = [first]; cur = first
        while True:
            cur = start[cur[3]]
            if cur is first: break
            ring.append(cur)
        assert len(ring) == len(items), f"region {r}: ring covers {len(ring)} of {len(items)}"
        faces.append([(i[0], i[1]) for i in ring])
    return edges, faces


def flat(seg, n=10):  # same fixed flattening as MGeo.FLATTEN on the phone
    p0, c1, c2, p3 = seg
    out = []
    for i in range(n):
        t = i / n; u = 1 - t
        out.append((u**3 * p0[0] + 3 * u * u * t * c1[0] + 3 * u * t * t * c2[0] + t**3 * p3[0],
                    u**3 * p0[1] + 3 * u * u * t * c1[1] + 3 * u * t * t * c2[1] + t**3 * p3[1]))
    return out


def face_poly(edges, ring):
    pts = []
    for idx, fwd in ring:
        segs = edges[idx] if fwd else [(s[3], s[2], s[1], s[0]) for s in reversed(edges[idx])]
        for s in segs: pts += flat(s)
    return pts


def area(p): return sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p))) / 2


def verify(edges, faces, w, h):
    probs = []
    total = 0
    for i, ring in enumerate(faces):
        poly = face_poly(edges, ring); a = area(poly); total += a
        if a <= 0: probs.append(f"face {i} orientation/area {a}")
    if abs(total - w * h) > 1e-6 * w * h: probs.append(f"area sum {total} != {w * h}")
    # chord crossings between different edges (grid-accelerated)
    chords = []
    for e, segs in enumerate(edges):
        pts = []
        for s in segs: pts += flat(s)
        pts.append(segs[-1][3])
        for k in range(len(pts) - 1): chords.append((pts[k], pts[k + 1], e))
    cellsz = 8.0; grid = defaultdict(list)
    for ci, (a, b, e) in enumerate(chords):
        for gx in range(int(min(a[0], b[0]) // cellsz), int(max(a[0], b[0]) // cellsz) + 1):
            for gy in range(int(min(a[1], b[1]) // cellsz), int(max(a[1], b[1]) // cellsz) + 1): grid[(gx, gy)].append(ci)
    def orient(p, q, r): return (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0])
    bad = set()
    for lst in grid.values():
        for i in range(len(lst)):
            for j in range(i + 1, len(lst)):
                A, B = chords[lst[i]], chords[lst[j]]
                if A[2] == B[2] and abs(lst[i] - lst[j]) <= 1: continue  # consecutive chords of one edge only touch
                o1, o2, o3, o4 = orient(A[0], A[1], B[0]), orient(A[0], A[1], B[1]), orient(B[0], B[1], A[0]), orient(B[0], B[1], A[1])
                if o1 * o2 < -1e-9 and o3 * o4 < -1e-9: bad.add((A[2], B[2]))
    verify.bad = sorted({e for pr in bad for e in pr})
    if bad: probs.append(f"{len(bad)} crossing edge pairs, e.g. {sorted(bad)[:5]}")
    # border edges used once, interior twice
    use = defaultdict(int)
    for ring in faces:
        for idx, _ in ring: use[idx] += 1
    for e, n in use.items():
        s = edges[e]; fr = len(s) == 1 and s[0][0] == s[0][1] and ((s[0][0][0] == s[0][3][0] and s[0][0][0] in (0, w)) or (s[0][0][1] == s[0][3][1] and s[0][0][1] in (0, h)))
        if n != (1 if fr else 2): probs.append(f"edge {e} used {n}x")
    return probs


def write(path, w, h, edges, faces, colors):
    def f(v): return ("%.*f" % (DEC, v)).rstrip("0").rstrip(".") if DEC else str(int(v))
    L = [f"MZ1 {w} {h}"]
    for segs in edges:
        s = [f(segs[0][0][0]), f(segs[0][0][1])]
        for p0, c1, c2, p3 in segs: s += [f(c1[0]), f(c1[1]), f(c2[0]), f(c2[1]), f(p3[0]), f(p3[1])]
        L.append("e " + " ".join(s))
    for i, ring in enumerate(faces):
        L.append("f " + colors[i] + " " + " ".join(str((e + 1) * (1 if fw else -1)) for e, fw in ring))
    open(path, "w").write("\n".join(L) + "\n")


def preview(items, out):
    from PIL import Image, ImageDraw
    S = 3; tiles = []
    for c, edges, faces, colors in items:
        im = Image.new("RGB", (c["w"] * S, c["h"] * S), "white"); d = ImageDraw.Draw(im)
        for i, ring in enumerate(faces):
            poly = [(x * S, y * S) for x, y in face_poly(edges, ring)]
            d.polygon(poly, fill="#" + colors[i], outline="#20232b")
        tiles.append(im)
    W = max(t.width for t in tiles); H = max(t.height for t in tiles)
    sheet = Image.new("RGB", (W * 3, H * 5), "white")
    for k, t in enumerate(tiles): sheet.paste(t, ((k % 3) * W, (k // 3) * H))
    sheet.save(out)


def main():
    src = sys.argv[1]; outdir = sys.argv[2] if len(sys.argv) > 2 and not sys.argv[2].startswith("--") else "app/src/main/resources/mosaic/art"
    prev = sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None
    os.makedirs(outdir, exist_ok=True)
    items = []; total = 0
    for c, key in zip(parse(src), KEYS):
        lab = rasterise(c); orig = len(c["pieces"])
        colors = {i: p[1] for i, p in enumerate(c["pieces"])}; log = []
        lab, colors = repair(lab, colors, log)
        tr = trace(lab); levels = {}
        for _ in range(4):
            edges, faces = build(lab, colors, tr, levels)
            probs = verify(edges, faces, c["w"], c["h"])
            if not probs: break
            for e in verify.bad: levels[e] = min(levels.get(e, 0) + 1, 2)
            log.append(f"refit edges {verify.bad}")
        cols = [colors[i] for i in range(len(faces))]
        p = os.path.join(outdir, key + ".mz"); write(p, c["w"], c["h"], edges, faces, cols); sz = os.path.getsize(p); total += sz
        print(f"{c['id']} {key:12s} {c['w']}x{c['h']} sectors {orig}->{len(faces)} edges {len(edges)} bytes {sz} {'OK' if not probs else probs}")
        for l in log: print("    ", l)
        items.append((c, edges, faces, cols))
    print("total bytes", total)
    if prev: preview(items, prev)


if __name__ == "__main__":
    main()

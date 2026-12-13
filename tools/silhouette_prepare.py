#!/usr/bin/env python3
"""Catalog preparation: splits the owner's text bundle (file name line + SVG) into clean SVG files.

Only the tracing artefacts of the source are removed: sub-contours of a path whose area is below MIN_AREA board units
(pin-holes, slivers) and whole pieces below it (the ground line under the eagle and the motorcycle). Geometry of the real contours is copied unchanged.
Usage: silhouette_prepare.py bundle.txt out_dir
"""
import re, sys, os

MIN_AREA = 30.0  # board units^2 on the 100 x 100 viewBox; real contours are > 1000, artefacts < 30


def area(d):
    n = list(map(float, re.findall(r'-?\d+\.?\d*(?:[eE][+-]?\d+)?', d)))
    p = list(zip(n[0::2], n[1::2]))
    return abs(sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p)))) / 2


def clean_path(d):
    subs = [s.strip() for s in re.split(r'(?=M)', d) if s.strip()]
    keep = [s for s in subs if area(s) >= MIN_AREA]
    if len(keep) != 1:
        raise SystemExit(f'expected exactly one real contour, found {len(keep)}')
    return keep[0]


def main(bundle, out):
    os.makedirs(out, exist_ok=True)
    cur, files = None, {}
    for line in open(bundle, encoding='utf-8').read().split('\n'):
        if line.strip().endswith('.svg') and '<' not in line:
            cur = line.strip(); files[cur] = []
        elif cur:
            files[cur].append(line)
    for name, lines in files.items():
        s = '\n'.join(lines).strip()
        # whole pieces thinner than MIN_AREA (the ground line under the eagle and the motorcycle) are decoration, not playable pieces
        def piece(m):
            return '' if m.group(1).startswith('piece') and area(m.group(2)) < MIN_AREA else m.group(0)
        s = re.sub(r'<path id="([^"]*)"[^>]*? d="([^"]*)"[^>]*/>', piece, s)
        s = re.sub(r' d="([^"]*)"', lambda m: ' d="%s"' % clean_path(m.group(1)), s)
        s = s.replace('<path id="outline" fill="none"', '<path id="silhouette" fill="none"')
        s = re.sub(r'<g id="pieces"[^>]*>', '<g id="pieces">', s)
        s = s.replace('><path', '>\n<path').replace('</g>', '\n</g>')
        open(os.path.join(out, name), 'w', encoding='utf-8').write(s + '\n')
        print(name, len(s))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])

#!/usr/bin/env python3
"""Stage 4D: comparison gallery of professional emoji SVGs for Rebus (Noto / Fluent Flat / Twemoji), pinned to commits.

Downloads only the 20 sample files into <out>/src, rasterises them (cairosvg) on light and dark backgrounds into
<out>/gallery.png and writes <out>/sources.tsv (concept, library, url, licence). Nothing is added to the app.
Usage: rebus_svg_gallery.py <out-dir>
"""
import io, os, subprocess, sys, urllib.request
import cairosvg
from PIL import Image, ImageDraw

NOTO = "v2.038"  # tag with the svg/ directory (main no longer has it)
TWE = "b6b55fef1e8636b540a6d016a4729ca8cdf2e60b"
FLU = "1ffb34c752ecf5d402f04cfb4b392c77f57c54bc"
# concept, codepoint (hex), Fluent folder
ITEMS = [
    ("eagle", "1f985", "Eagle"), ("sheep", "1f411", "Ewe"), ("goat", "1f410", "Goat"), ("rabbit", "1f407", "Rabbit"),
    ("hand", "270b", "Raised hand"), ("arm_bent", "1f4aa", "Flexed biceps"), ("leg", "1f9b5", "Leg"), ("foot", "1f9b6", "Foot"),
    ("nose", "1f443", "Nose"), ("ear", "1f442", "Ear"), ("eye", "1f441", "Eye"), ("tooth", "1f9b7", "Tooth"),
    ("hair", "1f9b1", "Curly hair"), ("tail", None, None), ("wing", "1fabd", "Wing"), ("apple", "1f34e", "Red apple"),
    ("key", "1f511", "Key"), ("clock", "1f550", "One oclock"), ("house", "1f3e0", "House"), ("car", "1f697", "Automobile"),
]


def get(url):
    try:
        return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "lm"}), timeout=30).read()
    except Exception:
        return None


_TREE = None


def fluent_path(folder):
    """Flat SVG of a Fluent folder from the pinned tree; the Default skin tone when the emoji has tones."""
    global _TREE
    if _TREE is None:
        out = subprocess.run(["gh", "api", f"repos/microsoft/fluentui-emoji/git/trees/{FLU}?recursive=1", "--jq", ".tree[].path"],
                             capture_output=True, text=True).stdout.split("\n")
        _TREE = [p for p in out if p.endswith(".svg") and "/Flat/" in p]
    c = [p for p in _TREE if p.startswith(f"assets/{folder}/")]
    c = [p for p in c if p.count("/") == 3 or "/Default/" in p]
    return c[0] if c else None


def urls(cp, folder):
    from urllib.parse import quote
    if cp is None:
        return {}
    fp = fluent_path(folder)
    d = {
        "noto": f"https://raw.githubusercontent.com/googlefonts/noto-emoji/{NOTO}/svg/emoji_u{cp}.svg",
        "twemoji": f"https://raw.githubusercontent.com/jdecked/twemoji/{TWE}/assets/svg/{cp}.svg",
    }
    if fp:
        d["fluent"] = f"https://raw.githubusercontent.com/microsoft/fluentui-emoji/{FLU}/{quote(fp)}"
    return d


def main(out):
    os.makedirs(out + "/src", exist_ok=True)
    libs = ["noto", "fluent", "twemoji"]
    lic = {"noto": "Apache-2.0", "fluent": "MIT", "twemoji": "CC-BY-4.0"}
    S = 96
    im = Image.new("RGB", (150 + len(libs) * 2 * (S + 6), len(ITEMS) * (S + 8) + 24), "#888")
    dr = ImageDraw.Draw(im)
    tsv = []
    for r, (name, cp, folder) in enumerate(ITEMS):
        y = 24 + r * (S + 8)
        dr.text((4, y + 40), name, fill="white")
        for c, lib in enumerate(libs):
            u = urls(cp, folder).get(lib)
            data = get(u) if u else None
            tsv.append(f"{name}\t{lib}\t{u or '-'}\t{lic[lib]}\t{'ok' if data else 'MISSING'}")
            for k, bg in enumerate(("#ffffff", "#22202e")):
                x = 150 + (c * 2 + k) * (S + 6)
                dr.rectangle([x, y, x + S, y + S], fill=bg)
                if data:
                    open(f"{out}/src/{name}_{lib}.svg", "wb").write(data)
                    try:
                        png = cairosvg.svg2png(bytestring=data, output_width=S, output_height=S)
                        t = Image.open(io.BytesIO(png)).convert("RGBA")
                        im.paste(t, (x, y), t)
                    except Exception as e:
                        dr.text((x + 4, y + 40), "render err", fill="red")
                        tsv[-1] += f"\trender-error {type(e).__name__}"
    for c, lib in enumerate(libs):
        dr.text((150 + c * 2 * (S + 6), 4), lib + " (light | dark)", fill="white")
    im.save(out + "/gallery.png")
    open(out + "/sources.tsv", "w").write("\n".join(tsv) + "\n")
    print("\n".join(l for l in tsv if "MISSING" in l or "error" in l) or "all present")


if __name__ == "__main__":
    main(sys.argv[1])

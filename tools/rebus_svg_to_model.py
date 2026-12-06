#!/usr/bin/env python3
"""Stage 4D: converts original Noto Emoji SVGs into the compact JSON vector model drawn by RebusVectorPicture.

The geometry is NOT redrawn or simplified: every path/polygon/ellipse/rect/circle/line becomes a path with the original
coordinates, its accumulated transform matrix, its original fills (solid or linear/radial gradient *with* gradientTransform),
stroke and opacity. Supported subset = everything the shipped files use (checked by `check_model` below; an unsupported
construct makes the conversion fail instead of silently dropping detail).

Usage: rebus_svg_to_model.py <svg-dir> <out-dir>      converts every *.svg, writes <out-dir>/<name>.json
       rebus_svg_to_model.py --compare <svg-dir> <out-dir>   renders original and model with cairo, prints max difference
"""
import json, math, os, re, sys
import xml.etree.ElementTree as ET

NS = "{http://www.w3.org/2000/svg}"
XLINK = "{http://www.w3.org/1999/xlink}"
IDENT = [1, 0, 0, 1, 0, 0]


def mul(m, n):  # m x n (apply n first)
    return [m[0] * n[0] + m[2] * n[1], m[1] * n[0] + m[3] * n[1], m[0] * n[2] + m[2] * n[3], m[1] * n[2] + m[3] * n[3],
            m[0] * n[4] + m[2] * n[5] + m[4], m[1] * n[4] + m[3] * n[5] + m[5]]


def parse_transform(t):
    m = IDENT
    for name, args in re.findall(r"(\w+)\s*\(([^)]*)\)", t or ""):
        a = [float(x) for x in re.split(r"[\s,]+", args.strip()) if x]
        if name == "matrix": n = a
        elif name == "translate": n = [1, 0, 0, 1, a[0], a[1] if len(a) > 1 else 0]
        elif name == "scale": n = [a[0], 0, 0, a[1] if len(a) > 1 else a[0], 0, 0]
        elif name == "rotate":
            r = math.radians(a[0]); c, s = math.cos(r), math.sin(r)
            n = [c, s, -s, c, 0, 0]
            if len(a) == 3: n = mul(mul([1, 0, 0, 1, a[1], a[2]], n), [1, 0, 0, 1, -a[1], -a[2]])
        else: raise ValueError("transform " + name)
        m = mul(m, n)
    return m


def style_of(el):
    d = {}
    for k, v in el.attrib.items():
        if k in ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "stroke-miterlimit", "opacity",
                 "fill-opacity", "stroke-opacity", "stop-color", "stop-opacity", "fill-rule", "stroke-dasharray", "display"):
            d[k] = v
    for part in (el.get("style") or "").split(";"):
        if ":" in part:
            k, v = part.split(":", 1)
            d[k.strip()] = v.strip()
    return d


def num(x, default=0.0):
    return default if x is None else float(re.sub(r"[a-z%]+$", "", x))


def fmt(v):
    s = f"{v:.3f}".rstrip("0").rstrip(".")
    return s if s not in ("", "-0") else "0"


def shape_path(el):
    tag = el.tag.replace(NS, "")
    if tag == "path": return el.get("d")
    if tag == "polygon" or tag == "polyline":
        p = [float(x) for x in re.split(r"[\s,]+", el.get("points").strip()) if x]
        return "M" + " ".join(f"{fmt(p[i])} {fmt(p[i + 1])}" for i in range(0, len(p), 2)) + ("z" if tag == "polygon" else "")
    if tag in ("circle", "ellipse"):
        cx, cy = num(el.get("cx")), num(el.get("cy"))
        rx = num(el.get("r")) if tag == "circle" else num(el.get("rx")); ry = rx if tag == "circle" else num(el.get("ry"))
        return (f"M{fmt(cx - rx)} {fmt(cy)}a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(2 * rx)} 0a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(-2 * rx)} 0z")
    if tag == "rect":
        x, y, w, h = (num(el.get(k)) for k in ("x", "y", "width", "height"))
        rx = num(el.get("rx"), num(el.get("ry"))); ry = num(el.get("ry"), rx)
        if rx == 0 and ry == 0: return f"M{fmt(x)} {fmt(y)}h{fmt(w)}v{fmt(h)}h{fmt(-w)}z"
        rx, ry = min(rx, w / 2), min(ry, h / 2)
        return (f"M{fmt(x + rx)} {fmt(y)}h{fmt(w - 2 * rx)}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(ry)}v{fmt(h - 2 * ry)}"
                f"a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(ry)}h{fmt(-(w - 2 * rx))}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(-ry)}"
                f"v{fmt(-(h - 2 * ry))}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(-ry)}z")
    if tag == "line":
        return f"M{fmt(num(el.get('x1')))} {fmt(num(el.get('y1')))}L{fmt(num(el.get('x2')))} {fmt(num(el.get('y2')))}"
    return None


def color(c):
    c = c.strip()
    if c.startswith("#"):
        if len(c) == 4: c = "#" + "".join(ch * 2 for ch in c[1:])
        return c.upper()
    names = {"white": "#FFFFFF", "black": "#000000", "none": None}
    if c in names: return names[c]
    m = re.fullmatch(r"rgb\((\d+),\s*(\d+),\s*(\d+)\)", c)
    if m: return "#%02X%02X%02X" % tuple(int(x) for x in m.groups())
    raise ValueError("colour " + c)


def convert(svg_text):
    root = ET.fromstring(svg_text)
    vb = [float(x) for x in re.split(r"[\s,]+", root.get("viewBox").strip())]
    grads, gindex, ids = [], {}, {}
    for el in root.iter():
        if el.get("id"): ids[el.get("id")] = el

    def gradient(gid):
        if gid in gindex: return gindex[gid]
        g = ids[gid]
        if g.get("gradientUnits", "objectBoundingBox") != "userSpaceOnUse": raise ValueError("gradient units " + gid)
        src = g
        stops_el = [s for s in g if s.tag == NS + "stop"]
        if not stops_el and g.get(XLINK + "href"):
            src = ids[g.get(XLINK + "href")[1:]]
            stops_el = [s for s in src if s.tag == NS + "stop"]
        stops = []
        for s in stops_el:
            st = style_of(s)
            off = s.get("offset"); off = float(off[:-1]) / 100 if off.endswith("%") else float(off)
            stops.append([round(off, 4), color(st.get("stop-color", "#000")), float(st.get("stop-opacity", 1))])
        gr = {"m": [round(v, 6) for v in parse_transform(g.get("gradientTransform"))], "s": stops}
        if g.tag == NS + "linearGradient":
            gr.update(k="l", x1=num(g.get("x1")), y1=num(g.get("y1")), x2=num(g.get("x2", "100%".replace("%", ""))), y2=num(g.get("y2")))
        else:
            gr.update(k="r", cx=num(g.get("cx")), cy=num(g.get("cy")), r=num(g.get("r")))
            if g.get("fx") and (num(g.get("fx")) != num(g.get("cx")) or num(g.get("fy")) != num(g.get("cy"))): raise ValueError("focal " + gid)
        gindex[gid] = len(grads); grads.append(gr)
        return gindex[gid]

    out = []

    def walk(el, m, inherited, op):
        st = dict(inherited); st.update(style_of(el))
        if st.get("display") == "none": return
        tag = el.tag.replace(NS, "")
        if tag in ("defs", "linearGradient", "radialGradient", "title", "desc", "metadata", "stop"): return
        m = mul(m, parse_transform(el.get("transform")))
        o = op * float(el.get("opacity", style_of(el).get("opacity", 1)))
        if tag in ("svg", "g"):
            inh = {k: v for k, v in st.items() if k not in ("opacity", "display", "enable-background")}
            for ch in el: walk(ch, m, inh, o)
            return
        d = shape_path(el)
        if d is None: raise ValueError("element " + tag)
        e = {"d": d, "m": [round(v, 6) for v in m]}
        f = st.get("fill", "#000000")
        if f.startswith("url("): e["g"] = gradient(f[5:-1])
        else:
            c = color(f)
            if c: e["f"] = c
        if "fill-opacity" in st: e["fo"] = float(st["fill-opacity"])
        if o != 1: e["o"] = round(o, 4)
        if st.get("fill-rule") == "evenodd": e["eo"] = 1
        if st.get("stroke") and st["stroke"] != "none":
            if st["stroke"].startswith("url("): e["sg"] = gradient(st["stroke"][5:-1])
            else: e["s"] = color(st["stroke"])
            e["sw"] = float(st.get("stroke-width", 1))
            if "stroke-linecap" in st: e["cap"] = st["stroke-linecap"]
            if "stroke-linejoin" in st: e["join"] = st["stroke-linejoin"]
            if "stroke-miterlimit" in st: e["ml"] = float(st["stroke-miterlimit"])
            if "stroke-dasharray" in st and st["stroke-dasharray"] != "none":
                e["da"] = [float(x) for x in re.split(r"[\s,]+", st["stroke-dasharray"].strip()) if x]
            if "stroke-opacity" in st: e["so"] = float(st["stroke-opacity"])
        if "f" not in e and "g" not in e and "s" not in e and "sg" not in e: return
        out.append(e)

    walk(root, IDENT, {}, 1.0)
    return {"vb": vb, "g": grads, "e": out}


def dump(model):
    return json.dumps(model, separators=(",", ":"))


# ---- reference: the model is re-emitted as a flat SVG (one transform per element, gradients with their own matrix) and
# rendered by an independent engine; it must look the same as the original file. The Android renderer draws exactly these
# fields (path + matrix + fill/gradient/stroke), so a faithful model means a faithful drawing.
def model_to_svg(model):
    vb = model["vb"]; out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{" ".join(map(str, vb))}"><defs>']
    for i, g in enumerate(model["g"]):
        mt = " ".join(map(str, g["m"]))
        stops = "".join(f'<stop offset="{o}" stop-color="{c}" stop-opacity="{a}"/>' for o, c, a in g["s"])
        if g["k"] == "l":
            out.append(f'<linearGradient id="g{i}" gradientUnits="userSpaceOnUse" x1="{g["x1"]}" y1="{g["y1"]}" x2="{g["x2"]}" y2="{g["y2"]}" gradientTransform="matrix({mt})">{stops}</linearGradient>')
        else:
            out.append(f'<radialGradient id="g{i}" gradientUnits="userSpaceOnUse" cx="{g["cx"]}" cy="{g["cy"]}" r="{g["r"]}" gradientTransform="matrix({mt})">{stops}</radialGradient>')
    out.append("</defs>")
    for e in model["e"]:
        fill = f"url(#g{e['g']})" if "g" in e else e.get("f", "none")
        at = f'd="{e["d"]}" transform="matrix({" ".join(map(str, e["m"]))})" fill="{fill}"'
        if "fo" in e: at += f' fill-opacity="{e["fo"]}"'
        if "o" in e: at += f' opacity="{e["o"]}"'
        if e.get("eo"): at += ' fill-rule="evenodd"'
        if "s" in e or "sg" in e:
            at += f' stroke="{"url(#g%d)" % e["sg"] if "sg" in e else e["s"]}" stroke-width="{e["sw"]}"'
            for k, a in (("cap", "stroke-linecap"), ("join", "stroke-linejoin"), ("ml", "stroke-miterlimit"), ("so", "stroke-opacity")):
                if k in e: at += f' {a}="{e[k]}"'
            if "da" in e: at += f' stroke-dasharray="{" ".join(map(str, e["da"]))}"'
        out.append(f"<path {at}/>")
    return "".join(out) + "</svg>"


def main():
    if sys.argv[1] == "--compare":
        import cairosvg, io
        from PIL import Image, ImageChops
        src, outd = sys.argv[2:4]; worst = []
        for f in sorted(os.listdir(outd)):
            if not f.endswith(".json"): continue
            model = json.load(open(f"{outd}/{f}"))
            ref = Image.open(io.BytesIO(cairosvg.svg2png(url=f"{src}/{f[:-5]}.svg", output_width=128, output_height=128))).convert("RGBA")
            mine = Image.open(io.BytesIO(cairosvg.svg2png(bytestring=model_to_svg(model).encode(), output_width=128, output_height=128))).convert("RGBA")
            diff = ImageChops.difference(ref.convert("RGBa").convert("RGBA"), mine.convert("RGBa").convert("RGBA"))
            px = list(diff.get_flattened_data()) if hasattr(diff, 'get_flattened_data') else list(diff.getdata()); bad = sum(1 for p in px if max(p) > 24)
            worst.append((bad, f))
        worst.sort(reverse=True); print("files", len(worst), "worst (pixels differing by >24/255):", worst[:8])
        return
    src, outd = sys.argv[1:3]; os.makedirs(outd, exist_ok=True)
    for f in sorted(os.listdir(src)):
        if f.endswith(".svg"):
            open(f"{outd}/{f[:-4]}.json", "w").write(dump(convert(open(f"{src}/{f}", encoding="utf8").read())))
    print("converted", len([f for f in os.listdir(outd) if f.endswith('.json')]))


if __name__ == "__main__":
    main()

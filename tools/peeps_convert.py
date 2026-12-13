#!/usr/bin/env python3 -I
"""
Turns the Open Peeps parts (Pablo Stanley, CC0 1.0, as packaged in @dicebear/open-peeps) into one text asset the
keyboard draws with Android's Path, so the app has no SVG parser and no dependency.

  python3 -I tools/peeps_convert.py <extracted package dir> app/src/main/assets/peeps.txt

The package's JavaScript is only READ as text here, never run. Every part is baked onto the 704x704 canvas
(the placement offsets and group transforms are applied, relative commands and arcs become absolute curves).
Asset format, one record per line:
  part <kind> <name>
  p <fill> <e|n> <stroke|-> <width> <path>   fill: #rrggbb, @skin, @clothing, @hair, or -; path: M/L/C/Z, absolute
"""
import math, re, sys

pkg, out = sys.argv[1].rstrip('/'), sys.argv[2]
read = lambda p: open(f'{pkg}/lib/{p}', encoding='utf-8').read()
NUM = re.compile(r'[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?')

def arc(x0, y0, rx, ry, rot, large, sweep, x, y):
    """SVG endpoint arc -> list of cubic segments (c1x,c1y,c2x,c2y,x,y)."""
    if rx == 0 or ry == 0 or (x0 == x and y0 == y): return [(x0, y0, x, y, x, y)]
    rx, ry, phi = abs(rx), abs(ry), math.radians(rot)
    c, s = math.cos(phi), math.sin(phi)
    dx, dy = (x0 - x) / 2, (y0 - y) / 2
    x1, y1 = c * dx + s * dy, -s * dx + c * dy
    lam = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry)
    if lam > 1: rx, ry = rx * math.sqrt(lam), ry * math.sqrt(lam)
    num = rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1
    den = rx * rx * y1 * y1 + ry * ry * x1 * x1
    k = (-1 if large == sweep else 1) * math.sqrt(max(0, num / den))
    cx1, cy1 = k * rx * y1 / ry, -k * ry * x1 / rx
    cx, cy = c * cx1 - s * cy1 + (x0 + x) / 2, s * cx1 + c * cy1 + (y0 + y) / 2
    ang = lambda ux, uy, vx, vy: math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)
    t1 = ang(1, 0, (x1 - cx1) / rx, (y1 - cy1) / ry)
    dt = ang((x1 - cx1) / rx, (y1 - cy1) / ry, (-x1 - cx1) / rx, (-y1 - cy1) / ry)
    if not sweep and dt > 0: dt -= 2 * math.pi
    if sweep and dt < 0: dt += 2 * math.pi
    n = max(1, math.ceil(abs(dt) / (math.pi / 2) - 1e-9)); d = dt / n; segs = []
    for i in range(n):
        a, b = t1 + i * d, t1 + (i + 1) * d
        t = 4 / 3 * math.tan((b - a) / 4)
        def pt(th, ox=0, oy=0): return (cx + rx * math.cos(th) * c - ry * math.sin(th) * s, cy + rx * math.cos(th) * s + ry * math.sin(th) * c)
        def dv(th): return (-rx * math.sin(th) * c - ry * math.cos(th) * s, -rx * math.sin(th) * s + ry * math.cos(th) * c)
        p0, p1 = pt(a), pt(b); d0, d1 = dv(a), dv(b)
        segs.append((p0[0] + t * d0[0], p0[1] + t * d0[1], p1[0] - t * d1[0], p1[1] - t * d1[1], p1[0], p1[1]))
    return segs

def absolute(d):
    """Path data -> [('M',x,y) | ('L',x,y) | ('C',...6) | ('Z',)] in absolute coordinates."""
    out, i, n = [], 0, len(d); x = y = sx = sy = 0.0; cmd = None; lc = None
    def num():
        nonlocal i
        m = NUM.match(d, i)
        while m is None:  # skip separators
            i += 1; m = NUM.match(d, i)
        i = m.end(); return float(m.group())
    def flag():
        nonlocal i
        while d[i] in ' ,\n\t': i += 1
        v = int(d[i]); i += 1; return v
    def more():
        nonlocal i
        while i < n and d[i] in ' ,\n\t': i += 1
        return i < n and not d[i].isalpha()
    while True:
        while i < n and d[i] in ' ,\n\t': i += 1
        if i >= n: break
        if d[i].isalpha(): cmd = d[i]; i += 1
        elif cmd in 'Mm': cmd = 'L' if cmd == 'M' else 'l'
        rel = cmd.islower(); C = cmd.upper()
        while True:
            if C == 'Z':
                out.append(('Z',)); x, y = sx, sy; lc = None; break
            if C == 'M':
                nx, ny = num(), num()
                if rel: nx += x; ny += y
                x, y = sx, sy = nx, ny; out.append(('M', x, y)); lc = None
            elif C in 'LHV':
                if C == 'L': nx, ny = num(), num(); nx, ny = (nx + x, ny + y) if rel else (nx, ny)
                elif C == 'H': nx = num() + (x if rel else 0); ny = y
                else: ny = num() + (y if rel else 0); nx = x
                x, y = nx, ny; out.append(('L', x, y)); lc = None
            elif C in 'CS':
                if C == 'C': a, b = num(), num()
                else: a, b = (2 * x - lc[0], 2 * y - lc[1]) if lc else (x, y)
                if C == 'C':
                    c1, c2 = num(), num(); e, f = num(), num()
                    if rel: a += x; b += y; c1 += x; c2 += y; e += x; f += y
                else:
                    c1, c2 = num(), num(); e, f = num(), num()
                    if rel: c1 += x; c2 += y; e += x; f += y
                out.append(('C', a, b, c1, c2, e, f)); lc = (c1, c2); x, y = e, f
            elif C == 'A':
                rx, ry, rot = num(), num(), num(); la, sw = flag(), flag(); nx, ny = num(), num()
                if rel: nx += x; ny += y
                for s in arc(x, y, rx, ry, rot, la, sw, nx, ny): out.append(('C',) + s)
                x, y = nx, ny; lc = None
            else: raise SystemExit(f'unsupported path command {cmd}')
            if not more(): break
    return out

def transform(segs, m):
    a, b, c, d, e, f = m
    def p(x, y): return (a * x + c * y + e, b * x + d * y + f)
    res = []
    for s in segs:
        if s[0] == 'Z': res.append(s); continue
        pts = [p(s[k], s[k + 1]) for k in range(1, len(s), 2)]
        res.append((s[0],) + tuple(v for pt in pts for v in pt))
    return res

def parse_transform(t):
    m = (1, 0, 0, 1, 0, 0)
    if not t: return m
    g = re.match(r'(matrix|translate)\(([^)]*)\)', t); v = [float(q) for q in NUM.findall(g.group(2))]
    return tuple(v) if g.group(1) == 'matrix' else (1, 0, 0, 1, v[0], v[1] if len(v) > 1 else 0)

def mul(m1, m2):  # apply m2 first, then m1
    a1, b1, c1, d1, e1, f1 = m1; a2, b2, c2, d2, e2, f2 = m2
    return (a1 * a2 + c1 * b2, b1 * a2 + d1 * b2, a1 * c2 + c1 * d2, b1 * c2 + d1 * d2, a1 * e2 + c1 * f2 + e1, b1 * e2 + d1 * f2 + f1)

COLOR = re.compile(r'\$\{escape\.xml\(`\$\{colors\.(\w+)\}`\)\}')
def clean(src):
    src = COLOR.sub(lambda m: '@' + ('hair' if m.group(1) == 'headContrast' else m.group(1)), src)
    return re.sub(r'\$\{.*?\}', '', src, flags=re.S)  # placement placeholders: handled by the caller

def records(markup, base=(1, 0, 0, 1, 0, 0)):
    """Flatten <g>/<path> markup into path records with transforms and inherited fill applied."""
    stack = [(base, '#000', 'n', None, 0.0)]  # transform, fill, fill-rule, stroke, stroke-width
    recs = []
    for m in re.finditer(r'<(/?)(g|path)([^>]*?)(/?)>', markup):
        close, tag, attrs, selfc = m.groups()
        at = dict(re.findall(r'([\w-]+)="([^"]*)"', attrs))
        if close:
            stack.pop(); continue
        tr, fill, rule, stroke, sw = stack[-1]
        tr = mul(tr, parse_transform(at.get('transform')))
        fill = at.get('fill', fill); rule = ('e' if at['fill-rule'] == 'evenodd' else 'n') if 'fill-rule' in at else rule
        stroke = at.get('stroke', stroke); sw = float(at.get('stroke-width', sw))
        if tag == 'g':
            stack.append((tr, fill, rule, stroke, sw))
            if selfc: stack.pop()
        else:
            segs = transform(absolute(at['d']), tr)
            recs.append((fill, rule, stroke, sw, segs))
    return recs

def fmt(segs):
    f = lambda v: ('%.1f' % v).rstrip('0').rstrip('.')
    return ' '.join(s[0] if s[0] == 'Z' else s[0] + ' ' + ' '.join(f(v) for v in s[1:]) for s in segs)

lines = []
def emit(kind, name, recs):
    lines.append(f'part {kind} {name}')
    for fill, rule, stroke, sw, segs in recs:
        fl = '-' if fill == 'none' else fill
        lines.append(f'p {fl} {rule} {stroke or "-"} {sw:g} {fmt(segs)}')

# placement of each layer on the 704 canvas, from the style's index.js
PLACE = {'head': (.99789, 0, 0, 1, 156, 62), 'face': (1, 0, 0, 1, 315, 248), 'facialHair': (1, 0, 0, 1, 279, 400),
         'mask': (1, 0, 0, 1, 179, 343), 'accessories': (1, 0, 0, 1, 203, 303)}
for kind, place in PLACE.items():
    src = read(f'components/{kind}.js')
    for name, body in re.findall(r'^    (\w+): \(components, colors\) => `(.*?)`,?\n', src, re.S | re.M):
        emit(kind if kind != 'facialHair' else 'beard', name, records(clean(body), place))

# the torso: the first group of the style's body template (skin, clothing, outline)
idx = read('index.js')
body = re.search(r'body: `(<g fill-rule="evenodd" clip-rule="evenodd">.*?</g>)<g transform', idx, re.S).group(1)
emit('body', 'bust', records(clean(body)))

open(out, 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
print(len([l for l in lines if l.startswith('part')]), 'parts,', len(lines), 'lines,', sum(map(len, lines)), 'bytes')

#!/usr/bin/env python3
"""Renders Rehla's artwork for Windows: the same pattern families as the Android app, without text.
Surah names and initials are set over these in Quranic type by the app, never baked into images.
Run from windows/:  python3 tools/make_art.py
"""
import math, os, random
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'Rehla.Windows', 'Assets', 'Art')
SS = 2  # supersampling for smooth lines
TONES = [  # (deep, mid, line) — same duotones as Android ArtPalette
    ((0x2A, 0x0F, 0x24), (0x4A, 0x1D, 0x3F), (0xF4, 0x8F, 0xB1)),
    ((0x1F, 0x0B, 0x1A), (0x5C, 0x2A, 0x4C), (0xE7, 0xA6, 0xC2)),
    ((0x33, 0x15, 0x29), (0x6A, 0x2F, 0x55), (0xF7, 0xB9, 0xCF)),
    ((0x24, 0x10, 0x21), (0x3E, 0x1A, 0x36), (0xD9, 0x8A, 0xAE)),
    ((0x2E, 0x14, 0x26), (0x7A, 0x3A, 0x63), (0xFB, 0xC8, 0xDA)),
]

def base(w, h, tone, seed):
    deep, mid, _ = tone
    img = Image.new('RGB', (w, h))
    px = img.load()
    for y in range(h):
        for x in range(0, w):
            t = min(1, (x * 0.6 + y) / (w * 0.6 + h))
            px[x, y] = tuple(int(mid[i] + (deep[i] - mid[i]) * t) for i in range(3))
    return img

def finish(img, seed):
    w, h = img.size
    # vignette
    v = Image.new('L', (w, h), 0); d = ImageDraw.Draw(v)
    d.ellipse([-w * 0.3, -h * 0.35, w * 1.3, h * 1.25], fill=255)
    v = v.filter(ImageFilter.GaussianBlur(min(w, h) * 0.18))
    dark = Image.new('RGB', (w, h), (0, 0, 0))
    img = Image.composite(img, Image.blend(img, dark, 0.28), v)
    # grain
    rnd = random.Random(seed); g = ImageDraw.Draw(img)
    for _ in range(int(w * h * 0.002)):
        x, y = rnd.random() * w, rnd.random() * h
        c = img.getpixel((int(x), int(y)))
        g.point((x, y), fill=tuple(min(255, ch + 14) for ch in c))
    return img

def rgba(c, a): return (*c, int(255 * a))

def khatam(d, cx, cy, r, col, width):
    s = r * 1.414
    pts = [(cx - s / 2, cy - s / 2), (cx + s / 2, cy - s / 2), (cx + s / 2, cy + s / 2), (cx - s / 2, cy + s / 2)]
    d.polygon(pts, outline=col, width=width)
    rot = [(cx + (px - cx) * math.cos(math.pi / 4) - (py - cy) * math.sin(math.pi / 4),
            cy + (px - cx) * math.sin(math.pi / 4) + (py - cy) * math.cos(math.pi / 4)) for px, py in pts]
    d.polygon(rot, outline=col, width=width)

def arch(left, right, base_y, spring, apex, steps=40):
    mid = (left + right) / 2
    def cubic(p0, p1, p2, p3, t):
        return tuple((1 - t) ** 3 * a + 3 * (1 - t) ** 2 * t * b + 3 * (1 - t) * t ** 2 * c + t ** 3 * e for a, b, c, e in zip(p0, p1, p2, p3))
    pts = [(left, base_y), (left, spring)]
    k = spring - apex
    for i in range(1, steps + 1):
        pts.append(cubic((left, spring), (left, spring - k * 0.55), (mid - (right - left) * 0.12, apex + k * 0.15), (mid, apex), i / steps))
    for i in range(1, steps + 1):
        pts.append(cubic((mid, apex), (mid + (right - left) * 0.12, apex + k * 0.15), (right, spring - k * 0.55), (right, spring), i / steps))
    pts.append((right, base_y))
    return pts

def overlay(img, draw_fn):
    w, h = img.size
    layer = Image.new('RGBA', (w * SS, h * SS), (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(layer), w * SS, h * SS)
    layer = layer.resize((w, h), Image.LANCZOS)
    img = img.convert('RGBA'); img.alpha_composite(layer); return img.convert('RGB')

def star_field(tone, w, h, cell_frac, offset):
    line = tone[2]
    def f(d, W, H):
        cell = min(W, H) * cell_frac; width = max(2, int(SS * 1.4)); col = rgba(line, 0.22)
        y = -cell + offset[1] * cell; row = 0
        while y < H + cell:
            x = -cell + offset[0] * cell + (0 if row % 2 == 0 else cell / 2)
            while x < W + cell:
                khatam(d, x, y, cell * 0.30, col, width)
                dx = x + cell / 2; r = cell * 0.07
                d.polygon([(dx, y - r * 1.4), (dx + r * 1.4, y), (dx, y + r * 1.4), (dx - r * 1.4, y)], outline=col, width=width)
                x += cell
            y += cell * 0.5; row += 1
    return f

def arcades(tone, n):
    line = tone[2]
    def f(d, W, H):
        width = max(2, int(SS * 1.4))
        for count, height, alpha in [(n, 0.78, 0.24), (n + 2, 0.46, 0.14)]:
            cw = W / count
            for i in range(count):
                l, r = i * cw + cw * 0.12, (i + 1) * cw - cw * 0.12
                d.line(arch(l, r, H * 1.02, H * 1.02 - H * height * 0.55, H * 1.02 - H * height), fill=rgba(line, alpha), width=width)
    return f

def save(img, name):
    img.save(os.path.join(OUT, name), optimize=True, quality=90)

def surahs():
    # Ten variants: five tones × Makki (stars) / Madani (arcade). The app picks by Surah number.
    for t in range(5):
        tone = TONES[t]
        for kind in ('makki', 'madani'):
            for (w, h, suffix) in [(400, 400, ''), (1200, 440, '_wide')]:
                img = base(w, h, tone, t)
                f = star_field(tone, w, h, 0.42 + t * 0.05, ((t * 13 % 29) / 29, (t * 7 % 17) / 17)) if kind == 'makki' else arcades(tone, 2 + t % 3)
                save(finish(overlay(img, f), t * 7 + len(kind)), f'surah_{kind}_{t}{suffix}.jpg')

def reciters():
    for t in range(5):
        tone = TONES[t]
        for (w, h, suffix) in [(400, 400, ''), (1200, 440, '_wide')]:
            img = base(w, h, tone, t)
            def f(d, W, H, tone=tone):
                line = tone[2]; step = W / 18
                for i in range(19): d.line([(i * step, 0), (i * step, H)], fill=rgba(line, 0.06), width=SS)
                cx = W / 2; fw = min(W, H * 0.9) * 0.52
                for k in range(4):
                    inset = k * fw * 0.09
                    d.line(arch(cx - fw / 2 + inset, cx + fw / 2 - inset, H * 1.02, H * 0.48 + inset * 0.4, H * 0.14 + inset * 1.3),
                           fill=rgba(line, 0.55 if k == 0 else 0.22 - k * 0.04), width=max(2, int(SS * 1.4)))
            save(finish(overlay(img, f), 100 + t), f'reciter_{t}{suffix}.jpg')

def collections():
    motifs = {
        'arcade': 0, 'grooves': 1, 'ribbons': 2, 'ruled': 3, 'juz': 4, 'interlace': 0, 'stars': 1, 'mihrab': 2, 'readalong': 3,
    }
    for name, t in motifs.items():
        tone = TONES[t]; line = tone[2]
        for (w, h, suffix) in [(400, 400, ''), (1200, 440, '_wide')]:
            img = base(w, h, tone, t)
            def f(d, W, H, name=name):
                lw = max(2, int(SS * 1.4))
                if name == 'arcade':
                    for count, height, alpha, fill in [(3, 0.92, 0.10, True), (5, 0.62, 0.16, True), (7, 0.38, 0.32, False)]:
                        cw = W / count
                        for i in range(count):
                            pts = arch(i * cw + cw * 0.12, (i + 1) * cw - cw * 0.12, H * 1.01, H * 1.01 - H * height * 0.55, H * 1.01 - H * height)
                            if fill: d.polygon(pts, fill=rgba(line, alpha))
                            else: d.line(pts, fill=rgba(line, alpha), width=lw)
                elif name == 'grooves':
                    cx, cy, R = W * 0.72, H * 0.62, min(W, H) * 0.62; r = R * 0.34
                    while r < R: d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=rgba(line, 0.16), width=lw); r += R * 0.045
                    d.ellipse([cx - R * 0.3, cy - R * 0.3, cx + R * 0.3, cy + R * 0.3], fill=rgba(line, 0.55))
                elif name == 'ribbons':
                    for k in range(6):
                        amp = H * (0.08 + k * 0.018); b = H * (0.35 + k * 0.08)
                        pts = [(x, b + amp * math.sin(x / W * 2.4 * math.pi + k * 0.7)) for x in range(0, int(W) + 1, 6)]
                        d.line(pts, fill=rgba(line, 0.12 + k * 0.06), width=lw)
                elif name == 'ruled' or name == 'readalong':
                    left = W * (0.38 if name == 'ruled' else 0.44); right = W * 0.92; gap = H / 9
                    for i in range(1, 9):
                        y = i * gap
                        if i == 4: d.rounded_rectangle([left - 6, y - gap * 0.32, right + 6, y + gap * 0.32], radius=gap * 0.2, fill=rgba(line, 0.32))
                        d.line([(left, y), (right, y)], fill=rgba((0xFC, 0xE7, 0xEE), 0.8 if i == 4 else 0.18), width=int(gap * (0.12 if name == 'readalong' else 0.03)) or lw)
                elif name == 'juz':
                    cx, cy, r = W * 0.7, H * 0.5, min(W, H) * 0.4
                    for i in range(30):
                        a0, a1 = math.radians(i * 12 + 1.5), math.radians(i * 12 + 10.5)
                        d.polygon([(cx + math.cos(a0) * r * 0.62, cy + math.sin(a0) * r * 0.62), (cx + math.cos(a0) * r, cy + math.sin(a0) * r),
                                   (cx + math.cos(a1) * r, cy + math.sin(a1) * r), (cx + math.cos(a1) * r * 0.62, cy + math.sin(a1) * r * 0.62)],
                                  fill=rgba(line, 0.14 + 0.5 * i / 30))
                elif name == 'interlace':
                    cx, cy, s = W * 0.7, H * 0.5, min(W, H) * 0.5
                    for k in range(4):
                        a = math.radians(k * 22.5)
                        pts = [(cx + (px * math.cos(a) - py * math.sin(a)), cy + (px * math.sin(a) + py * math.cos(a)))
                               for px, py in [(-s / 2, -s / 2), (s / 2, -s / 2), (s / 2, s / 2), (-s / 2, s / 2)]]
                        d.polygon(pts, outline=rgba(line, 0.22 + k * 0.06), width=lw)
                elif name == 'stars':
                    cols = 7 if W <= H else 14; cell = W / cols
                    for i in range(37 if W <= H else 74):
                        cx, cy = cell * (i % cols + 0.5), cell * (i // cols + 0.6)
                        if cy > H + cell: continue
                        khatam(d, cx, cy, cell * 0.26, rgba(line, 0.12 + 0.5 * ((i % 37) / 37)), lw)
                elif name == 'mihrab':
                    cx = W * 0.72
                    for k in range(5):
                        inset = k * W * 0.03
                        d.line(arch(cx - W * 0.22 + inset, cx + W * 0.22 - inset, H * 1.02, H * 0.5, H * 0.1 + inset * 1.4), fill=rgba(line, 0.4 - k * 0.07), width=lw)
            save(finish(overlay(img, f), 200 + t), f'collection_{name}{suffix}.jpg')

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    surahs(); reciters(); collections()
    print('done', len(os.listdir(OUT)), 'files')

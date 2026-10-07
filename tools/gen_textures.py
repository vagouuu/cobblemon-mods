#!/usr/bin/env python3
"""Generates the Safari Portal texture (animated) and the mod icon. Run from the repo root."""
import math
import os
from PIL import Image, ImageDraw

ASSETS = os.path.join("src", "main", "resources", "assets", "cobblesafari")

# --- Safari Portal: 8-frame swirling green/gold animation (16x128 strip)
FRAMES = 8
img = Image.new("RGBA", (16, 16 * FRAMES))
for f in range(FRAMES):
    phase = f / FRAMES * 2 * math.pi
    for y in range(16):
        for x in range(16):
            cx, cy = x - 7.5, y - 7.5
            r = math.hypot(cx, cy)
            a = math.atan2(cy, cx)
            swirl = math.sin(a * 3 + r * 0.9 - phase)
            glow = max(0.0, 1.0 - r / 11.0)
            g = int(150 + 90 * swirl * 0.5 + 60 * glow)
            rr = int(60 + 120 * max(0.0, swirl) * glow)
            b = int(70 + 40 * glow)
            alpha = int(150 + 80 * glow)
            img.putpixel((x, f * 16 + y), (min(rr, 255), min(g, 255), min(b, 255), min(alpha, 255)))
os.makedirs(os.path.join(ASSETS, "textures", "block"), exist_ok=True)
img.save(os.path.join(ASSETS, "textures", "block", "safari_portal.png"))
with open(os.path.join(ASSETS, "textures", "block", "safari_portal.png.mcmeta"), "w") as fh:
    fh.write('{\n  "animation": {\n    "frametime": 3,\n    "interpolate": true\n  }\n}\n')

# --- Mod icon: a Safari Ball
S = 128
icon = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(icon)
d.ellipse((6, 6, S - 6, S - 6), fill=(44, 44, 44, 255))
d.pieslice((12, 12, S - 12, S - 12), 180, 360, fill=(96, 160, 72, 255))
d.pieslice((12, 12, S - 12, S - 12), 0, 180, fill=(232, 222, 190, 255))
for (x, y, r) in ((40, 34, 9), (64, 24, 7), (86, 36, 10), (56, 46, 6)):
    d.ellipse((x - r, y - r, x + r, y + r), fill=(52, 104, 40, 255))
d.rectangle((12, S // 2 - 5, S - 12, S // 2 + 5), fill=(44, 44, 44, 255))
d.ellipse((S // 2 - 18, S // 2 - 18, S // 2 + 18, S // 2 + 18), fill=(44, 44, 44, 255))
d.ellipse((S // 2 - 11, S // 2 - 11, S // 2 + 11, S // 2 + 11), fill=(240, 236, 220, 255))
icon.save(os.path.join(ASSETS, "icon.png"))
print("textures written")

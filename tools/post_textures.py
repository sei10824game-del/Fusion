"""Tint vanilla arrow per mode + pad the 64x32 zombie skin to the 64x64 layout (copies right limbs to left limbs)."""
from PIL import Image
import numpy as np, os
D = "src/main/resources/assets/fusion/textures/entity/"
arrow = Image.open("/tmp/van/assets/minecraft/textures/entity/projectiles/arrow.png").convert("RGBA")
tints = {"bomb": (255, 90, 30), "slow": (90, 160, 255), "poison": (80, 220, 70),
         "weakness": (170, 170, 170), "ring": (200, 70, 255), "mini": (60, 200, 60)}
a = np.array(arrow).astype(float)
for n, c in tints.items():
    o = a.copy()
    o[..., :3] = o[..., :3] * 0.35 + np.array(c) * (o[..., :3].mean(-1, keepdims=True) / 255) * 0.9 + np.array(c) * 0.15
    Image.fromarray(np.clip(o, 0, 255).astype("uint8")).save(f"{D}arrow_{n}.png")
for f in ("creeper_ender_zombie.png", "creeper_ender_zombie_glow.png"):
    im = Image.open(D + f).convert("RGBA")
    if im.size == (64, 32):
        out = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); out.paste(im, (0, 0))
        out.paste(im.crop((40, 16, 56, 32)), (32, 48)); out.paste(im.crop((0, 16, 16, 32)), (16, 48))
        out.save(D + f)
print("ok")

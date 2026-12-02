"""Bake the Weaver's cuboid UVs and the animated veil from the approved reference."""

import json
from math import sin, tau
from pathlib import Path

from PIL import Image, ImageEnhance

from project_model_textures import load_image, project_region


ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/magicrpg/textures"
REFERENCE = ROOT / "docs/images/rift-weaver-art.webp"
REGIONS = ROOT / "tools/model-textures/rift-weaver-materials.json"

# Each row matches one texture origin and the width, height and depth in RiftWeaverModel.
UVS = [
    (0, 0, 42, 13, 36, "basalt"),
    (0, 51, 34, 8, 30, "basalt"),
    (0, 91, 30, 10, 17, "basalt"),
    (0, 120, 22, 4, 1, "visor"),
    (49, 119, 8, 4, 1, "visor"),
    (0, 128, 22, 8, 14, "basalt"),
    (96, 92, 6, 17, 5, "calcite"),
    (120, 92, 6, 24, 7, "calcite"),
    (156, 0, 13, 8, 27, "basalt"),
    (0, 154, 9, 9, 22, "basalt"),
    (64, 154, 7, 7, 19, "basalt"),
    (119, 154, 6, 9, 10, "basalt"),
    (156, 36, 12, 10, 21, "basalt"),
    (156, 70, 13, 10, 19, "basalt"),
    (156, 103, 5, 8, 12, "basalt"),
]


def faces(u, v, width, height, depth):
    return [
        (u + depth, v, width, depth, .76),
        (u + depth + width, v, width, depth, 1.12),
        (u, v + depth, depth, height, .66),
        (u + depth, v + depth, width, height, .93),
        (u + depth + width, v + depth, depth, height, .77),
        (u + 2 * depth + width, v + depth, width, height, .73),
    ]


def bake_body():
    source = load_image(REFERENCE)
    spec = json.loads(REGIONS.read_text(encoding="utf-8"))
    mats = {name: project_region(source, region, tuple(spec["size"]), name)[1]
            for name, region in spec["regions"].items()}
    atlas = Image.new("RGBA", (256, 256))
    glow = Image.new("RGBA", atlas.size)
    for u, v, width, height, depth, material in UVS:
        for x, y, w, h, shade in faces(u, v, width, height, depth):
            if atlas.crop((x, y, x + w, y + h)).getbbox():
                raise ValueError(f"Overlapping Weaver UV at {x}, {y}")
            face = mats[material].resize((w, h), Image.Resampling.BILINEAR)
            if material == "visor":
                face = ImageEnhance.Color(face).enhance(1.25)
                glow.paste(face, (x, y))
            else:
                face = ImageEnhance.Brightness(face).enhance(shade)
                for row in range(h):
                    for col in range(w):
                        r, g, b, a = face.getpixel((col, row))
                        edge = -12 if row == h - 1 or col == w - 1 else 8 if row == 0 or col == 0 else 0
                        grain = (col * 29 + row * 53 + x * 17 + y * 5) % 9 - 4
                        rgb = tuple(max(0, min(255, channel + edge + grain)) for channel in (r, g, b))
                        face.putpixel((col, row), (*rgb, a))
            atlas.paste(face, (x, y))
    atlas.save(ASSETS / "entity/rift_weaver.png")
    glow.save(ASSETS / "entity/rift_weaver_glow.png")


def bake_veil():
    size = 32
    frames = 8
    veil = Image.new("RGBA", (size, size * frames))
    for frame in range(frames):
        time = tau * frame / frames
        for y in range(size):
            height = tau * y / size
            for x in range(size):
                across = tau * x / size
                ridge = abs(sin(2 * across + .7 * sin(2 * height - time) + time))
                thread = max(0, 1 - ridge * 6)
                cloud = .5 + .5 * sin(3 * height + across + time + sin(across * 2 - height))
                veil.putpixel((x, y + frame * size), (
                    int(12 + thread * 55 + cloud * 7),
                    int(30 + thread * 190 + cloud * 36),
                    int(52 + thread * 178 + cloud * 42),
                    int(116 + thread * 102 + cloud * 23),
                ))
    veil.save(ASSETS / "block/rift_vault_portal.png")


if __name__ == "__main__":
    bake_body()
    bake_veil()

#!/usr/bin/env python3
"""Rebuild the Retrostructures icon from real Minecraft block textures.

The icon is a vanilla tower built from the game's own block textures at
16 px per block, then scaled with nearest-neighbour to both icon sizes.

Usage: scripts/make_icon.py [path/to/minecraft-client.jar]
"""

from __future__ import annotations

import io
import sys
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_JAR = Path.home() / ".gradle/caches/fabric-loom/1.20.1/minecraft-client.jar"
NATIVE_SIZE = 80
STORE_SIZE = 400
MOD_SIZE = 128


def texture(jar: zipfile.ZipFile, name: str) -> Image.Image:
    data = jar.read(f"assets/minecraft/textures/block/{name}")
    return Image.open(io.BytesIO(data)).convert("RGBA")


def tile(image: Image.Image, size: tuple[int, int]) -> Image.Image:
    width, height = size
    out = Image.new("RGBA", size)
    for y in range(0, height, image.height):
        for x in range(0, width, image.width):
            out.alpha_composite(image, (x, y))
    return out


def patch(canvas: Image.Image, texture_image: Image.Image, x: int, y: int, width: int, height: int) -> None:
    """Fill a rectangle with tiled texture pixels, cropped to the rectangle."""
    canvas.alpha_composite(tile(texture_image, (width, height)), (x, y))


def build(jar_path: Path) -> Image.Image:
    with zipfile.ZipFile(jar_path) as jar:
        deepslate = texture(jar, "deepslate.png")
        grass_side = texture(jar, "grass_block_side.png")
        cobblestone = texture(jar, "cobblestone.png")
        mossy = texture(jar, "mossy_cobblestone.png")
        oak_planks = texture(jar, "oak_planks.png")
        oak_log = texture(jar, "oak_log.png")
        oak_door_top = texture(jar, "oak_door_top.png")
        oak_door_bottom = texture(jar, "oak_door_bottom.png")
        glass = texture(jar, "glass.png")

    size = NATIVE_SIZE
    canvas = tile(deepslate, (size, size))

    # Ground strip of grass over dirt: the already-generated terrain.
    patch(canvas, grass_side, 0, 64, size, 16)

    # Cobblestone tower body (48 wide, 36 tall) on the grass.
    patch(canvas, cobblestone, 16, 28, 48, 36)
    # A little moss on the lower corners, as in a generated village.
    patch(canvas, mossy, 16, 56, 16, 8)
    patch(canvas, mossy, 48, 56, 16, 8)

    # Oak door, top and bottom halves, centred on the tower.
    canvas.alpha_composite(oak_door_top, (32, 32))
    canvas.alpha_composite(oak_door_bottom, (32, 48))

    # Glass windows either side of the door.
    canvas.alpha_composite(glass, (16, 38))
    canvas.alpha_composite(glass, (48, 38))

    # Oak log lintel above the door and windows.
    patch(canvas, oak_log, 16, 28, 48, 4)

    # Stepped oak plank roof with an oak log ridge.
    patch(canvas, oak_planks, 32, 4, 16, 6)
    patch(canvas, oak_planks, 24, 10, 32, 6)
    patch(canvas, oak_planks, 16, 16, 48, 6)
    patch(canvas, oak_planks, 8, 22, 64, 6)
    patch(canvas, oak_log, 8, 26, 64, 2)

    return canvas


def main() -> int:
    jar_path = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_JAR
    if not jar_path.is_file():
        print(f"Minecraft client jar not found: {jar_path}", file=sys.stderr)
        return 1
    icon = build(jar_path)
    media = ROOT / "media"
    media.mkdir(exist_ok=True)
    icon.resize((STORE_SIZE, STORE_SIZE), Image.Resampling.NEAREST).save(
        media / "icon-400.png", optimize=True
    )
    resources = ROOT / "src/main/resources/assets/retrostructures"
    resources.mkdir(parents=True, exist_ok=True)
    icon.resize((MOD_SIZE, MOD_SIZE), Image.Resampling.NEAREST).save(
        resources / "icon.png", optimize=True
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

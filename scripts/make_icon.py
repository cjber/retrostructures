#!/usr/bin/env python3
"""Draw the Retrostructures icon (own art) as media/icon-400.png and the mod icon."""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SIZE = 400


def draw(size: int) -> Image.Image:
    s = size / 400
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    def r(x0, y0, x1, y1, **kw):
        return [round(v * s) for v in (x0, y0, x1, y1)]

    # Rounded block tile with deep slate background.
    d.rounded_rectangle(r(8, 8, 392, 392), radius=round(48 * s), fill=(24, 30, 38, 255))
    # Chunk grid: old chunks are dim, the newly filled chunk is bright.
    for i in range(4):
        for j in range(4):
            x0, y0 = 44 + i * 78, 44 + j * 78
            fresh = (i, j) == (1, 2)
            fill = (39, 54, 63, 255) if not fresh else (30, 72, 74, 255)
            outline = (58, 76, 86, 255) if not fresh else (72, 190, 168, 255)
            d.rounded_rectangle(r(x0, y0, x0 + 70, y0 + 70), radius=round(8 * s), fill=fill, outline=outline, width=max(1, round(3 * s)))

    # Stone tower in the fresh chunk, drawn pixel-block style.
    gold = (244, 196, 78, 255)
    stone = (196, 206, 212, 255)
    shadow = (120, 132, 140, 255)
    teal = (72, 190, 168, 255)
    # tower base (fresh chunk spans 122..192 x, 200..270 y)
    d.rectangle(r(136, 168, 184, 252), fill=stone)
    d.rectangle(r(136, 232, 184, 252), fill=shadow)
    d.rectangle(r(130, 156, 190, 172), fill=stone)
    # battlements
    for bx in (126, 144, 162, 180):
        d.rectangle(r(bx, 146, bx + 10, 158), fill=stone)
    # doorway and glowing loot chest
    d.rectangle(r(152, 216, 168, 252), fill=(24, 30, 38, 255))
    d.rectangle(r(154, 224, 166, 236), fill=gold)
    d.rectangle(r(154, 224, 166, 228), fill=(255, 232, 150, 255))
    d.rectangle(r(159, 228, 161, 234), fill=(90, 62, 24, 255))

    # Sparkles around the new structure.
    for cx, cy, rad in ((112, 132, 7), (202, 148, 5), (118, 286, 5), (214, 278, 7)):
        pts = [round((cx + (rad if k % 2 == 0 else rad * 0.32)) * s) for k in range(4)]
        # simple four-point star from two diamonds
        px, py, pr = cx * s, cy * s, rad * s
        d.polygon([(px, py - pr), (px + pr * 0.3, py - pr * 0.3), (px + pr, py), (px + pr * 0.3, py + pr * 0.3),
                   (px, py + pr), (px - pr * 0.3, py + pr * 0.3), (px - pr, py), (px - pr * 0.3, py - pr * 0.3)], fill=gold)

    # Outer accent ring clipped to the tile border glow.
    d.rounded_rectangle(r(8, 8, 392, 392), radius=round(48 * s), outline=teal, width=max(2, round(6 * s)))
    return img


def main() -> None:
    (ROOT / "media").mkdir(exist_ok=True)
    icon = draw(SIZE)
    icon.save(ROOT / "media/icon-400.png")
    out = ROOT / "src/main/resources/assets/retrostructures"
    out.mkdir(parents=True, exist_ok=True)
    draw(128).save(out / "icon.png")


if __name__ == "__main__":
    main()

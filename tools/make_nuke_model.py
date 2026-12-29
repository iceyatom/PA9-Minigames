"""Generates the nuke's texture and item model. Needs Pillow. Run from the project folder:

    python tools/make_nuke_model.py

The bomb points down: its nose is at y = -16 and its tail at y = 32, the limits for item models.
Round parts are 16-sided: eight thin boxes, each turned a little further around the middle.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path("src/main/resources/assets/pa9minigames")
YELLOW, YELLOW_DARK, YELLOW_LIGHT = (247, 196, 20), (214, 160, 12), (255, 218, 74)
BLACK, BLACK_LIGHT = (26, 26, 29), (46, 46, 51)
SIZE = 128
# Texture rows: the body wrapped around (one 8 pixel column per side), black metal, a fin, plain colors.
BODY_ROWS, METAL_ROWS, FIN_ROWS, PLAIN_ROWS = (0, 48), (48, 64), (64, 96), (96, 112)
BODY_BOTTOM, BODY_TOP = -5.0, 16.0
SIDES = 16


def make_texture():
    random.seed(9)
    image = Image.new("RGB", (SIZE, SIZE), YELLOW)
    draw = ImageDraw.Draw(image)

    def row(y):
        return BODY_ROWS[1] - (y - BODY_BOTTOM) / (BODY_TOP - BODY_BOTTOM) * (BODY_ROWS[1] - BODY_ROWS[0])

    for _ in range(420):  # worn paint
        x, y = random.randrange(SIZE), random.randrange(*BODY_ROWS)
        image.putpixel((x, y), random.choice((YELLOW_DARK, YELLOW_LIGHT)))
    for x in range(0, SIZE, 32):  # panel seams and rivets
        draw.line((x, 0, x, BODY_ROWS[1]), fill=YELLOW_DARK)
        for y in range(3, BODY_ROWS[1], 6):
            image.putpixel((x + 2, y), (150, 112, 10))

    def hazard(top, bottom):
        for y in range(top, bottom):
            for x in range(SIZE):
                image.putpixel((x, y), BLACK if (x + y) % 16 < 8 else YELLOW)
        draw.line((0, top, SIZE, top), fill=BLACK)
        draw.line((0, bottom - 1, SIZE, bottom - 1), fill=BLACK)

    hazard(round(row(-1.5)), BODY_ROWS[1])
    draw.rectangle((0, round(row(13.5)), SIZE, round(row(11.8))), fill=BLACK)

    middle = row(5.2)  # radiation signs, one on each quarter
    for cx in range(16, SIZE, 32):
        def disc(radius, color):
            draw.ellipse((cx - radius, middle - radius, cx + radius, middle + radius), fill=color)
        disc(11.5, BLACK)
        disc(10, YELLOW_LIGHT)
        for start in (30, 150, 270):
            box = (cx - 9, middle - 9, cx + 9, middle + 9)
            draw.pieslice(box, start - 30, start + 30, fill=BLACK)
        disc(3, YELLOW_LIGHT)
        disc(1.6, BLACK)

    draw.rectangle((0, METAL_ROWS[0], SIZE, METAL_ROWS[1] - 1), fill=BLACK)
    for _ in range(160):
        image.putpixel((random.randrange(SIZE), random.randrange(*METAL_ROWS)), BLACK_LIGHT)

    draw.rectangle((0, FIN_ROWS[0], SIZE, FIN_ROWS[1] - 1), fill=BLACK)
    for y in range(FIN_ROWS[0], FIN_ROWS[0] + 10):  # yellow and black fin tips
        for x in range(SIZE):
            image.putpixel((x, y), YELLOW if (x + y) % 12 < 6 else BLACK)
    for _ in range(120):
        image.putpixel((random.randrange(SIZE), random.randrange(FIN_ROWS[0] + 10, FIN_ROWS[1])), BLACK_LIGHT)

    draw.rectangle((0, PLAIN_ROWS[0], 63, PLAIN_ROWS[1]), fill=YELLOW)
    draw.rectangle((64, PLAIN_ROWS[0], 127, PLAIN_ROWS[1]), fill=BLACK)
    return image


def uv(x0, y0, x1, y1):
    return [round(v * 16 / SIZE, 4) for v in (x0, y0, x1, y1)]


def face(rect):
    return {"uv": rect, "texture": "#nuke"}


PLAIN_YELLOW, PLAIN_BLACK = uv(8, 100, 16, 108), uv(80, 100, 88, 108)


def ring(bottom, top, radius, black):
    """A 16-sided slice of the bomb."""
    half = radius * math.tan(math.pi / SIDES)
    if black:
        rows = METAL_ROWS[0] + 2, METAL_ROWS[0] + 2 + min(12, (top - bottom) * 2.2)
    else:
        scale = (BODY_ROWS[1] - BODY_ROWS[0]) / (BODY_TOP - BODY_BOTTOM)
        rows = BODY_ROWS[1] - (min(top, BODY_TOP) - BODY_BOTTOM) * scale, BODY_ROWS[1] - (min(bottom, BODY_TOP - 1) - BODY_BOTTOM) * scale
    cap = PLAIN_BLACK if black else PLAIN_YELLOW
    parts = []
    for i in range(SIDES // 2):
        def side(n):
            return face(uv(n * 8, rows[0], n * 8 + 8, rows[1]))
        parts.append({
            "from": [round(8 - radius, 4), bottom, round(8 - half, 4)],
            "to": [round(8 + radius, 4), top, round(8 + half, 4)],
            "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": i * 360 / SIDES},
            "faces": {"east": side(i), "west": side(i + SIDES // 2), "up": face(cap), "down": face(cap)},
        })
    return parts


def plate(start, end, angle):
    """A flat piece of the tail, with the fin texture on its big sides."""
    fin = face(uv(0, FIN_ROWS[0], 32, FIN_ROWS[1]))
    edge = face(PLAIN_BLACK)
    return {
        "from": start, "to": end, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": angle},
        "faces": {"north": fin, "south": fin, "east": edge, "west": edge, "up": edge, "down": edge},
    }


def make_model():
    parts = []
    for bottom, top, radius in ((-16, -15, 2.4), (-15, -13.5, 4.3), (-13.5, -11.5, 6.0), (-11.5, -9, 7.4), (-9, -5, 8.5)):
        parts += ring(bottom, top, radius, True)
    for bottom, top, radius in ((-5, 13.5, 9.0), (13.5, 16, 8.2), (16, 18.5, 7.0), (18.5, 21, 5.6)):
        parts += ring(bottom, top, radius, False)
    parts += ring(21, 27, 4.2, True)
    for angle in (0, 90, 180, 270):
        parts.append(plate([11, 18, 7.5], [16, 32, 8.5], angle))  # fin
        parts.append(plate([-0.3, 25, -0.3], [16.3, 32, 0.4], angle))  # one wall of the box around the fins
    return {"textures": {"nuke": "pa9minigames:item/nuke", "particle": "pa9minigames:item/nuke"}, "elements": parts}


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    texture = ASSETS / "textures/item/nuke.png"
    texture.parent.mkdir(parents=True, exist_ok=True)
    make_texture().save(texture)
    write(ASSETS / "models/item/nuke.json", json.dumps(make_model(), separators=(",", ":")))
    write(ASSETS / "items/nuke.json", json.dumps({"model": {"type": "minecraft:model", "model": "pa9minigames:item/nuke"}}, indent="\t"))

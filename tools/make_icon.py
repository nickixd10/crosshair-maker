"""Draws the mod icon (src/main/resources/assets/crosshairmaker/icon.png): original pixel art."""
import math
import sys
from PIL import Image, ImageDraw

N = 32          # grid cells
CELL = 8        # pixels per cell -> 256 x 256
c = N // 2
grid = {}

def put(x, y, col):
    grid[(x, y)] = col

WHITE, CYAN, RED = (255, 255, 255, 255), (64, 224, 255, 255), (255, 70, 90, 255)
# ring
for y in range(N):
    for x in range(N):
        d = math.hypot(x - c, y - c)
        if abs(d - 8.5) < 0.75:
            put(x, y, WHITE)
# arms (two cells thick, outside and inside the ring)
for i in list(range(3, 7)) + list(range(11, 14)):
    for t in (-1, 0):
        put(c + t, c - i, CYAN); put(c + t, c + i - 1, CYAN)
        put(c - i, c + t, CYAN); put(c + i - 1, c + t, CYAN)
# center dot
for x in (c - 1, c):
    for y in (c - 1, c):
        put(x, y, RED)

img = Image.new("RGBA", (N * CELL, N * CELL), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle((0, 0, N * CELL - 1, N * CELL - 1), radius=40, fill=(30, 33, 42, 255))
# outline: black cells around the drawing
for (x, y) in list(grid):
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            if (x + dx, y + dy) not in grid:
                d.rectangle(((x + dx) * CELL, (y + dy) * CELL, (x + dx + 1) * CELL - 1, (y + dy + 1) * CELL - 1), fill=(0, 0, 0, 255))
for (x, y), col in grid.items():
    d.rectangle((x * CELL, y * CELL, (x + 1) * CELL - 1, (y + 1) * CELL - 1), fill=col)
img.save(sys.argv[1] if len(sys.argv) > 1 else "icon.png")

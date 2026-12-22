package com.crosshairmaker.render;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;

/**
 * A crosshair turned into a square grid of pixels (cells), centered on the middle cell.
 * Each cell is EMPTY, MAIN (crosshair color) or OUTLINE.
 */
public final class CrosshairRaster {
	public static final byte EMPTY = 0, MAIN = 1, OUTLINE = 2;

	/** Width and height in cells (always odd). */
	public final int size;
	/** Index of the center cell (size / 2). */
	public final int half;
	private final byte[] cells;
	/** Own color of each cell (images and colored pixel art), 0 = use the crosshair color. Null if there are none. */
	private int[] colors;

	private CrosshairRaster(int half) {
		this.half = half;
		this.size = half * 2 + 1;
		this.cells = new byte[size * size];
	}

	/** Cell at offset (dx, dy) from the center. */
	public byte at(int dx, int dy) {
		int x = dx + half, y = dy + half;
		if (x < 0 || y < 0 || x >= size || y >= size) return EMPTY;
		return cells[y * size + x];
	}

	private void set(int dx, int dy, byte v) {
		int x = dx + half, y = dy + half;
		if (x >= 0 && y >= 0 && x < size && y < size) cells[y * size + x] = v;
	}

	/** Own color of the cell at an offset from the center, 0 = none. */
	public int ownColor(int dx, int dy) {
		int x = dx + half, y = dy + half;
		return colors == null || x < 0 || y < 0 || x >= size || y >= size ? 0 : colors[y * size + x];
	}

	private void setColor(int dx, int dy, int argb) {
		if (colors == null) colors = new int[size * size];
		colors[(dy + half) * size + dx + half] = argb;
	}

	/** Raw row-major cells, size * size. */
	public byte cell(int x, int y) {
		return cells[y * size + x];
	}

	public boolean isEmpty() {
		for (byte b : cells) if (b != EMPTY) return false;
		return true;
	}

	/**
	 * @param extraGap extra distance of the arms from the center (dynamic gap)
	 */
	public static CrosshairRaster build(CmConfig c, int extraGap) {
		if ("image".equals(c.mode)) {
			CustomCrosshairs.Image img = CustomCrosshairs.image(c.image);
			if (img != null) return fromImage(img, c.outline);
		}
		boolean pixels = "pixels".equals(c.mode);
		int gap = c.gap + extraGap;
		int extent;
		if (pixels) {
			extent = CmConfig.GRID / 2;
		} else {
			extent = 1;
			if (c.armTop || c.armBottom || c.armLeft || c.armRight) extent = Math.max(extent, gap + c.armLength + c.thickness);
			if (c.dot) extent = Math.max(extent, c.dotSize);
			if (c.circle) extent = Math.max(extent, c.circleRadius + c.circleThickness + 1);
		}
		CrosshairRaster r = new CrosshairRaster(extent + c.outline);
		if (pixels) {
			int h = CmConfig.GRID / 2;
			for (int y = 0; y < CmConfig.GRID; y++)
				for (int x = 0; x < CmConfig.GRID; x++)
					if (c.pixel(x, y)) {
						r.set(x - h, y - h, MAIN);
						int own = CmConfig.paletteColor(c.pixelAt(x, y));
						if (own != 0) r.setColor(x - h, y - h, own);
					}
		} else {
			for (int y = -extent; y <= extent; y++)
				for (int x = -extent; x <= extent; x++)
					if (inShape(c, gap, x, y)) r.set(x, y, MAIN);
		}
		if (c.outline > 0) r.addOutline(c.outline);
		return r;
	}

	private static CrosshairRaster fromImage(CustomCrosshairs.Image img, int outline) {
		int w = img.width(), h = img.height();
		CrosshairRaster r = new CrosshairRaster(Math.max(w, h) / 2 + 1 + outline);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int argb = img.argb()[y * w + x];
				if ((argb >>> 24) < 128) continue;
				int dx = x - w / 2, dy = y - h / 2;
				r.set(dx, dy, MAIN);
				r.setColor(dx, dy, argb);
			}
		}
		if (outline > 0) r.addOutline(outline);
		return r;
	}

	private static boolean inShape(CmConfig c, int gap, int x, int y) {
		int t = c.thickness;
		int lo = -(t - 1) / 2, hi = t / 2;
		int len = c.armLength;
		if (len > 0) {
			if (!c.diagonal) {
				boolean inBar = x >= lo && x <= hi;
				boolean inRow = y >= lo && y <= hi;
				if (c.armTop && inBar && y <= -(gap + 1) && y >= -(gap + len)) return true;
				if (c.armBottom && inBar && y >= gap + 1 && y <= gap + len) return true;
				if (c.armLeft && inRow && x <= -(gap + 1) && x >= -(gap + len)) return true;
				if (c.armRight && inRow && x >= gap + 1 && x <= gap + len) return true;
			} else {
				if (c.armTop && diagonalArm(x, -y, t, gap, len)) return true;      // up-right
				if (c.armRight && diagonalArm(x, y, t, gap, len)) return true;     // down-right
				if (c.armBottom && diagonalArm(-x, y, t, gap, len)) return true;   // down-left
				if (c.armLeft && diagonalArm(-x, -y, t, gap, len)) return true;    // up-left
			}
		}
		if (c.dot) {
			int d = c.dotSize;
			int dlo = -(d - 1) / 2, dhi = d / 2;
			if (x >= dlo && x <= dhi && y >= dlo && y <= dhi) {
				boolean corner = d >= 4 && (x == dlo || x == dhi) && (y == dlo || y == dhi);
				if (!corner) return true;
			}
		}
		if (c.circle) {
			double dist = Math.sqrt(x * x + y * y);
			if (Math.abs(dist - c.circleRadius) <= c.circleThickness / 2.0) return true;
		}
		return false;
	}

	/** One diagonal arm going towards +a, +b. */
	private static boolean diagonalArm(int a, int b, int t, int gap, int len) {
		if (a <= 0 || b <= 0) return false;
		if (Math.abs(a - b) > t - 1) return false;
		double along = (a + b) / 2.0;
		return along > gap && along <= gap + len;
	}

	private void addOutline(int o) {
		byte[] src = cells.clone();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				if (src[y * size + x] == MAIN) continue;
				search:
				for (int yy = Math.max(0, y - o); yy <= Math.min(size - 1, y + o); yy++) {
					for (int xx = Math.max(0, x - o); xx <= Math.min(size - 1, x + o); xx++) {
						if (src[yy * size + xx] == MAIN) {
							cells[y * size + x] = OUTLINE;
							break search;
						}
					}
				}
			}
		}
	}

	/**
	 * Draws the raster with its center cell at (cx, cy), each cell cellSize x cellSize.
	 * @param ownColors draw images in their own colors (false: everything in mainColor)
	 */
	public void draw(Painter p, int cx, int cy, int cellSize, int mainColor, int outlineColor, boolean ownColors) {
		int left = cx - half * cellSize, top = cy - half * cellSize;
		for (int y = 0; y < size; y++) {
			int x = 0;
			while (x < size) {
				int start = x;
				int color = colorAt(x, y, mainColor, outlineColor, ownColors);
				while (x < size && colorAt(x, y, mainColor, outlineColor, ownColors) == color) x++;
				if ((color >>> 24) == 0) continue;
				p.fill(left + start * cellSize, top + y * cellSize, left + x * cellSize, top + (y + 1) * cellSize, color);
			}
		}
	}

	/** The color of a cell of the grid (0 - size), 0 = empty. */
	public int colorAt(int x, int y, int mainColor, int outlineColor, boolean ownColors) {
		int i = y * size + x;
		return switch (cells[i]) {
			case MAIN -> ownColors && colors != null && colors[i] != 0 ? colors[i] : mainColor;
			case OUTLINE -> outlineColor;
			default -> 0;
		};
	}
}

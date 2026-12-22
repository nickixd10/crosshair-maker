package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.render.CrosshairRaster;

/** Edits of the 15 x 15 drawing. */
final class PixelTools {
	private static final int N = CmConfig.GRID, H = CmConfig.GRID / 2;
	private static String[] cached;
	private static int cachedRevision = -1;

	private PixelTools() {}

	/** The current design as a drawing, whatever it was made with. */
	static String[] current() {
		CmConfig c = CmConfig.get();
		if ("pixels".equals(c.mode)) return c.pixels;
		if (cached == null || cachedRevision != CmConfig.revision()) {
			CmConfig plain = c.copy();
			plain.outline = 0;
			CrosshairRaster r = CrosshairRaster.build(plain, 0);
			cached = CmConfig.emptyPixels();
			for (int y = 0; y < N; y++) {
				StringBuilder row = new StringBuilder();
				for (int x = 0; x < N; x++) {
					int own = r.ownColor(x - H, y - H);
					row.append(r.at(x - H, y - H) == CrosshairRaster.EMPTY ? '.' : own == 0 ? '#' : nearest(own));
				}
				cached[y] = row.toString();
			}
			cachedRevision = CmConfig.revision();
		}
		return cached;
	}

	/** Turns the design into a drawing before the first stroke. */
	static CmConfig begin() {
		CmConfig c = CmConfig.get();
		if (!"pixels".equals(c.mode)) {
			c.pixels = current().clone();
			c.mode = "pixels";
			if (c.outline > 1) c.outline = 1;
		}
		return c;
	}

	private static char nearest(int argb) {
		int best = 0;
		long bestDistance = Long.MAX_VALUE;
		for (int i = 0; i < CmConfig.PALETTE.length; i++) {
			int o = CmConfig.PALETTE[i];
			long dr = (argb >> 16 & 255) - (o >> 16 & 255), dg = (argb >> 8 & 255) - (o >> 8 & 255), db = (argb & 255) - (o & 255);
			long d = dr * dr * 2 + dg * dg * 4 + db * db * 3;
			if (d < bestDistance) {
				bestDistance = d;
				best = i;
			}
		}
		return (char) ('a' + best);
	}

	interface Source {
		char at(String[] old, int x, int y);
	}

	/** Rebuilds the drawing: every pixel comes from a place in the old one. */
	static void map(Source source) {
		CmConfig c = begin();
		String[] old = c.pixels.clone();
		String[] out = CmConfig.emptyPixels();
		for (int y = 0; y < N; y++) {
			StringBuilder row = new StringBuilder();
			for (int x = 0; x < N; x++) row.append(source.at(old, x, y));
			out[y] = row.toString();
		}
		c.pixels = out;
	}

	/** Moves the drawing; what leaves on one side comes back on the other. */
	static void shift(int dx, int dy) {
		map((old, x, y) -> old[Math.floorMod(y - dy, N)].charAt(Math.floorMod(x - dx, N)));
	}

	static void rotate() {
		map((old, x, y) -> old[N - 1 - x].charAt(y));
	}

	static void invert() {
		map((old, x, y) -> old[y].charAt(x) == '.' ? '#' : '.');
	}

	static void clear() {
		map((old, x, y) -> '.');
	}
}

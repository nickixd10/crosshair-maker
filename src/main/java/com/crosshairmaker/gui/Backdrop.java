package com.crosshairmaker.gui;

import com.crosshairmaker.render.Painter;

/** Little pixel landscapes behind the preview, to check that a crosshair is visible everywhere. */
public enum Backdrop {
	PLAINS("Plains") {
		@Override
		int pixel(int x, int y, int w, int h) {
			int hill = h * 6 / 10 + wave(x, 17, 3);
			int far = h / 2 + wave(x + 40, 11, 4);
			if (y >= hill) {
				int depth = y - hill;
				if (depth < 2 + (noise(x, 1) & 1)) return pick(x, y, 0xFF6DB044, 0xFF7CC04E, 0xFF61A03C);
				return pick(x, y, 0xFF8A6242, 0xFF7A5539, 0xFF96704F);
			}
			if (y >= far) return pick(x / 2, y / 2, 0xFF4E8A50, 0xFF477F4A, 0xFF4E8A50);
			boolean cloud = y > h / 9 && y < h / 9 + 4 && (x / 6 * 7) % 5 < 2 || y > h / 4 && y < h / 4 + 3 && (x / 5 * 3 + 2) % 7 < 2;
			if (cloud) return 0xFFF4F8FF;
			return y < h / 5 ? 0xFF6C9DF5 : y < h / 3 ? 0xFF7FACF8 : 0xFF97BEFB;
		}
	},
	CAVE("Cave") {
		@Override
		int pixel(int x, int y, int w, int h) {
			int bx = x / 8, by = y / 8;
			boolean ore = noise(bx * 5 + 3, by * 11) % 7 == 0;
			if (ore && noise(x, y) % 5 < 2 && x % 8 > 0 && x % 8 < 7 && y % 8 > 0 && y % 8 < 7) return noise(x, y) % 5 == 0 ? 0xFFB6FBF2 : 0xFF4BD3CB;
			if (x % 8 == 7 || y % 8 == 7) return 0xFF46464A;
			return pick(x, y, 0xFF5D5D61, 0xFF67676C, 0xFF545458);
		}
	},
	SNOW("Snow") {
		@Override
		int pixel(int x, int y, int w, int h) {
			int ground = h * 6 / 10 + wave(x + 9, 19, 2);
			if (y >= ground) return y - ground < 2 ? 0xFFFFFFFF : pick(x, y, 0xFFEAF2FC, 0xFFF6FAFF, 0xFFDDE9F6);
			int cx = x % 15 - 7, tree = ground - 14 + (x / 15 * 5) % 7;
			if (y > tree && Math.abs(cx) <= (y - tree) % 5 + (y - tree) / 5) return (y - tree) % 5 == 0 ? 0xFFEFF6FF : 0xFF3E6B5C;
			return y < h / 4 ? 0xFFB9CDE6 : 0xFFCCDCEF;
		}
	},
	NETHER("Nether") {
		@Override
		int pixel(int x, int y, int w, int h) {
			int roof = h / 7 + wave(x, 9, 4), lava = h * 7 / 10;
			if (y < roof) return y > roof - 4 && noise(x / 3, 7) % 5 == 0 ? pick(x, y, 0xFFFFD98A, 0xFFF0B45A, 0xFFFFE9B8) : pick(x, y, 0xFF6B2B2B, 0xFF7C3434, 0xFF592222);
			int shore = lava - 3 - wave(x + 5, 13, 5);
			if (y >= lava) return y == lava ? 0xFFFFC04A : pick(x / 2, y, 0xFFF0791F, 0xFFE05F12, 0xFFFF9A33);
			if (y >= shore) return pick(x, y, 0xFF6B2B2B, 0xFF7C3434, 0xFF592222);
			return y < h / 2 ? 0xFF3B1212 : 0xFF551A14;
		}
	},
	END("The End") {
		@Override
		int pixel(int x, int y, int w, int h) {
			int ground = h * 7 / 10 + wave(x, 21, 3);
			if (y >= ground) return pick(x, y, 0xFFDDDFA5, 0xFFCDCF93, 0xFFE9EBB8);
			int px = x - w * 3 / 4;
			if (px >= 0 && px < 6 && y > h / 3) return px == 0 ? 0xFF3B2A57 : pick(x, y, 0xFF17101F, 0xFF241833, 0xFF17101F);
			if (px >= 1 && px < 5 && y > h / 3 - 5 && y <= h / 3) return px == 2 ? 0xFFFFD9F2 : 0xFFE08AD0;
			return noise(x, y) % 61 == 0 ? 0xFF8E7BAA : noise(x + 9, y) % 97 == 0 ? 0xFF4C6B62 : 0xFF130D1C;
		}
	};

	public final String label;
	private int[] cache;
	private int cacheW, cacheH;

	Backdrop(String label) {
		this.label = label;
	}

	/** Color of one art pixel of a w x h picture. */
	abstract int pixel(int x, int y, int w, int h);

	/** Fills the box with the landscape; every art pixel is cell x cell. */
	public void draw(Painter p, int x, int y, int w, int h, int cell) {
		int cw = (w + cell - 1) / cell, ch = (h + cell - 1) / cell;
		if (cache == null || cacheW != cw || cacheH != ch) {
			cache = new int[cw * ch];
			for (int j = 0; j < ch; j++) for (int i = 0; i < cw; i++) cache[j * cw + i] = pixel(i, j, cw, ch);
			cacheW = cw;
			cacheH = ch;
		}
		for (int j = 0; j < ch; j++) {
			int i = 0;
			while (i < cw) {
				int start = i, color = cache[j * cw + i];
				while (i < cw && cache[j * cw + i] == color) i++;
				p.fill(x + start * cell, y + j * cell, Math.min(x + w, x + i * cell), Math.min(y + h, y + (j + 1) * cell), color);
			}
		}
	}

	private static int noise(int x, int y) {
		int n = x * 374761393 + y * 668265263;
		n = (n ^ (n >>> 13)) * 1274126177;
		return (n ^ (n >>> 16)) & 0x7FFFFFFF;
	}

	private static int pick(int x, int y, int a, int b, int c) {
		return switch (noise(x, y) % 6) {
			case 0 -> b;
			case 1 -> c;
			default -> a;
		};
	}

	/** Blocky hills: 0 to size. */
	private static int wave(int x, int length, int size) {
		return (int) Math.round((Math.sin(x * 6.283 / length / 1.7) + Math.sin(x * 6.283 / length / 0.9 + 1)) * size / 4.0 + size / 2.0);
	}
}

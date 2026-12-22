package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.glass.Baked;
import com.crosshairmaker.glass.Canvas;
import com.crosshairmaker.glass.Drawing;
import com.crosshairmaker.glass.Glass;
import com.crosshairmaker.glass.GlassScreen;
import com.crosshairmaker.glass.Pill;
import com.crosshairmaker.glass.Raster;
import com.crosshairmaker.glass.Style;
import java.util.List;

/** Pixel editor: 15 x 15, with the crosshair color and 16 fixed ones. */
final class DrawPage {
	private static final int N = CmConfig.GRID;
	private static final String[] MIRROR = {"Mirror: off", "Mirror: left-right", "Mirror: all sides"};
	/** '#' = crosshair color, 'a'-'p' = palette, '.' = eraser. */
	private static char brush = '#';
	/** 0 off, 1 left-right, 2 all four quarters. */
	private static int mirror = 1;

	private DrawPage() {}

	static void build(CrosshairScreen s, float x, float y, float w, float h) {
		float size = Math.min(h, 460), gap = 30;
		s.add(new Drawable(s, x, y, size));

		float tx = x + size + gap, tw = Math.min(330, (w - size - gap * 2) * 0.5f), g = 9, half = (tw - g) / 2;
		float th = Math.min(38, (size - 24 - g * 4) / 5);
		heading(s, tx, y, tw, "Tools");
		float ty = y + 24;
		s.add(new Pill(s, tx, ty, tw, th, Pill.Kind.SOFT, "Mirror", () -> "flip-horizontal-2", () -> MIRROR[mirror], () -> mirror = (mirror + 1) % 3).on(() -> mirror > 0));
		tool(s, tx, ty + (th + g), half, th, "rotate-cw", "Turn", PixelTools::rotate);
		tool(s, tx + half + g, ty + (th + g), half, th, "contrast", "Invert", PixelTools::invert).tip("Swaps filled and empty pixels");
		tool(s, tx, ty + (th + g) * 2, half, th, "arrow-up", "Up", () -> PixelTools.shift(0, -1));
		tool(s, tx + half + g, ty + (th + g) * 2, half, th, "arrow-down", "Down", () -> PixelTools.shift(0, 1));
		tool(s, tx, ty + (th + g) * 3, half, th, "arrow-left", "Left", () -> PixelTools.shift(-1, 0));
		tool(s, tx + half + g, ty + (th + g) * 3, half, th, "arrow-right", "Right", () -> PixelTools.shift(1, 0));
		tool(s, tx, ty + (th + g) * 4, tw, th, "trash-2", "Clear", PixelTools::clear);

		float cx = tx + tw + gap, cw = Math.min(340, x + w - cx);
		int columns = 6, rows = 3;
		heading(s, cx, y, cw, "Colors");
		float bw = (cw - g * (columns - 1)) / columns, bh = Math.min(bw, (size - 24 - 42 - g * (rows - 1)) / rows);
		for (int i = 0; i < CmConfig.PALETTE.length + 2; i++) {
			char target = i == 0 ? '#' : i == 1 ? '.' : (char) ('a' + i - 2);
			s.add(new Brush(s, cx + i % columns * (bw + g), y + 24 + i / columns * (bh + g), bw, bh, target));
		}
		float ny = y + 24 + rows * (bh + g) + 8;
		s.add(new Drawing(s, cx, ny, cw, 32, c -> {
			c.text(Canvas.fit("Drag to draw. Start on a pixel of", 12, false, cw), cx, ny + 6, 12, false, GlassScreen.MUTED);
			c.text(Canvas.fit("the same color to erase.", 12, false, cw), cx, ny + 23, 12, false, GlassScreen.MUTED);
		}));
	}

	private static void heading(CrosshairScreen s, float x, float y, float w, String text) {
		s.add(new Drawing(s, x, y, w, 16, c -> c.text(text, x, y + 8, 13.5f, true, GlassScreen.TEXT)));
	}

	private static Pill tool(CrosshairScreen s, float x, float y, float w, float h, String icon, String text, Runnable change) {
		return s.add(Pill.text(s, x, y, w, h, Pill.Kind.SOFT, icon, text, () -> {
			change.run();
			CrosshairScreen.edited();
		}));
	}

	private static int color(char c) {
		int own = CmConfig.paletteColor(c);
		return own != 0 ? own : CmConfig.get().color | 0xFF000000;
	}

	private static final class Brush extends Glass {
		private final char target;

		Brush(GlassScreen s, float x, float y, float w, float h, char target) {
			super(s, x, y, w, h, target == '.' ? "Eraser" : "Color");
			this.target = target;
			if (target == '.') tip("Eraser");
			if (target == '#') tip("The main color. It follows the Colors page.");
		}

		@Override
		protected void activate() {
			brush = target;
		}

		@Override
		protected void draw(Canvas c) {
			float r = 12;
			if (target == '.') {
				c.round(Style.SOFT, Style.SOFT_HOT, hot, x, y, w, h, r);
				c.icon("eraser", x + w / 2, y + h / 2, 20, GlassScreen.WHITE);
			} else {
				c.round(ColorPage.swatch(color(target)), x, y, w, h, r);
				int argb = color(target), light = (argb >> 16 & 255) * 3 + (argb >> 8 & 255) * 6 + (argb & 255);
				if (target == '#') c.icon("crosshair", x + w / 2, y + h / 2, 20, light > 1500 ? GlassScreen.DARK : GlassScreen.WHITE);
			}
			if (brush == target) c.round(Style.FRAME, x, y, w, h, r);
			else {
				c.alpha(Math.max(hot, keyboard() ? 1 : 0));
				c.round(Style.FRAME_HOT, x, y, w, h, r);
				c.alpha(1);
			}
		}
	}

	private static final class Drawable extends Glass {
		private char stroke;
		private int lastX, lastY;

		Drawable(GlassScreen s, float x, float y, float size) {
			super(s, x, y, size, size, "Drawing");
		}

		@Override
		protected boolean silent() {
			return true;
		}

		private int column(float px) {
			return (int) Math.floor((px - x) * N / w);
		}

		private int row(float py) {
			return (int) Math.floor((py - y) * N / h);
		}

		@Override
		protected void press(float px, float py) {
			int cx = column(px), cy = row(py);
			stroke = 0;
			if (cx < 0 || cy < 0 || cx >= N || cy >= N) return;
			// starting on a pixel of the same color erases
			stroke = PixelTools.current()[cy].charAt(cx) == brush ? '.' : brush;
			PixelTools.begin();
			put(cx, cy);
			lastX = cx;
			lastY = cy;
			CrosshairScreen.edited();
		}

		@Override
		protected void drag(float px, float py) {
			if (stroke == 0) return;
			int cx = column(px), cy = row(py);
			if (cx == lastX && cy == lastY) return;
			// a line from the last place, so fast strokes have no holes
			int steps = Math.max(Math.abs(cx - lastX), Math.abs(cy - lastY));
			for (int i = 1; i <= steps; i++) {
				put(Math.round(lastX + (cx - lastX) * i / (float) steps), Math.round(lastY + (cy - lastY) * i / (float) steps));
			}
			lastX = cx;
			lastY = cy;
			CrosshairScreen.edited();
		}

		private void put(int x, int y) {
			CmConfig c = CmConfig.get();
			c.setPixel(x, y, stroke);
			if (mirror >= 1) c.setPixel(N - 1 - x, y, stroke);
			if (mirror == 2) {
				c.setPixel(x, N - 1 - y, stroke);
				c.setPixel(N - 1 - x, N - 1 - y, stroke);
			}
		}

		private void paint(Raster out, String[] rows, float corner) {
			for (int j = 0; j < out.h; j++) {
				int cy = j * N / out.h;
				for (int i = 0; i < out.w; i++) {
					int cx = i * N / out.w;
					char c = rows[cy].charAt(cx);
					boolean axis = cx == N / 2 || cy == N / 2, odd = (cx + cy) % 2 == 1;
					// the grid stays see-through, so the glass shows
					int argb = axis ? odd ? 0x8C2C1650 : 0x8C3A2166 : odd ? 0x8C120828 : 0x8C1C0F38;
					if (c != '.') {
						argb = color(c);
						// a little light on top and shade below makes the pixels look like tiles
						int top = cy * out.h / N, high = (cy + 1) * out.h / N - top, edge = Math.max(1, high / 12);
						if (j - top < edge) argb = Canvas.mix(argb, 0xFFFFFFFF, 0.3f);
						else if (j - top >= high - edge) argb = Canvas.mix(argb, 0xFF000000, 0.2f);
					}
					out.px[j * out.w + i] = argb;
				}
			}
			Baked.round(out, corner, 1);
		}

		private void mark(Canvas c, int cx, int cy, float alpha) {
			if (cx < 0 || cy < 0 || cx >= N || cy >= N) return;
			c.alpha(alpha);
			c.round(Style.FRAME_HOT, x + w * cx / N, y + h * cy / N, w / N, h / N, 4);
			c.alpha(1);
		}

		@Override
		protected void draw(Canvas c) {
			String[] rows = PixelTools.current();
			float corner = screen.pixels(18);
			c.baked(screen.baked("drawing"), List.of(String.join("", rows), CmConfig.get().color), x, y, w, h, out -> paint(out, rows, corner));
			if (!hover()) return;
			int cx = column(mx()), cy = row(my());
			if (mirror >= 1) mark(c, N - 1 - cx, cy, 0.5f);
			if (mirror == 2) {
				mark(c, cx, N - 1 - cy, 0.5f);
				mark(c, N - 1 - cx, N - 1 - cy, 0.5f);
			}
			mark(c, cx, cy, 1);
			mark(c, cx, cy, 1);
		}
	}
}

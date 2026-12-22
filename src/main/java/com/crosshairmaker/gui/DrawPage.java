package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.render.Painter;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Pixel editor: 15 x 15, with the crosshair color and 16 fixed ones. */
final class DrawPage {
	private static final int N = CmConfig.GRID;
	/** '#' = crosshair color, 'a'-'p' = palette, '.' = eraser. */
	private static char brush = '#';
	/** 0 off, 1 left-right, 2 all four quarters. */
	private static int mirror = 1;

	private DrawPage() {}

	static void build(CrosshairScreen s, int x, int y, int w, int h) {
		int palette = 13, tool = 17;
		int cell = Math.min((w - tool - 5 - 2) / N, (h - palette - 5 - 2) / N);
		int size = cell * N + 2;
		int spare = w - size - 5;
		int columns = Math.max(1, Math.min(2, (spare + 2) / (tool + 2)));
		int left = x + Math.max(0, (w - size - 5 - columns * (tool + 2) + 2) / 2);
		s.add(new Canvas(left, y, size, cell));

		Runnable[] actions = {
			() -> {
				mirror = (mirror + 1) % 3;
				s.say(new String[]{"Mirror off", "Mirror left and right", "Mirror in all four quarters"}[mirror]);
				s.refresh();
			},
			() -> edit(PixelTools::rotate), () -> edit(() -> PixelTools.shift(0, -1)), () -> edit(() -> PixelTools.shift(0, 1)),
			() -> edit(() -> PixelTools.shift(-1, 0)), () -> edit(() -> PixelTools.shift(1, 0)),
			() -> edit(PixelTools::invert), () -> edit(PixelTools::clear)
		};
		Icon[] icons = {mirror == 0 ? Icon.MIRROR_OFF : mirror == 1 ? Icon.MIRROR_LR : Icon.MIRROR_ALL, Icon.RELOAD, Icon.UP, Icon.DOWN, Icon.LEFT, Icon.RIGHT, Icon.INVERT, Icon.TRASH};
		String[] names = {"Mirror", "Turn", "Move up", "Move down", "Move left", "Move right", "Swap filled and empty", "Clear"};
		int rows = (icons.length + columns - 1) / columns;
		int pitch = Math.min(tool + 3, (size - tool) / Math.max(1, rows - 1));
		for (int i = 0; i < icons.length; i++) {
			FlatButton b = FlatButton.icon(left + size + 5 + i % columns * (tool + 2), y + i / columns * pitch, tool, icons[i], names[i], actions[i]);
			if (i == 0) b.on(() -> mirror > 0);
			s.add(b);
		}

		int py = Math.min(y + size + 5, y + h - palette), colors = CmConfig.PALETTE.length + 2;
		for (int i = 0; i < colors; i++) {
			int x0 = x + w * i / colors, x1 = x + w * (i + 1) / colors;
			s.add(new Brush(x0, py, x1 - x0, palette, i == 0 ? '#' : i == colors - 1 ? '.' : (char) ('a' + i - 1)));
		}
	}

	private static void edit(Runnable change) {
		change.run();
		CrosshairScreen.edited();
	}

	private static int color(char c) {
		int own = CmConfig.paletteColor(c);
		return own != 0 ? own : CmConfig.get().color | 0xFF000000;
	}

	private static final class Brush extends CanvasButton {
		private final char target;

		Brush(int x, int y, int w, int h, char target) {
			super(x, y, w, h, Component.literal(target == '.' ? "Eraser" : "Color"));
			this.target = target;
			if (target == '.') setTooltip(Tooltip.create(Component.literal("Eraser")));
			if (target == '#') setTooltip(Tooltip.create(Component.literal("The main color. It follows the Colors tab.")));
		}

		@Override
		protected void activate() {
			brush = target;
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), w = getWidth(), h = getHeight();
			boolean on = brush == target;
			int top = on ? y - 2 : y;
			p.fill(x, top, x + w, y + h, Theme.INK);
			if (target == '.') {
				p.fill(x + 1, top + 1, x + w - 1, y + h - 1, Theme.RAISED);
				for (int i = 0; i < w - 4; i++) {
					int py = top + 2 + i * (h - 5) / Math.max(1, w - 5);
					p.fill(x + 2 + i, py, x + 3 + i, py + 2, 0xFFFF6B7E);
				}
			} else {
				int c = color(target);
				p.fill(x + 1, top + 1, x + w - 1, y + h - 1, c);
				p.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, Icon.shade(c, 0.72f));
				if (target == '#') p.fill(x + w / 2 - 1, top + 4, x + w / 2 + 1, top + 6, Theme.INK);
			}
			if (on || isHovered()) Theme.frame(p, x, top, w, y + h - top, on ? 0xFFFFFFFF : Theme.AMETHYST_HI);
			Theme.focus(p, this);
		}
	}

	private static final class Canvas extends CanvasButton {
		private final int cell;
		private char stroke;
		private int lastX, lastY;

		Canvas(int x, int y, int size, int cell) {
			super(x, y, size, size, Component.literal("Drawing"));
			this.cell = cell;
		}

		@Override
		protected boolean silent() {
			return true;
		}

		private int column(double mouseX) {
			return (int) Math.floor((mouseX - getX() - 1) / cell);
		}

		private int row(double mouseY) {
			return (int) Math.floor((mouseY - getY() - 1) / cell);
		}

		@Override
		protected void mouseDown(double mouseX, double mouseY) {
			int cx = column(mouseX), cy = row(mouseY);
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
		protected void mouseDrag(double mouseX, double mouseY) {
			if (stroke == 0) return;
			int cx = column(mouseX), cy = row(mouseY);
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

		private void mark(Painter p, int cx, int cy, int color) {
			if (cx < 0 || cy < 0 || cx >= N || cy >= N) return;
			Theme.frame(p, getX() + 1 + cx * cell, getY() + 1 + cy * cell, cell, cell, color);
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), s = getWidth();
			Theme.well(p, x, y, s, s);
			String[] rows = PixelTools.current();
			for (int cy = 0; cy < N; cy++) {
				for (int cx = 0; cx < N; cx++) {
					char c = rows[cy].charAt(cx);
					int px = x + 1 + cx * cell, py = y + 1 + cy * cell;
					boolean axis = cx == N / 2 || cy == N / 2, odd = (cx + cy) % 2 == 1;
					int color = c != '.' ? color(c) : axis ? (odd ? 0xFF3A2954 : 0xFF33234B) : odd ? 0xFF281B3B : 0xFF221632;
					p.fill(px, py, px + cell, py + cell, color);
					if (c != '.' && cell > 5) p.fill(px, py + cell - 1, px + cell, py + cell, Icon.shade(color, 0.9f));
				}
			}
			if (isHovered()) {
				int cx = column(mouseX), cy = row(mouseY);
				if (mirror >= 1) mark(p, N - 1 - cx, cy, 0x90FECBE6);
				if (mirror == 2) {
					mark(p, cx, N - 1 - cy, 0x90FECBE6);
					mark(p, N - 1 - cx, N - 1 - cy, 0x90FECBE6);
				}
				mark(p, cx, cy, 0xFFFFFFFF);
			}
			Theme.focus(p, this);
		}
	}
}

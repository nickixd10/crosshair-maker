package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.render.Painter;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;

/** Builds a crosshair from arms, a dot, a ring and an outline. */
final class ShapePage {
	private ShapePage() {}

	static void build(CrosshairScreen s, int x, int y, int w, int h) {
		int pad = 47;
		s.add(new ArmPad(x, y, pad));
		int rx = x + pad + 8, rw = w - pad - 8, half = (rw - 2) / 2;
		s.add(FlatButton.text(rx, y, half, 15, "Plus", () -> {
			CmConfig.get().diagonal = false;
			CrosshairScreen.shapeEdited();
		}).on(() -> !CmConfig.get().diagonal));
		s.add(FlatButton.text(rx + half + 2, y, rw - half - 2, 15, "X", () -> {
			CmConfig.get().diagonal = true;
			CrosshairScreen.shapeEdited();
		}).on(() -> CmConfig.get().diagonal));
		s.add(new SwitchRow(rx, y + 19, rw, 12, "Dot", null, () -> CmConfig.get().dot, v -> {
			CmConfig.get().dot = v;
			CrosshairScreen.shapeEdited();
			s.refresh();
		}));
		s.add(new SwitchRow(rx, y + 34, rw, 12, "Ring", null, () -> CmConfig.get().circle, v -> {
			CmConfig.get().circle = v;
			CrosshairScreen.shapeEdited();
			s.refresh();
		}));

		int gap = Math.max(1, Math.min(4, (h - pad - 8 - 7 * 13 - 3 * 12 - 12) / 7));
		int row = 13 + gap / 2;
		int cy = y + pad + 6;
		CmConfig c = CmConfig.get();
		cy = heading(s, "Arms", x, cy, w);
		slider(s, x, cy, w, "Length", 0, 20, () -> CmConfig.get().armLength, String::valueOf, v -> CmConfig.get().armLength = v);
		slider(s, x, cy + row, w, "Gap", 0, 15, () -> CmConfig.get().gap, String::valueOf, v -> CmConfig.get().gap = v);
		slider(s, x, cy + row * 2, w, "Thickness", 1, 6, () -> CmConfig.get().thickness, String::valueOf, v -> CmConfig.get().thickness = v);
		cy = heading(s, "Center", x, cy + row * 3 + gap, w);
		slider(s, x, cy, w, "Dot size", 1, 6, () -> CmConfig.get().dotSize, String::valueOf, v -> CmConfig.get().dotSize = v).active = c.dot;
		slider(s, x, cy + row, w, "Ring size", 2, 20, () -> CmConfig.get().circleRadius, String::valueOf, v -> CmConfig.get().circleRadius = v).active = c.circle;
		slider(s, x, cy + row * 2, w, "Ring width", 1, 4, () -> CmConfig.get().circleThickness, String::valueOf, v -> CmConfig.get().circleThickness = v).active = c.circle;
		int oy = cy + row * 3 + gap + 1;
		int labels = labelWidth(w);
		s.add(new SliderRow(x, oy, w, "Outline", labels, 24, 0, 3, () -> CmConfig.get().outline, v -> v == 0 ? "off" : String.valueOf(v), v -> {
			CmConfig.get().outline = v;
			CrosshairScreen.edited();
		}));
		if (!"shape".equals(c.mode) && y + h - oy - 14 >= 9) {
			s.add(new Picture(x, y + h - 9, w, 9, p ->
				p.text(Theme.fit(p, "Changing these replaces your drawing", w), x, y + h - 9, Theme.FAINT, false)));
		}
	}

	private static int labelWidth(int w) {
		return w >= 220 ? 66 : 58;
	}

	private static int heading(CrosshairScreen s, String text, int x, int y, int w) {
		s.add(new Picture(x, y, w, 9, p -> Theme.heading(p, text, x, y, w)));
		return y + 11;
	}

	private static SliderRow slider(CrosshairScreen s, int x, int y, int w, String label, int min, int max, IntSupplier value, IntFunction<String> format, IntConsumer setter) {
		return s.add(new SliderRow(x, y, w, label, labelWidth(w), 24, min, max, value, format, v -> {
			setter.accept(v);
			CrosshairScreen.shapeEdited();
		}));
	}

	/** Click the arms to show or hide them; with an X the arms sit in the corners. */
	private static final class ArmPad extends CanvasButton {
		ArmPad(int x, int y, int size) {
			super(x, y, size, size, Component.literal("Arms"));
		}

		private static boolean get(int arm) {
			CmConfig c = CmConfig.get();
			return switch (arm) {
				case 0 -> c.armTop;
				case 1 -> c.armRight;
				case 2 -> c.armBottom;
				case 3 -> c.armLeft;
				default -> c.dot;
			};
		}

		/** Column and row of an arm in the 3 x 3 pad. */
		private static int[] cell(int arm) {
			if (arm == 4) return new int[]{1, 1};
			// clockwise from the top; an X starts at the top right
			return CmConfig.get().diagonal
				? new int[][]{{2, 0}, {2, 2}, {0, 2}, {0, 0}}[arm]
				: new int[][]{{1, 0}, {2, 1}, {1, 2}, {0, 1}}[arm];
		}

		private int armAt(double mouseX, double mouseY) {
			int col = (int) ((mouseX - getX() - 1) * 3 / (getWidth() - 2)), row = (int) ((mouseY - getY() - 1) * 3 / (getHeight() - 2));
			for (int arm = 0; arm < 5; arm++) if (cell(arm)[0] == col && cell(arm)[1] == row) return arm;
			return -1;
		}

		@Override
		protected void mouseDown(double mouseX, double mouseY) {
			CmConfig c = CmConfig.get();
			switch (armAt(mouseX, mouseY)) {
				case 0 -> c.armTop = !c.armTop;
				case 1 -> c.armRight = !c.armRight;
				case 2 -> c.armBottom = !c.armBottom;
				case 3 -> c.armLeft = !c.armLeft;
				case 4 -> c.dot = !c.dot;
				default -> {
					return;
				}
			}
			if (c.armLength == 0) c.armLength = 4;
			CrosshairScreen.shapeEdited();
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), s = getWidth(), cell = (s - 2) / 3;
			Theme.well(p, x, y, s, s);
			int hot = isHovered() ? armAt(mouseX, mouseY) : -1;
			boolean diagonal = CmConfig.get().diagonal;
			for (int arm = 0; arm < 5; arm++) {
				int cx = x + 1 + cell(arm)[0] * cell, cy = y + 1 + cell(arm)[1] * cell;
				Theme.button(p, cx, cy, cell, cell, get(arm) ? Theme.Look.ON : arm == hot ? Theme.Look.HOVER : Theme.Look.NORMAL);
				int color = get(arm) ? 0xFFFFFFFF : Theme.MUTED;
				int mx = cx + cell / 2, my = cy + cell / 2 - 1;
				if (arm == 4) {
					p.fill(mx - 1, my - 1, mx + 2, my + 2, color);
				} else if (!diagonal) {
					boolean vertical = arm % 2 == 0;
					p.fill(mx - (vertical ? 0 : 3), my - (vertical ? 3 : 0), mx + (vertical ? 1 : 4), my + (vertical ? 4 : 1), color);
				} else {
					int dir = arm == 0 || arm == 2 ? -1 : 1;
					for (int i = -3; i <= 3; i++) p.fill(mx + i, my + i * dir, mx + i + 1, my + i * dir + 1, color);
				}
			}
			Theme.focus(p, this);
		}
	}
}

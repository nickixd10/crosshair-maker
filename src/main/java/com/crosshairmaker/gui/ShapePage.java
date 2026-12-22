package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.glass.Canvas;
import com.crosshairmaker.glass.Drawing;
import com.crosshairmaker.glass.Glass;
import com.crosshairmaker.glass.GlassScreen;
import com.crosshairmaker.glass.Segments;
import com.crosshairmaker.glass.Slider;
import com.crosshairmaker.glass.Style;
import com.crosshairmaker.glass.Toggle;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Builds a crosshair from arms, a dot, a ring and an outline. */
final class ShapePage {
	private static final float[] PILL = new float[2];

	private ShapePage() {}

	static void build(CrosshairScreen s, float x, float y, float w, float h) {
		h = Math.min(h, 420);
		float gap = 34, pad = Math.min(h - 44, Math.min(300, w * 0.24f)), cw = (w - pad - gap * 2) / 2;
		s.add(new Segments(s, x, y, pad, 34, "Kind", List.of("Plus", "X"), 13, 16, PILL, () -> CmConfig.get().diagonal ? 1 : 0, i -> {
			CmConfig.get().diagonal = i == 1;
			CrosshairScreen.shapeEdited();
		}).well());
		s.add(new ArmPad(s, x, y + 44, pad));

		CmConfig c = CmConfig.get();
		float ax = x + pad + gap, step = (h - 38) / 3;
		slider(s, ax, y, cw, "Length", 0, 20, () -> CmConfig.get().armLength, v -> CmConfig.get().armLength = v, () -> true);
		slider(s, ax, y + step, cw, "Gap", 0, 15, () -> CmConfig.get().gap, v -> CmConfig.get().gap = v, () -> true);
		slider(s, ax, y + step * 2, cw, "Thickness", 1, 6, () -> CmConfig.get().thickness, v -> CmConfig.get().thickness = v, () -> true);
		s.add(new Slider(s, ax, y + step * 3, cw, 38, "Outline", 0, 3, () -> CmConfig.get().outline, v -> v == 0 ? "Off" : String.valueOf(v), v -> {
			CmConfig.get().outline = v;
			CrosshairScreen.edited();
		}));

		float bx = ax + cw + gap, th = 42, space = (h - th * 2 - 38 * 3) / 4;
		s.add(new Toggle(s, bx, y, cw, th, "circle-dot", "Dot", "", () -> CmConfig.get().dot, v -> {
			CmConfig.get().dot = v;
			CrosshairScreen.shapeEdited();
		}));
		float cy = y + th + space;
		slider(s, bx, cy, cw, "Dot size", 1, 6, () -> CmConfig.get().dotSize, v -> CmConfig.get().dotSize = v, () -> CmConfig.get().dot);
		cy += 38 + space;
		s.add(new Toggle(s, bx, cy, cw, th, "circle", "Ring", "", () -> CmConfig.get().circle, v -> {
			CmConfig.get().circle = v;
			CrosshairScreen.shapeEdited();
		}));
		cy += th + space;
		slider(s, bx, cy, cw, "Ring size", 2, 20, () -> CmConfig.get().circleRadius, v -> CmConfig.get().circleRadius = v, () -> CmConfig.get().circle);
		cy += 38 + space;
		slider(s, bx, cy, cw, "Ring width", 1, 4, () -> CmConfig.get().circleThickness, v -> CmConfig.get().circleThickness = v, () -> CmConfig.get().circle);
		float room = s.pageBottom() - y - h;
		if (!"shape".equals(c.mode) && room > 16) {
			float ny = y + h + room / 2 + 6;
			s.add(new Drawing(s, x, ny - 8, w, 16, d -> d.text("Changing something here replaces your drawing.", x, ny, 12, false, GlassScreen.MUTED)));
		}
	}

	private static void slider(CrosshairScreen s, float x, float y, float w, String label, int min, int max, IntSupplier value, IntConsumer setter, BooleanSupplier works) {
		s.add(new Slider(s, x, y, w, 38, label, min, max, value, String::valueOf, v -> {
			setter.accept(v);
			CrosshairScreen.shapeEdited();
		}).works(works));
	}

	/** Click the arms to show or hide them; with an X the arms sit in the corners. */
	private static final class ArmPad extends Glass {
		private final float[] lit = new float[5], warm = new float[5];

		ArmPad(GlassScreen s, float x, float y, float size) {
			super(s, x, y, size, size, "Arms");
			for (int i = 0; i < 5; i++) lit[i] = get(i) ? 1 : 0;
			tip("Click a part to show or hide it");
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

		private int armAt(float px, float py) {
			int col = (int) ((px - x) * 3 / w), row = (int) ((py - y) * 3 / h);
			for (int arm = 0; arm < 5; arm++) if (cell(arm)[0] == col && cell(arm)[1] == row) return arm;
			return -1;
		}

		@Override
		protected void press(float px, float py) {
			CmConfig c = CmConfig.get();
			switch (armAt(px, py)) {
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
		protected void draw(Canvas c) {
			c.round(Style.WELL, x, y, w, h, 20);
			int under = hover() ? armAt(mx(), my()) : -1;
			float inner = 7, size = (w - inner * 4) / 3;
			for (int arm = 0; arm < 5; arm++) {
				lit[arm] = screen.approach(lit[arm], get(arm) ? 1 : 0, 16);
				warm[arm] = screen.approach(warm[arm], arm == under ? 1 : 0, 16);
				int col = cell(arm)[0], row = cell(arm)[1];
				float cx = x + inner + col * (size + inner), cy = y + inner + row * (size + inner);
				c.round(Style.SOFT, Style.SOFT_HOT, warm[arm], cx, cy, size, size, 14);
				c.alpha(lit[arm]);
				c.round(Style.PRIMARY, cx, cy, size, size, 14);
				c.alpha(1);
				String icon = arm == 4 ? "dot" : CmConfig.get().diagonal ? arm % 2 == 0 ? "slash-up" : "slash-down" : arm % 2 == 0 ? "bar-vertical" : "minus";
				c.icon(icon, cx + size / 2, cy + size / 2, arm == 4 ? 40 : 24, Canvas.mix(GlassScreen.MUTED, GlassScreen.WHITE, lit[arm]));
			}
		}
	}
}

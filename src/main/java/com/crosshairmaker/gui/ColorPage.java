package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.render.Painter;
import java.util.Locale;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Color picker for the crosshair, its edge, the aim color and the hit marker. */
final class ColorPage {
	enum Slot {
		MAIN("Main", "The color of the crosshair"),
		EDGE("Edge", "The outline around it"),
		AIM("Aim", "While you aim at a mob or player"),
		HIT("Hit", "The hit marker");

		final String label, tip;

		Slot(String label, String tip) {
			this.label = label;
			this.tip = tip;
		}
	}

	private static final int[] SWATCHES = {
		0xFFFFFF, 0xC8C8D4, 0x6E6E7C, 0x000000, 0xFF3B3B, 0xFF8A2A, 0xFFD23F, 0xFFF59A,
		0x7CFF9B, 0x2BD94F, 0x5CE1FF, 0x2F9BFF, 0x4F5BFF, 0x9A5BFF, 0xE05BFF, 0xFF7AB8
	};

	private static Slot slot = Slot.MAIN;
	/** Kept separately, so the hue is not lost when a color gets black or gray. */
	private static float hue, saturation, brightness;
	private static EditBox hexBox;
	private static boolean syncing;

	private ColorPage() {}

	static void build(CrosshairScreen s, int x, int y, int w, int h) {
		int n = Slot.values().length, bw = (w - (n - 1) * 2) / n;
		for (Slot t : Slot.values()) s.add(new SlotButton(s, x + t.ordinal() * (bw + 2), y, t.ordinal() == n - 1 ? w - (n - 1) * (bw + 2) : bw, t));
		readHsv();

		int columns = w >= 224 ? 16 : 8, rows = SWATCHES.length / columns, sh = 14;
		int below = 5 + 14 + 5 + rows * sh + 5 + 16;
		int py = y + 20, ph = Math.min(96, h - 20 - below);
		int bar = 13;
		s.add(new Square(x, py, w - (bar + 4) * 2, ph));
		s.add(new Bar(x + w - bar * 2 - 4, py, bar, ph, true));
		s.add(new Bar(x + w - bar, py, bar, ph, false));

		int cy = py + ph + 5;
		hexBox = s.field(x, cy, 58, "Hex color", 9);
		hexBox.setValue(hex(get()));
		hexBox.setTooltip(Tooltip.create(Component.literal("Type a color, like #FF8800")));
		hexBox.setResponder(text -> {
			if (syncing) return;
			Integer rgb = parseHex(text);
			if (rgb != null) {
				set((get() & 0xFF000000) | rgb);
				readHsv();
			}
		});
		int opacityY = cy + 3;
		s.add(new Picture(x + 62, cy, w - 62, 14, p -> {
			int opacity = Math.round((get() >>> 24) * 100 / 255f);
			p.text(Theme.fit(p, "Opacity " + opacity + "%", w - 64), x + 66, opacityY, Theme.MUTED, false);
		}));
		cy += 19;
		for (int i = 0; i < SWATCHES.length; i++) {
			int cx0 = x + w * (i % columns) / columns, cx1 = x + w * (i % columns + 1) / columns;
			s.add(new Swatch(cx0, cy + i / columns * sh, cx1 - cx0 - (i % columns == columns - 1 ? 0 : 1), sh - 1, SWATCHES[i]));
		}
		int by = Math.min(cy + rows * sh + 5 + Math.max(0, (y + h - (cy + rows * sh + 5) - 16) / 3), y + h - 16);
		switch (slot) {
			case MAIN -> s.add(FlatButton.text(x, by, w, 16, "Swap main and edge", () -> {
				CmConfig c = CmConfig.get();
				int main = c.color;
				c.color = c.outlineColor;
				c.outlineColor = main;
				CrosshairScreen.edited();
				s.refresh();
			}));
			case EDGE -> s.add(new SliderRow(x, by + 2, w, "Outline", w >= 220 ? 66 : 58, 24, 0, 3, () -> CmConfig.get().outline,
				v -> v == 0 ? "off" : String.valueOf(v), v -> {
					CmConfig.get().outline = v;
					CrosshairScreen.edited();
				}));
			case AIM -> s.add(new SwitchRow(x, by, w, 16, "Use the aim color", null, () -> CmConfig.get().targetColorEnabled, v -> {
				CmConfig.get().targetColorEnabled = v;
				CmConfig.changed();
			}));
			case HIT -> s.add(new SwitchRow(x, by, w, 16, "Show a hit marker", null, () -> CmConfig.get().hitMarker, v -> {
				CmConfig.get().hitMarker = v;
				CmConfig.changed();
			}));
		}
	}

	static int get() {
		return get(slot);
	}

	private static int get(Slot s) {
		CmConfig c = CmConfig.get();
		return switch (s) {
			case MAIN -> c.color;
			case EDGE -> c.outlineColor;
			case AIM -> c.targetColor;
			case HIT -> c.hitMarkerColor;
		};
	}

	private static void set(int argb) {
		CmConfig c = CmConfig.get();
		switch (slot) {
			case MAIN -> {
				c.color = argb;
				CrosshairScreen.edited();
			}
			case EDGE -> {
				c.outlineColor = argb;
				if (c.outline == 0) c.outline = 1;
				CrosshairScreen.edited();
			}
			case AIM -> {
				c.targetColor = argb;
				c.targetColorEnabled = true;
				CmConfig.changed();
			}
			case HIT -> {
				c.hitMarkerColor = argb;
				c.hitMarker = true;
				CmConfig.changed();
			}
		}
	}

	private static void readHsv() {
		int argb = get();
		if (((java.awt.Color.HSBtoRGB(hue, saturation, brightness) ^ argb) & 0xFFFFFF) == 0) return;
		float[] hsv = java.awt.Color.RGBtoHSB(argb >> 16 & 255, argb >> 8 & 255, argb & 255, null);
		if (hsv[1] > 0 && hsv[2] > 0) hue = hsv[0];
		if (hsv[2] > 0) saturation = hsv[1];
		brightness = hsv[2];
	}

	private static void writeHsv() {
		set((get() & 0xFF000000) | (java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF));
		syncHex();
	}

	private static void syncHex() {
		syncing = true;
		if (hexBox != null) hexBox.setValue(hex(get()));
		syncing = false;
	}

	static String hex(int argb) {
		return String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
	}

	static Integer parseHex(String text) {
		String t = text.trim();
		if (t.startsWith("#")) t = t.substring(1);
		if (t.length() != 6) return null;
		try {
			return Integer.parseInt(t, 16);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static float unit(double v) {
		return (float) Math.max(0, Math.min(1, v));
	}

	private static final class SlotButton extends CanvasButton {
		private final CrosshairScreen screen;
		private final Slot target;

		SlotButton(CrosshairScreen screen, int x, int y, int w, Slot target) {
			super(x, y, w, 16, Component.literal(target.label));
			this.screen = screen;
			this.target = target;
			setTooltip(Tooltip.create(Component.literal(target.tip)));
		}

		@Override
		protected void activate() {
			slot = target;
			screen.refresh();
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), w = getWidth(), h = getHeight();
			boolean on = slot == target;
			Theme.button(p, x, y, w, h, on ? Theme.Look.ON : isHovered() ? Theme.Look.HOVER : Theme.Look.NORMAL);
			int tw = p.textWidth(target.label), cx = x + (w - tw - 11) / 2;
			p.fill(cx, y + 3, cx + 8, y + 11, Theme.INK);
			p.fill(cx + 1, y + 4, cx + 7, y + 10, get(target) | 0xFF000000);
			p.text(target.label, cx + 11, y + 4, on ? 0xFFFFFFFF : Theme.TEXT);
			Theme.focus(p, this);
		}
	}

	/** Saturation from left to right, brightness from bottom to top. */
	private static final class Square extends CanvasButton {
		Square(int x, int y, int w, int h) {
			super(x, y, w, h, Component.literal("Shade"));
		}

		@Override
		protected boolean silent() {
			return true;
		}

		@Override
		protected void mouseDown(double mouseX, double mouseY) {
			mouseDrag(mouseX, mouseY);
		}

		@Override
		protected void mouseDrag(double mouseX, double mouseY) {
			saturation = unit((mouseX - getX() - 1) / (getWidth() - 3));
			brightness = 1 - unit((mouseY - getY() - 1) / (getHeight() - 3));
			writeHsv();
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), w = getWidth(), h = getHeight(), cell = 4;
			Theme.well(p, x, y, w, h);
			int columns = (w - 2 + cell - 1) / cell, rows = (h - 2 + cell - 1) / cell;
			for (int j = 0; j < rows; j++) {
				for (int i = 0; i < columns; i++) {
					int color = java.awt.Color.HSBtoRGB(hue, i / (float) (columns - 1), 1 - j / (float) (rows - 1));
					int px = x + 1 + i * cell, py = y + 1 + j * cell;
					p.fill(px, py, Math.min(x + w - 1, px + cell), Math.min(y + h - 1, py + cell), color);
				}
			}
			int cx = x + 1 + Math.round(saturation * (w - 3)), cy = y + 1 + Math.round((1 - brightness) * (h - 3));
			Theme.frame(p, cx - 3, cy - 3, 7, 7, 0xFF000000);
			Theme.frame(p, cx - 2, cy - 2, 5, 5, 0xFFFFFFFF);
			Theme.focus(p, this);
		}
	}

	/** Vertical bar: hue, or opacity. */
	private static final class Bar extends CanvasButton {
		private final boolean isHue;

		Bar(int x, int y, int w, int h, boolean isHue) {
			super(x, y, w, h, Component.literal(isHue ? "Hue" : "Opacity"));
			this.isHue = isHue;
			setTooltip(Tooltip.create(Component.literal(isHue ? "Hue" : "Opacity")));
		}

		@Override
		protected boolean silent() {
			return true;
		}

		private float value() {
			return isHue ? hue : 1 - (get() >>> 24) / 255f;
		}

		private void put(float v) {
			if (isHue) {
				hue = Math.min(v, 0.9999f);
				if (saturation == 0) saturation = 1;
				if (brightness == 0) brightness = 1;
				writeHsv();
			} else {
				set(Math.round((1 - v) * 255) << 24 | get() & 0xFFFFFF);
			}
		}

		@Override
		protected void mouseDown(double mouseX, double mouseY) {
			mouseDrag(mouseX, mouseY);
		}

		@Override
		protected void mouseDrag(double mouseX, double mouseY) {
			put(unit((mouseY - getY() - 1) / (getHeight() - 3)));
		}

		@Override
		protected boolean wheel(double amount) {
			put(unit(value() + (amount > 0 ? -0.02 : 0.02)));
			return true;
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), w = getWidth(), h = getHeight(), cell = 4;
			Theme.well(p, x, y, w, h);
			int rows = (h - 2 + cell - 1) / cell;
			for (int j = 0; j < rows; j++) {
				int y1 = y + 1 + j * cell, y2 = Math.min(y + h - 1, y1 + cell);
				if (isHue) {
					p.fill(x + 1, y1, x + w - 1, y2, java.awt.Color.HSBtoRGB(j / (float) rows, 0.85f, 1));
				} else {
					int half = x + w / 2;
					p.fill(x + 1, y1, half, y2, j % 2 == 0 ? 0xFFB0B0B0 : 0xFF707070);
					p.fill(half, y1, x + w - 1, y2, j % 2 == 0 ? 0xFF707070 : 0xFFB0B0B0);
					int a = Math.round(255 * (1 - j / (float) (rows - 1)));
					p.fill(x + 1, y1, x + w - 1, y2, a << 24 | get() & 0xFFFFFF);
				}
			}
			int cy = y + 1 + Math.round(value() * (h - 3));
			p.fill(x - 2, cy - 2, x + w + 2, cy + 3, 0xFF000000);
			p.fill(x - 1, cy - 1, x + w + 1, cy + 2, 0xFFFFFFFF);
			Theme.focus(p, this);
		}
	}

	private static final class Swatch extends CanvasButton {
		private final int rgb;

		Swatch(int x, int y, int w, int h, int rgb) {
			super(x, y, w, h, Component.literal(hex(rgb)));
			this.rgb = rgb;
		}

		@Override
		protected void activate() {
			set((get() & 0xFF000000) | rgb);
			readHsv();
			syncHex();
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), w = getWidth(), h = getHeight();
			boolean on = (get() & 0xFFFFFF) == rgb;
			p.fill(x, y, x + w, y + h, Theme.INK);
			p.fill(x + 1, y + 1, x + w - 1, y + h - 1, rgb | 0xFF000000);
			p.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, Icon.shade(rgb | 0xFF000000, 0.72f));
			if (on || isHovered()) Theme.frame(p, x, y, w, h, on ? 0xFFFFFFFF : Theme.AMETHYST_HI);
			Theme.focus(p, this);
		}
	}
}

package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.glass.Baked;
import com.crosshairmaker.glass.Canvas;
import com.crosshairmaker.glass.Drawing;
import com.crosshairmaker.glass.Field;
import com.crosshairmaker.glass.Glass;
import com.crosshairmaker.glass.GlassScreen;
import com.crosshairmaker.glass.Pill;
import com.crosshairmaker.glass.Raster;
import com.crosshairmaker.glass.Segments;
import com.crosshairmaker.glass.Slider;
import com.crosshairmaker.glass.Style;
import com.crosshairmaker.glass.Toggle;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Color picker for the crosshair, its edge, the aim color and the hit marker. */
final class ColorPage {
	enum Slot {
		MAIN("Main", "The color of the crosshair"),
		EDGE("Edge", "The outline around it"),
		AIM("Aim", "While you aim at a mob or player"),
		HIT("Hit", "The X when you hit something");

		final String label, note;

		Slot(String label, String note) {
			this.label = label;
			this.note = note;
		}
	}

	private static final int[] SWATCHES = {
		0xFFFFFF, 0xC8C8D4, 0x6E6E7C, 0x000000, 0xFF3B3B, 0xFF8A2A, 0xFFD23F, 0xFFF59A,
		0x7CFF9B, 0x2BD94F, 0x5CE1FF, 0x2F9BFF, 0x4F5BFF, 0x9A5BFF, 0xE05BFF, 0xFF7AB8
	};
	private static final List<String> SLOTS = Arrays.stream(Slot.values()).map(s -> s.label).toList();
	private static final float[] PILL = new float[2];

	private static Slot slot = Slot.MAIN;
	/** Kept separately, so the hue is not lost when a color gets black or gray. */
	private static float hue, saturation, brightness;
	private static Field hexField;
	private static boolean syncing;

	private ColorPage() {}

	static void build(CrosshairScreen s, float x, float y, float w, float h) {
		h = Math.min(h, 480);
		readHsv();
		float gap = 30, left = Math.min(w * 0.42f, h * 1.75f), rx = x + left + gap, rw = Math.min(w - left - gap, 640);
		s.add(new Square(s, x, y, left, h));

		float space = (h - 34 - 38 * 2 - 38 - 58) / 4, cy = y;
		s.add(new Segments(s, rx, cy, Math.min(rw, 300), 34, "Which color", SLOTS, 13, 16, PILL, () -> slot.ordinal(), i -> {
			slot = Slot.values()[i];
			s.refresh();
		}).well());
		float ny = cy + 17;
		if (rw > 480) s.add(new Drawing(s, rx + 300, cy, rw - 300, 34, c -> c.right(Canvas.fit(slot.note, 12, false, rw - 320), rx + rw, ny, 12, false, GlassScreen.MUTED)));
		cy += 34 + space;
		s.add(new Slider(s, rx, cy, rw, 38, "Hue", 0, 360, () -> Math.round(hue * 360), v -> v + "°", v -> {
			hue = Math.min(v / 360f, 0.9999f);
			if (saturation == 0) saturation = 1;
			if (brightness == 0) brightness = 1;
			writeHsv();
		}).track((c, tx, ty, tw, th) -> c.baked(s.baked("hue"), "", tx, ty, tw, th, r -> {
			for (int i = 0; i < r.w; i++) column(r, i, java.awt.Color.HSBtoRGB(i / (float) r.w, 0.85f, 1));
			Baked.round(r, r.h / 2f, 1);
		})));
		cy += 38 + space;
		s.add(new Slider(s, rx, cy, rw, 38, "Opacity", 0, 100, () -> Math.round((get() >>> 24) * 100 / 255f), v -> v + "%", v -> set(Math.round(v * 2.55f) << 24 | get() & 0xFFFFFF))
			.track((c, tx, ty, tw, th) -> c.baked(s.baked("opacity"), get() & 0xFFFFFF, tx, ty, tw, th, r -> {
				int check = Math.max(1, r.h / 2);
				for (int j = 0; j < r.h; j++) {
					for (int i = 0; i < r.w; i++) {
						int below = (i / check + j / check) % 2 == 0 ? 0xFFB0B0B0 : 0xFF707070;
						r.px[j * r.w + i] = Raster.over(below, 255 * i / r.w << 24 | get() & 0xFFFFFF);
					}
				}
				Baked.round(r, r.h / 2f, 1);
			})));
		cy += 38 + space;

		float hy = cy;
		s.add(new Drawing(s, rx, hy, 38, 38, c -> c.round(swatch(get() | 0xFF000000), rx, hy, 38, 38, 13)));
		hexField = s.add(new Field(s, rx + 48, hy + 2, 128, 34, "", "Hex color", "#FF8800", hex(get()), text -> {
			if (syncing) return;
			Integer rgb = parseHex(text);
			if (rgb != null) {
				set((get() & 0xFF000000) | rgb);
				readHsv();
			}
		}).tip("Type a color, like #FF8800"));
		float ox = rx + 190, ow = rw - 190;
		switch (slot) {
			case MAIN -> s.add(Pill.text(s, ox, hy + 2, Math.min(ow, 200), 34, Pill.Kind.SOFT, "refresh-cw", "Swap main and edge", () -> {
				CmConfig c = CmConfig.get();
				int main = c.color;
				c.color = c.outlineColor;
				c.outlineColor = main;
				CrosshairScreen.edited();
				s.refresh();
			}));
			case EDGE -> s.add(new Slider(s, ox, hy, ow, 38, "Outline", 0, 3, () -> CmConfig.get().outline, v -> v == 0 ? "Off" : String.valueOf(v), v -> {
				CmConfig.get().outline = v;
				CrosshairScreen.edited();
			}));
			case AIM -> s.add(new Toggle(s, ox, hy - 1, ow, 40, "", "Use the aim color", "", () -> CmConfig.get().targetColorEnabled, v -> {
				CmConfig.get().targetColorEnabled = v;
				CmConfig.changed();
			}));
			case HIT -> s.add(new Toggle(s, ox, hy - 1, ow, 40, "", "Show a hit marker", "", () -> CmConfig.get().hitMarker, v -> {
				CmConfig.get().hitMarker = v;
				CmConfig.changed();
			}));
		}
		cy += 38 + space;
		float sg = 7, sw = (rw - sg * 7) / 8, sh = 25;
		for (int i = 0; i < SWATCHES.length; i++) s.add(new Swatch(s, rx + i % 8 * (sw + sg), cy + i / 8 * (sh + sg), sw, sh, SWATCHES[i]));
	}

	private static void column(Raster r, int x, int argb) {
		for (int y = 0; y < r.h; y++) r.px[y * r.w + x] = argb;
	}

	/** A glossy piece of one color. */
	static Style swatch(int argb) {
		return new Style(Canvas.mix(argb, 0xFFFFFFFF, 0.1f), Canvas.mix(argb, 0xFF000000, 0.14f), 0x8CFFFFFF, 0x2EFFFFFF, 1, 0x3DFFFFFF, 0, 0, 0);
	}

	static int get() {
		CmConfig c = CmConfig.get();
		return switch (slot) {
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
		if (hexField != null) hexField.set(hex(get()));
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

	private static float unit(float v) {
		return Math.max(0, Math.min(1, v));
	}

	/** Saturation from left to right, brightness from bottom to top. */
	private static final class Square extends Glass {
		private static final float CORNER = 16;

		Square(GlassScreen s, float x, float y, float w, float h) {
			super(s, x, y, w, h, "Shade");
		}

		@Override
		protected boolean silent() {
			return true;
		}

		@Override
		protected void press(float px, float py) {
			drag(px, py);
		}

		@Override
		protected void drag(float px, float py) {
			saturation = unit((px - x) / w);
			brightness = 1 - unit((py - y) / h);
			writeHsv();
		}

		@Override
		protected boolean nudge(int direction) {
			saturation = unit(saturation + direction * 0.04f);
			writeHsv();
			return true;
		}

		@Override
		protected void draw(Canvas c) {
			float r = screen.pixels(CORNER);
			c.baked(screen.baked("shade"), hue, x, y, w, h, out -> {
				int full = java.awt.Color.HSBtoRGB(hue, 1, 1), fr = full >> 16 & 255, fg = full >> 8 & 255, fb = full & 255;
				for (int j = 0; j < out.h; j++) {
					float v = 1 - j / (float) (out.h - 1);
					for (int i = 0; i < out.w; i++) {
						float q = i / (float) (out.w - 1);
						out.px[j * out.w + i] = 0xFF000000 | Raster.clamp((255 + (fr - 255) * q) * v) << 16 | Raster.clamp((255 + (fg - 255) * q) * v) << 8 | Raster.clamp((255 + (fb - 255) * q) * v);
					}
				}
				Baked.round(out, r, 1);
			});
			float d = 20, kx = x + w * saturation, ky = y + h * (1 - brightness);
			kx = Math.max(x + 6, Math.min(x + w - 6, kx));
			ky = Math.max(y + 6, Math.min(y + h - 6, ky));
			c.round(Style.KNOB, kx - d / 2, ky - d / 2, d, d, d / 2);
			float in = d - 6;
			c.round(Style.flat(get() | 0xFF000000), kx - in / 2, ky - in / 2, in, in, in / 2);
		}
	}

	private static final class Swatch extends Glass {
		private final int rgb;

		Swatch(GlassScreen s, float x, float y, float w, float h, int rgb) {
			super(s, x, y, w, h, hex(rgb));
			this.rgb = rgb;
		}

		@Override
		protected void activate() {
			set((get() & 0xFF000000) | rgb);
			readHsv();
			syncHex();
		}

		@Override
		protected void draw(Canvas c) {
			c.round(swatch(rgb | 0xFF000000), x, y, w, h, 9);
			if ((get() & 0xFFFFFF) == rgb) c.round(Style.FRAME, x, y, w, h, 9);
			else {
				c.alpha(Math.max(hot, keyboard() ? 1 : 0));
				c.round(Style.FRAME_HOT, x, y, w, h, 9);
				c.alpha(1);
			}
		}
	}
}

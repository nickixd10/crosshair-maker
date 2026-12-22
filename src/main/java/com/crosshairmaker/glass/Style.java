package com.crosshairmaker.glass;

/**
 * How a rounded shape looks: a fill from top to bottom, a rim that catches the light, a gloss on
 * the upper half and a glow or shadow around it. Sizes are in units of the screen layout.
 */
public record Style(int top, int bottom, int rimTop, int rimBottom, float rim, int gloss, int glow, float glowSize, float glowDown) {
	/** A quiet button on glass. */
	public static final Style SOFT = new Style(0x1AFFFFFF, 0x0DFFFFFF, 0x40FFFFFF, 0x12FFFFFF, 1, 0x0CFFFFFF, 0, 0, 0);
	public static final Style SOFT_HOT = new Style(0x33FFFFFF, 0x1FFFFFFF, 0x73FFFFFF, 0x26FFFFFF, 1, 0x18FFFFFF, 0, 0, 0);
	/** Light over something that is glass already. */
	public static final Style HOVER = new Style(0x24FFFFFF, 0x14FFFFFF, 0x33FFFFFF, 0x10FFFFFF, 1, 0, 0, 0, 0);
	/** The open tab, the chosen group. */
	public static final Style ON = new Style(0xFFFBF8FF, 0xFFDCCBFF, 0xFFFFFFFF, 0xFFCDB4FF, 1, 0x40FFFFFF, 0x70B08CFF, 9, 2);
	/** The most important button. */
	public static final Style PRIMARY = new Style(0xF5C3A6FF, 0xF58A5CF6, 0xD9FFFFFF, 0x59E0CCFF, 1.1f, 0x4DFFFFFF, 0x66A578FF, 11, 3);
	public static final Style PRIMARY_HOT = new Style(0xFFD6C0FF, 0xFF9D74FF, 0xF2FFFFFF, 0x80E9DCFF, 1.1f, 0x59FFFFFF, 0x99B48CFF, 14, 3);
	/** Something sunken: slider tracks, switches that are off. */
	public static final Style WELL = new Style(0x73100824, 0x4D170C33, 0x59080414, 0x2EFFFFFF, 1, 0, 0, 0, 0);
	/** Tiles in the panel. */
	public static final Style TILE = new Style(0x17FFFFFF, 0x0AFFFFFF, 0x30FFFFFF, 0x0DFFFFFF, 1, 0x08FFFFFF, 0, 0, 0);
	public static final Style TILE_ON = new Style(0x61B48CFF, 0x40905CFF, 0xBFF0E6FF, 0x40D0B8FF, 1.2f, 0x1FFFFFFF, 0x40A070FF, 10, 2);
	/** The frame of the chosen card. */
	public static final Style FRAME = new Style(0, 0, 0xFFFFFFFF, 0xFFC4A2FF, 2.4f, 0, 0x8CA97BFF, 13, 1);
	public static final Style FRAME_HOT = new Style(0x14FFFFFF, 0x00FFFFFF, 0xB3FFFFFF, 0x4DFFFFFF, 1.3f, 0, 0, 0, 0);
	/** Small round buttons on pictures, tooltips. */
	public static final Style INK = new Style(0xA61C1036, 0xB3150B2B, 0x66FFFFFF, 0x1FFFFFFF, 1, 0x14FFFFFF, 0x40080414, 6, 2);
	public static final Style INK_HOT = new Style(0xD98A5CF6, 0xD9703FE0, 0xB3FFFFFF, 0x40FFFFFF, 1, 0x33FFFFFF, 0x40080414, 6, 2);
	public static final Style TIP = new Style(0xF02A1B4B, 0xF01D1138, 0x73FFFFFF, 0x26FFFFFF, 1, 0x0FFFFFFF, 0x80080414, 12, 4);
	/** The button of a switch, the handle of a slider. */
	public static final Style KNOB = new Style(0xFFFFFFFF, 0xFFE4D8FF, 0xFFFFFFFF, 0xFFCBB6FF, 0.8f, 0x66FFFFFF, 0x73080414, 5, 1.5f);
	public static final Style LIT = new Style(0xFFC9ADFF, 0xFF8F62FF, 0x99FFFFFF, 0x33FFFFFF, 0.8f, 0x33FFFFFF, 0x59A070FF, 6, 0);
	public static final Style SCROLL = new Style(0x59FFFFFF, 0x40FFFFFF, 0x40FFFFFF, 0x26FFFFFF, 0.6f, 0, 0, 0, 0);

	/** A shape in one color, without any gloss. */
	public static Style flat(int argb) {
		return new Style(argb, argb, argb, argb, 0, 0, 0, 0, 0);
	}

	/** Room for the glow around the shape, in units. */
	float margin() {
		return glow == 0 ? 1 : glowSize + glowDown + 1;
	}

	/** Distance to the edge of a rounded box (negative inside). x and y are relative to its center. */
	static float distance(float x, float y, float halfW, float halfH, float r) {
		float qx = Math.abs(x) - halfW + r, qy = Math.abs(y) - halfH + r;
		float ox = Math.max(qx, 0), oy = Math.max(qy, 0);
		return Math.min(Math.max(qx, qy), 0) + (float) Math.sqrt(ox * ox + oy * oy) - r;
	}

	private static float part(int argb, int shift) {
		return argb >>> shift & 255;
	}

	private static int blend(int a, int b, float t) {
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) out |= Raster.clamp(part(a, shift) + (part(b, shift) - part(a, shift)) * t + 0.5f) << shift;
		return out;
	}

	private static int fade(int argb, float t) {
		return Raster.clamp((argb >>> 24) * Math.max(0, Math.min(1, t)) + 0.5f) << 24 | argb & 0xFFFFFF;
	}

	/** Draws the shape with room for the glow; w, h and r are pixels, s is the number of pixels per unit. */
	Raster draw(int w, int h, float r, float s) {
		int m = (int) Math.ceil(margin() * s);
		Raster out = new Raster(w + m * 2, h + m * 2);
		r = Math.min(r, Math.min(w, h) / 2f);
		float hw = w / 2f, hh = h / 2f, rimPx = rim * s, glowPx = Math.max(1, glowSize * s), down = glowDown * s;
		for (int y = 0; y < out.h; y++) {
			float cy = y + 0.5f - m - hh;
			float t = Math.max(0, Math.min(1, (cy + hh) / h));
			int fill = blend(top, bottom, t);
			for (int x = 0; x < out.w; x++) {
				float cx = x + 0.5f - m - hw, d = distance(cx, cy, hw, hh, r);
				int c = 0;
				if (glow != 0) {
					float g = 1 - (distance(cx, cy - down, hw, hh, r) + glowPx * 0.25f) / (glowPx * 1.25f);
					// only outside: the fill may be see-through
					if (g > 0) c = fade(glow, Math.min(1, g) * Math.min(1, g) * Math.max(0, Math.min(1, d + 0.5f)));
				}
				float inside = Math.max(0, Math.min(1, 0.5f - d));
				if (inside > 0) {
					int f = fill;
					if (gloss != 0) {
						float shine = Math.max(0, Math.min(1, (0.52f - t) / 0.5f)) * Math.max(0, Math.min(1, -d / (rimPx + 0.8f * s)));
						f = Raster.over(f, fade(gloss, shine));
					}
					if (rim > 0) {
						float edge = Math.max(0, Math.min(1, d + rimPx + 0.5f));
						// the light comes from the top left and leaves at the bottom right
						float corner = Math.max(0, Math.min(1, 0.5f + 0.5f * (cx / hw * 0.35f + t * 2 - 1)));
						f = Raster.over(f, fade(blend(rimTop, rimBottom, corner), edge));
					}
					c = Raster.over(c, fade(f, inside));
				}
				out.px[y * out.w + x] = c;
			}
		}
		return out;
	}
}

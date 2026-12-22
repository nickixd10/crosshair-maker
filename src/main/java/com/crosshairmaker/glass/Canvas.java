package com.crosshairmaker.glass;

import com.crosshairmaker.render.Painter;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;

/**
 * Draws the parts of the screens. Positions are in units of the layout (see {@link GlassScreen});
 * everything ends up on whole screen pixels, so it stays sharp with every GUI scale.
 */
public final class Canvas {
	private final Painter p;
	private final Sheet sheet;
	/** Pixels per unit. */
	public final float s;
	private float alpha = 1, all = 1;
	private int left, top, right = Integer.MAX_VALUE, bottom = Integer.MAX_VALUE;

	Canvas(Painter p, Sheet sheet, float s) {
		this.p = p;
		this.sheet = sheet;
		this.s = s;
	}

	public int px(float units) {
		return Math.round(units * s);
	}

	/** Everything after this is drawn with this opacity. */
	public void alpha(float a) {
		alpha = Math.max(0, Math.min(1, a));
	}

	public void clip(float x, float y, float w, float h) {
		left = px(x);
		top = px(y);
		right = px(x + w);
		bottom = px(y + h);
	}

	public void unclip() {
		left = top = 0;
		right = bottom = Integer.MAX_VALUE;
	}

	/** For the whole canvas, on top of {@link #alpha}. */
	void fade(float a) {
		all = a;
	}

	private int faded(int argb) {
		return Math.round((argb >>> 24) * alpha * all) << 24 | argb & 0xFFFFFF;
	}

	/** A part of a texture; the size on the screen may only differ from it to stretch plain areas. */
	private void quad(Texture t, int x, int y, int w, int h, int u, int v, int uw, int vh, int argb) {
		if (w <= 0 || h <= 0 || argb >>> 24 == 0) return;
		int x0 = Math.max(x, left), y0 = Math.max(y, top), x1 = Math.min(x + w, right), y1 = Math.min(y + h, bottom);
		if (x0 >= x1 || y0 >= y1) return;
		if (w == uw) {
			u += x0 - x;
			uw = x1 - x0;
		}
		if (h == vh) {
			v += y0 - y;
			vh = y1 - y0;
		}
		p.image(t.id(), x0, y0, x1 - x0, y1 - y0, u, v, uw, vh, t.w, t.h, argb);
	}

	/** A plain rectangle in pixels. */
	public void fillPx(int x0, int y0, int x1, int y1, int argb) {
		x0 = Math.max(x0, left);
		y0 = Math.max(y0, top);
		x1 = Math.min(x1, right);
		y1 = Math.min(y1, bottom);
		int c = faded(argb);
		if (x0 < x1 && y0 < y1 && c >>> 24 != 0) p.fill(x0, y0, x1, y1, c);
	}

	public void fill(float x, float y, float w, float h, int argb) {
		fillPx(px(x), px(y), px(x + w), px(y + h), argb);
	}

	/** A whole texture, one pixel to one pixel. */
	public void texture(Texture t, float x, float y) {
		quad(t, px(x), px(y), t.w, t.h, 0, 0, t.w, t.h, faded(0xFFFFFFFF));
	}

	/** A part of a texture that is as big as the screen, at its own place. In pixels. */
	void part(Texture t, int x, int y, int w, int h, float a) {
		quad(t, x, y, w, h, x, y, w, h, Math.round(255 * a * all) << 24 | 0xFFFFFF);
	}

	/** A card of the gallery. Returns false as long as it is not ready. */
	public boolean card(Gallery g, String name, float x, float y, float w, float h, float r, boolean caption) {
		return card(g, name, x, y, w, h, r, caption, "", null);
	}

	/** Same, with something drawn on it; see {@link Gallery#card}. */
	public boolean card(Gallery g, String name, float x, float y, float w, float h, float r, boolean caption, String extra, Supplier<Consumer<Raster>> drawer) {
		Gallery.Card card = g.card(name, px(w), px(h), Math.round(r * s), caption, extra, drawer);
		if (card == null) return false;
		float a = alpha, t = Math.min(1, (System.nanoTime() - card.since) / 180e6f);
		// what stood here until now, so nothing blinks while the picture appears
		if (t < 1) round(Style.TILE, x, y, w, h, r);
		alpha(a * t);
		texture(card.texture, x, y);
		alpha(a);
		return true;
	}

	/** Something that changes often, painted once per key. The painter gets the size in pixels. */
	public void baked(Baked b, Object key, float x, float y, float w, float h, Consumer<Raster> painter) {
		texture(b.get(key, px(x + w) - px(x), px(y + h) - px(y), painter), x, y);
	}

	/** For code that draws rectangles with a {@link Painter}: in screen pixels, with the clip and opacity of this canvas. */
	public Painter pixels() {
		return new Painter() {
			@Override
			public void fill(int x1, int y1, int x2, int y2, int argb) {
				fillPx(x1, y1, x2, y2, argb);
			}

			@Override
			public void text(String text, int x, int y, int argb, boolean shadow) {
				p.text(text, x, y, faded(argb), shadow);
			}

			@Override
			public int textWidth(String text) {
				return p.textWidth(text);
			}

			@Override
			public void image(Identifier texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int tw, int th, int argb) {
				p.image(texture, x, y, w, h, u, v, uw, vh, tw, th, faded(argb));
			}

			@Override
			public void clip(int x1, int y1, int x2, int y2) {
				left = x1;
				top = y1;
				right = x2;
				bottom = y2;
			}

			@Override
			public void unclip() {
				Canvas.this.unclip();
			}

			@Override
			public void pushScale(float scale) {
				p.pushScale(scale);
			}

			@Override
			public void pop() {
				p.pop();
			}
		};
	}

	// ------------------------------------------------------------------ shapes

	private record Shape(Style style, int w, int h, int r) {}

	/** A rounded shape. Its sides are drawn once and the middle is stretched, so any width is cheap. */
	public void round(Style style, float x, float y, float w, float h, float r) {
		int x0 = px(x), y0 = px(y), wide = px(x + w) - x0, high = px(y + h) - y0;
		if (wide < 1 || high < 1) return;
		int radius = Math.min(Math.round(r * s), Math.min(wide, high) / 2), cap = radius + 2, base = Math.min(wide, cap * 2 + 1);
		int margin = (int) Math.ceil(style.margin() * s);
		Sheet.Region a = sheet.get(new Shape(style, base, high, radius), () -> style.draw(base, high, radius, s));
		if (a == null) return;
		Texture t = Sheet.texture(a);
		int white = faded(0xFFFFFFFF);
		if (base == wide) {
			quad(t, x0 - margin, y0 - margin, a.w(), a.h(), a.u(), a.v(), a.w(), a.h(), white);
			return;
		}
		int side = margin + cap;
		quad(t, x0 - margin, y0 - margin, side, a.h(), a.u(), a.v(), side, a.h(), white);
		quad(t, x0 + cap, y0 - margin, wide - cap * 2, a.h(), a.u() + side, a.v(), 1, a.h(), white);
		quad(t, x0 + wide - cap, y0 - margin, side, a.h(), a.u() + a.w() - side, a.v(), side, a.h(), white);
	}

	/** Two looks on top of each other: t = 0 the first, t = 1 the second. */
	public void round(Style from, Style to, float t, float x, float y, float w, float h, float r) {
		float a = alpha;
		if (t < 0.99f) round(from, x, y, w, h, r);
		if (t > 0.01f) {
			alpha(a * t);
			round(to, x, y, w, h, r);
			alpha(a);
		}
	}

	// ------------------------------------------------------------------ text and icons

	private record Line(String text, int size, boolean bold, boolean shadow) {}

	private record IconKey(String name, int size) {}

	public static float width(String text, float size, boolean bold) {
		return Type.knows(text) ? Type.width(text, bold) * size : minecraftWidth(text) * size / 8.5f;
	}

	private static int minecraftWidth(String text) {
		return net.minecraft.client.Minecraft.getInstance().font.width(text);
	}

	/** The text, or its beginning and three dots if there is not enough room. */
	public static String fit(String text, float size, boolean bold, float room) {
		if (width(text, size, bold) <= room) return text;
		int n = text.length();
		while (n > 0 && width(text.substring(0, n).stripTrailing() + "…", size, bold) > room) n--;
		return n == 0 ? "" : text.substring(0, n).stripTrailing() + "…";
	}

	/** Text from x to the right; capital letters are centered on the line y. */
	public void text(String text, float x, float y, float size, boolean bold, int argb) {
		text(text, x, y, size, bold, argb, false);
	}

	public void center(String text, float x, float y, float size, boolean bold, int argb) {
		text(text, x - width(text, size, bold) / 2, y, size, bold, argb, false);
	}

	public void right(String text, float x, float y, float size, boolean bold, int argb) {
		text(text, x - width(text, size, bold), y, size, bold, argb, false);
	}

	/** Same as {@link #text}; the shadow keeps white letters readable on pictures. */
	public void text(String text, float x, float y, float size, boolean bold, int argb, boolean shadow) {
		if (text.isBlank()) return;
		float sizePx = size * s;
		if (!Type.knows(text)) {
			float k = sizePx / 8.5f;
			p.pushScale(k);
			p.text(text, Math.round(px(x) / k), Math.round(px(y) / k - 3.5f), faded(argb), shadow);
			p.pop();
			return;
		}
		int quarter = Math.max(24, Math.round(sizePx * 4)), pad = shadow ? (int) Math.ceil(sizePx * 0.22f) + 1 : 1;
		float real = quarter / 4f;
		Sheet.Region r = sheet.get(new Line(text, quarter, bold, shadow), () -> {
			Raster line = Type.line(text, real, bold, pad);
			return shadow ? withShadow(line, Math.max(1, Math.round(real * 0.07f))) : line;
		});
		if (r == null) return;
		int base = px(y) + Math.round(real * Type.CAPITAL / 2);
		quad(Sheet.texture(r), px(x) - pad, base - Type.baseline(real, pad), r.w(), r.h(), r.u(), r.v(), r.w(), r.h(), faded(argb));
	}

	private static Raster withShadow(Raster line, int radius) {
		// the blur works on colors: use the coverage as a gray picture
		Raster gray = new Raster(line.w, line.h);
		for (int i = 0; i < gray.px.length; i++) gray.px[i] = 0xFF000000 | (line.px[i] >>> 24) * 0x10101;
		gray = gray.blurred(radius);
		Raster out = new Raster(line.w, line.h);
		for (int i = 0; i < out.px.length; i++) {
			int below = i - line.w * radius / 2 / line.w * line.w;
			int dark = Raster.clamp((below < 0 ? 0 : gray.px[below] & 255) * 0.75f);
			out.px[i] = Raster.over(dark << 24 | 0x0C0618, line.px[i]);
		}
		return out;
	}

	/** An icon with its center at (x, y). */
	public void icon(String name, float x, float y, float size, int argb) {
		int n = Math.max(4, Math.round(size * s));
		Sheet.Region r = sheet.get(new IconKey(name, n), () -> Type.icon(name, n));
		if (r == null) return;
		quad(Sheet.texture(r), Math.round(x * s - n / 2f), Math.round(y * s - n / 2f), n, n, r.u(), r.v(), n, n, faded(argb));
	}

	/** Mixes two colors. */
	public static int mix(int a, int b, float t) {
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int from = a >>> shift & 255, to = b >>> shift & 255;
			out |= Math.round(from + (to - from) * Math.max(0, Math.min(1, t))) << shift;
		}
		return out;
	}
}

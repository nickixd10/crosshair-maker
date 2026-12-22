package com.crosshairmaker.glass;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The picture behind everything: a photo that fades into a soft version of itself, with sheets of
 * frosted glass on top. The glass really blurs what is behind it, bends it at the edges and
 * catches light on the rim. This is too much work for every frame, so it is done once, on another
 * thread, and shown as one texture.
 */
final class Scene {
	private Scene() {}

	/** A sheet of glass, in units. frost is the strength of the blur. */
	record Plate(float x, float y, float w, float h, float r, int tint, float frost) {}

	/**
	 * @param photo  name of the picture, see {@link Gallery}
	 * @param heroX  center of the sharp picture, as a part of the width
	 * @param heroH  height of the part of the screen that shows the sharp picture, in units
	 * @param wide   the sharp picture fills the whole width (a landscape), instead of standing at heroX
	 */
	record Setup(String photo, int w, int h, float s, float heroX, float heroH, boolean wide, List<Plate> plates) {}

	private static float smooth(float t) {
		t = Math.max(0, Math.min(1, t));
		return t * t * (3 - 2 * t);
	}

	static Raster paint(Setup o, Raster photo) {
		int w = o.w(), h = o.h();
		Raster base = background(o, photo);
		Raster small = base.shrunk(4);
		Map<Float, Raster> frosted = new HashMap<>();
		Raster out = new Raster(w, h, base.px);
		for (Plate p : o.plates()) {
			Raster behind = frosted.computeIfAbsent(p.frost(), f -> small.blurred(Math.max(1, Math.round(f * o.s() / 4))));
			plate(out, behind, p, o.s());
		}
		return out;
	}

	private static Raster background(Setup o, Raster photo) {
		int w = o.w(), h = o.h();
		Raster soft = photo.shrunk(8).blurred(5);
		float k = Math.max(w / (soft.w - 8f), h / (soft.h - 8f)), offX = (soft.w - w / k) / 2, offY = (soft.h - h / k) / 2;
		int nh = Math.round((o.heroH() + 40) * o.s() * (o.wide() ? 1 : 1.12f)), nw = o.wide() ? w : nh * photo.w / photo.h;
		int nx = Math.round(w * (o.wide() ? 0.5f : o.heroX()) - nw / 2f), ny = o.wide() ? 0 : Math.round((o.heroH() / 2 + 12) * o.s() - nh / 2f);
		Raster near = o.wide() ? photo.cover(nw, nh, 0.42f) : photo.scaled(0, 0, photo.w, photo.h, nw, nh);
		Raster out = new Raster(w, h);
		IntStream.range(0, h).parallel().forEach(y -> {
			float[] rgb = new float[3];
			float rows = smooth((ny + nh - y) / (nh * 0.24f)) * (ny > 0 ? smooth((y - ny) / (nh * 0.1f)) : 1);
			float upper = 1 - smooth((y - o.heroH() * o.s() * 0.7f) / (o.heroH() * o.s() * 0.6f)), bar = 0.8f + 0.2f * smooth(y / (70 * o.s()));
			for (int x = 0; x < w; x++) {
				soft.sample(offX + x / k, offY + y / k, rgb);
				float r = rgb[0] * 0.66f + 5, g = rgb[1] * 0.6f + 1, b = rgb[2] * 0.7f + 14;
				int ix = x - nx, iy = y - ny;
				if (ix >= 0 && ix < nw && iy >= 0 && iy < nh) {
					float m = o.wide() ? rows : rows * smooth(ix / (nw * 0.36f)) * smooth((nw - ix) / (nw * 0.32f));
					int c = near.px[iy * nw + ix];
					r += ((c >> 16 & 255) - r) * m;
					g += ((c >> 8 & 255) - g) * m;
					b += ((c & 255) - b) * m;
				}
				// a hint of purple everywhere, and a calm dark side for the title
				float light = (r * 0.3f + g * 0.55f + b * 0.15f) / 255, tint = 0.17f;
				r += (90 * light + 60 * light * light + 12 - r) * tint;
				g += (50 * light + 70 * light * light + 4 - g) * tint;
				b += (190 * light + 40 * light * light + 30 - b) * tint;
				float shade = bar * (1 - (o.wide() ? 0.62f : 0.5f) * upper * (1 - smooth(x / (w * 0.56f))));
				// the dark parts are a deep purple, not black
				float dark = o.wide() ? 1 - shade : 0;
				out.px[y * w + x] = pack(r * shade + 38 * dark, g * shade + 16 * dark, b * shade + 74 * dark, x, y);
			}
		});
		return out;
	}

	/** Rounds with a bit of noise, so that soft gradients do not show steps. */
	private static int pack(float r, float g, float b, int x, int y) {
		int n = x * 0x1F1F1F1F ^ y * 0x35A7BD1F;
		n = (n ^ n >>> 15) * 0x2C1B3C6D;
		float noise = (n >>> 24) / 255f * 1.3f - 0.15f;
		return 0xFF000000 | Raster.clamp(r + noise) << 16 | Raster.clamp(g + noise) << 8 | Raster.clamp(b + noise);
	}

	private static void plate(Raster out, Raster behind, Plate p, float s) {
		int x0 = Math.round(p.x() * s), y0 = Math.round(p.y() * s), pw = Math.round((p.x() + p.w()) * s) - x0, ph = Math.round((p.y() + p.h()) * s) - y0;
		float hw = pw / 2f, hh = ph / 2f, cx = x0 + hw, cy = y0 + hh, r = Math.min(p.r() * s, Math.min(hw, hh));
		boolean big = p.h() > 100;
		float shadow = (big ? 34 : 14) * s, down = (big ? 10 : 4) * s, dark = big ? 0.42f : 0.3f;
		float lens = Math.min((big ? 20 : 12) * s, Math.min(hw, hh) * 0.9f), rim = Math.max(1, 1.15f * s);
		float ta = (p.tint() >>> 24) / 255f, tr = p.tint() >> 16 & 255, tg = p.tint() >> 8 & 255, tb = p.tint() & 255;
		int top = Math.max(0, (int) (y0 - shadow)), bottom = Math.min(out.h, (int) (y0 + ph + shadow + down) + 1);
		int left = Math.max(0, (int) (x0 - shadow)), right = Math.min(out.w, (int) (x0 + pw + shadow) + 1);
		IntStream.range(top, bottom).parallel().forEach(y -> {
			float[] rgb = new float[3];
			float py = y + 0.5f - cy, v = (py + hh) / ph;
			for (int x = left; x < right; x++) {
				float px = x + 0.5f - cx, d = Style.distance(px, py, hw, hh, r);
				int i = y * out.w + x, c = out.px[i];
				float cr = c >> 16 & 255, cg = c >> 8 & 255, cb = c & 255, in = Math.max(0, Math.min(1, 0.5f - d));
				if (in < 1) {
					float sd = Math.max(0, 1 - Math.max(0, Style.distance(px, py - down, hw, hh, r)) / shadow), q = 1 - dark * sd * sd;
					cr *= q;
					cg *= q;
					cb *= q;
					if (in <= 0) {
						if (sd > 0) out.px[i] = pack(cr, cg, cb, x, y);
						continue;
					}
				}
				// the direction to the nearest edge
				float qx = Math.abs(px) - hw + r, qy = Math.abs(py) - hh + r, nx, ny;
				if (qx > 0 && qy > 0) {
					float l = (float) Math.sqrt(qx * qx + qy * qy) + 1e-4f;
					nx = qx / l;
					ny = qy / l;
				} else {
					nx = qx > qy ? 1 : 0;
					ny = 1 - nx;
				}
				if (px < 0) nx = -nx;
				if (py < 0) ny = -ny;
				float e = Math.max(0, 1 + d / lens), bend = e * e * lens * 1.7f;
				behind.sample((x + 0.5f + nx * bend) / 4, (y + 0.5f + ny * bend) / 4, rgb);
				float gray = rgb[0] * 0.3f + rgb[1] * 0.55f + rgb[2] * 0.15f;
				float gr = gray + (rgb[0] - gray) * 1.22f + 9, gg = gray + (rgb[1] - gray) * 1.22f + 7, gb = gray + (rgb[2] - gray) * 1.22f + 14;
				// white text has to stay readable on snow as well
				float calm = 1 - 0.45f * gray / 255;
				gr = gr * calm + (tr - gr * calm) * ta;
				gg = gg * calm + (tg - gg * calm) * ta;
				gb = gb * calm + (tb - gb * calm) * ta;
				// light: from above, a soft streak across, and glowing edges
				float up = Math.max(0, 1 - v * (big ? 2.6f : 1.5f));
				float white = up * up * (big ? 0.085f : 0.15f) + e * e * e * 0.09f;
				if (big) {
					float streak = Math.abs((px * 0.55f + py) / (hw * 0.55f + hh) + 0.42f) / 0.2f;
					if (streak < 1) white += (1 - streak) * (1 - streak) * 0.05f;
				}
				float edge = Math.max(0, Math.min(1, d + rim + 0.5f));
				if (edge > 0) {
					float facing = 0.5f - 0.5f * (nx * 0.45f + ny * 0.89f);
					white += edge * (0.1f + 0.62f * facing * facing * facing + 0.2f * (1 - facing) * (1 - facing) * (1 - facing));
				}
				gr += (255 - gr) * white;
				gg += (250 - gg) * white;
				gb += (255 - gb) * white;
				out.px[i] = pack(cr + (gr - cr) * in, cg + (gg - cg) * in, cb + (gb - cb) * in, x, y);
			}
		});
	}
}

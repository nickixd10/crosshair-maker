package com.crosshairmaker.glass;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.stream.IntStream;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;

/** A picture in memory (0xAARRGGBB). Everything here is safe to use on another thread. */
public final class Raster {
	public final int w, h;
	public final int[] px;

	public Raster(int w, int h) {
		this(w, h, new int[w * h]);
	}

	public Raster(int w, int h, int[] px) {
		this.w = w;
		this.h = h;
		this.px = px;
	}

	/** Reads a .jpg or .png file. */
	public static Raster read(InputStream in) throws IOException {
		byte[] bytes = in.readAllBytes();
		ByteBuffer file = MemoryUtil.memAlloc(bytes.length);
		try {
			file.put(bytes).flip();
			int[] w = new int[1], h = new int[1], channels = new int[1];
			ByteBuffer data = STBImage.stbi_load_from_memory(file, w, h, channels, 4);
			if (data == null) throw new IOException("not a picture: " + STBImage.stbi_failure_reason());
			try {
				Raster r = new Raster(w[0], h[0]);
				for (int i = 0; i < r.px.length; i++) {
					int o = i * 4;
					r.px[i] = (data.get(o + 3) & 255) << 24 | (data.get(o) & 255) << 16 | (data.get(o + 1) & 255) << 8 | data.get(o + 2) & 255;
				}
				return r;
			} finally {
				STBImage.stbi_image_free(data);
			}
		} finally {
			MemoryUtil.memFree(file);
		}
	}

	// ------------------------------------------------------------------ scaling

	/** For every target pixel: the first source pixel and the weights of the ones after it. */
	private static float[][] weights(float from, float length, int n, int[] first) {
		float[][] all = new float[n][];
		float scale = length / n, support = Math.max(1, scale);
		for (int i = 0; i < n; i++) {
			float center = from + (i + 0.5f) * scale;
			int lo = (int) Math.floor(center - support), hi = (int) Math.ceil(center + support);
			float[] w = new float[hi - lo + 1];
			float sum = 0;
			for (int k = lo; k <= hi; k++) sum += w[k - lo] = Math.max(0, 1 - Math.abs(k + 0.5f - center) / support);
			for (int k = 0; k < w.length; k++) w[k] /= sum;
			first[i] = lo;
			all[i] = w;
		}
		return all;
	}

	/** Scales a part of the picture. The part may reach over the edges: the border pixels go on. */
	public Raster scaled(float sx, float sy, float sw, float sh, int tw, int th) {
		int[] fx = new int[tw], fy = new int[th];
		float[][] wx = weights(sx, sw, tw, fx), wy = weights(sy, sh, th, fy);
		int top = Math.max(0, Math.min(h - 1, fy[0])), bottom = Math.max(top, Math.min(h - 1, fy[th - 1] + wy[th - 1].length));
		float[] mid = new float[(bottom - top + 1) * tw * 3];
		for (int y = top; y <= bottom; y++) {
			for (int x = 0; x < tw; x++) {
				float r = 0, g = 0, b = 0;
				float[] ww = wx[x];
				for (int k = 0; k < ww.length; k++) {
					int c = px[y * w + Math.max(0, Math.min(w - 1, fx[x] + k))];
					r += (c >> 16 & 255) * ww[k];
					g += (c >> 8 & 255) * ww[k];
					b += (c & 255) * ww[k];
				}
				int o = ((y - top) * tw + x) * 3;
				mid[o] = r;
				mid[o + 1] = g;
				mid[o + 2] = b;
			}
		}
		Raster out = new Raster(tw, th);
		for (int y = 0; y < th; y++) {
			float[] ww = wy[y];
			for (int x = 0; x < tw; x++) {
				float r = 0.5f, g = 0.5f, b = 0.5f;
				for (int k = 0; k < ww.length; k++) {
					int o = ((Math.max(top, Math.min(bottom, fy[y] + k)) - top) * tw + x) * 3;
					r += mid[o] * ww[k];
					g += mid[o + 1] * ww[k];
					b += mid[o + 2] * ww[k];
				}
				out.px[y * tw + x] = 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
			}
		}
		return out;
	}

	/** Fills the target size and cuts off what is too much. focus: 0 keeps the top, 1 the bottom. */
	public Raster cover(int tw, int th, float focus) {
		float k = Math.min(w / (float) tw, h / (float) th);
		return scaled((w - tw * k) / 2, (h - th * k) * focus, tw * k, th * k, tw, th);
	}

	/** The average of blocks of n x n pixels. */
	public Raster shrunk(int n) {
		Raster out = new Raster((w + n - 1) / n, (h + n - 1) / n);
		IntStream.range(0, out.h).parallel().forEach(y -> {
			for (int x = 0; x < out.w; x++) {
				int r = 0, g = 0, b = 0, count = 0;
				for (int j = y * n; j < Math.min(h, y * n + n); j += 1) {
					for (int i = x * n; i < Math.min(w, x * n + n); i += 1) {
						int c = px[j * w + i];
						r += c >> 16 & 255;
						g += c >> 8 & 255;
						b += c & 255;
						count++;
					}
				}
				out.px[y * out.w + x] = 0xFF000000 | r / count << 16 | g / count << 8 | b / count;
			}
		});
		return out;
	}

	/** Three box blurs: close to a gaussian one. */
	public Raster blurred(int radius) {
		if (radius < 1) return this;
		int[] a = px.clone(), b = new int[px.length];
		for (int i = 0; i < 3; i++) {
			boxBlur(a, b, w, h, radius);
			boxBlur(b, a, h, w, radius);
		}
		return new Raster(w, h, a);
	}

	/** Blurs the rows and writes them as columns. */
	private static void boxBlur(int[] in, int[] out, int w, int h, int radius) {
		int n = radius * 2 + 1;
		for (int y = 0; y < h; y++) {
			int row = y * w, r = 0, g = 0, b = 0;
			for (int k = -radius; k <= radius; k++) {
				int c = in[row + Math.max(0, Math.min(w - 1, k))];
				r += c >> 16 & 255;
				g += c >> 8 & 255;
				b += c & 255;
			}
			for (int x = 0; x < w; x++) {
				out[x * h + y] = 0xFF000000 | (r + radius) / n << 16 | (g + radius) / n << 8 | (b + radius) / n;
				int add = in[row + Math.min(w - 1, x + radius + 1)], sub = in[row + Math.max(0, x - radius)];
				r += (add >> 16 & 255) - (sub >> 16 & 255);
				g += (add >> 8 & 255) - (sub >> 8 & 255);
				b += (add & 255) - (sub & 255);
			}
		}
	}

	/** The color between the pixels; x and y are positions in this picture. */
	public void sample(float x, float y, float[] rgb) {
		x = Math.max(0, Math.min(w - 1.001f, x - 0.5f));
		y = Math.max(0, Math.min(h - 1.001f, y - 0.5f));
		int ix = (int) x, iy = (int) y, jx = Math.min(w - 1, ix + 1), jy = Math.min(h - 1, iy + 1);
		float fx = x - ix, fy = y - iy;
		int a = px[iy * w + ix], b = px[iy * w + jx], c = px[jy * w + ix], d = px[jy * w + jx];
		float wa = (1 - fx) * (1 - fy), wb = fx * (1 - fy), wc = (1 - fx) * fy, wd = fx * fy;
		rgb[0] = (a >> 16 & 255) * wa + (b >> 16 & 255) * wb + (c >> 16 & 255) * wc + (d >> 16 & 255) * wd;
		rgb[1] = (a >> 8 & 255) * wa + (b >> 8 & 255) * wb + (c >> 8 & 255) * wc + (d >> 8 & 255) * wd;
		rgb[2] = (a & 255) * wa + (b & 255) * wb + (c & 255) * wc + (d & 255) * wd;
	}

	/** Turns all colors by an angle (in degrees). */
	public Raster hue(float degrees) {
		if (degrees == 0) return this;
		double a = Math.toRadians(degrees), c = Math.cos(a), s = Math.sin(a) * 0.57735, t = (1 - c) / 3;
		float d = (float) (c + t), p = (float) (t - s), q = (float) (t + s);
		Raster out = new Raster(w, h);
		for (int i = 0; i < px.length; i++) {
			int o = px[i], r = o >> 16 & 255, g = o >> 8 & 255, b = o & 255;
			out.px[i] = o & 0xFF000000 | clamp(r * d + g * p + b * q) << 16 | clamp(r * q + g * d + b * p) << 8 | clamp(r * p + g * q + b * d);
		}
		return out;
	}

	public static int clamp(float v) {
		return v <= 0 ? 0 : v >= 255 ? 255 : (int) v;
	}

	/** Puts one color (with alpha) over another one. */
	public static int over(int below, int above) {
		int a = above >>> 24;
		if (a == 0) return below;
		if (a == 255) return above;
		float t = a / 255f, u = (below >>> 24) / 255f * (1 - t), sum = t + u;
		int r = clamp(((above >> 16 & 255) * t + (below >> 16 & 255) * u) / sum + 0.5f);
		int g = clamp(((above >> 8 & 255) * t + (below >> 8 & 255) * u) / sum + 0.5f);
		int b = clamp(((above & 255) * t + (below & 255) * u) / sum + 0.5f);
		return clamp(sum * 255 + 0.5f) << 24 | r << 16 | g << 8 | b;
	}
}

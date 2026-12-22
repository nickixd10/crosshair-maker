package com.crosshairmaker.glass;

import java.util.function.Consumer;

/** One texture that is painted again when what it shows changes, e.g. the shades of a color. */
public final class Baked {
	private Texture texture;
	private Object key;

	Baked() {}

	Texture get(Object key, int w, int h, Consumer<Raster> painter) {
		boolean fits = texture != null && texture.w == w && texture.h == h;
		if (fits && key.equals(this.key)) return texture;
		Raster r = new Raster(w, h);
		painter.accept(r);
		if (!fits) {
			close();
			texture = new Texture(w, h);
		}
		texture.put(r, 0, 0);
		texture.upload();
		this.key = key;
		return texture;
	}

	void close() {
		if (texture != null) texture.close();
		texture = null;
		key = null;
	}

	/** Rounds the corners of a finished picture and adds a thin light rim. */
	public static void round(Raster out, float r, float rim) {
		float hw = out.w / 2f, hh = out.h / 2f;
		for (int y = 0; y < out.h; y++) {
			for (int x = 0; x < out.w; x++) {
				float d = Style.distance(x + 0.5f - hw, y + 0.5f - hh, hw, hh, r);
				if (d < -rim - 1) continue;
				int i = y * out.w + x, c = out.px[i];
				float in = Math.max(0, Math.min(1, 0.5f - d)), edge = Math.max(0, Math.min(1, d + rim + 0.5f));
				c = Raster.over(c, Math.round(edge * 70) << 24 | 0xFFFFFF);
				out.px[i] = Math.round((c >>> 24) * in) << 24 | c & 0xFFFFFF;
			}
		}
	}
}

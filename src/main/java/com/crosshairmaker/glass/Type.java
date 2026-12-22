package com.crosshairmaker.glass;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * The letters and icons of the screens, stored big in glyphs.bin and scaled down to exactly the
 * size that is needed. Written by tools/glyphs.py.
 * Letters: Figtree (SIL Open Font License). Icons: Lucide (ISC License).
 */
public final class Type {
	private static final String FILE = "/assets/crosshairmaker/glyphs.bin";
	/** Height of a capital letter, as a part of the font size. */
	static final float CAPITAL = 0.7f;

	private record Glyph(float advance, int left, int top, int w, int h, byte[] data) {}

	private static int em = 96;
	private static final Map<Character, Glyph>[] FONTS = maps();
	private static final Map<Integer, Float>[] KERNING = maps();
	private static final Map<String, Glyph> ICONS = new HashMap<>();

	static {
		try (InputStream file = Type.class.getResourceAsStream(FILE)) {
			if (file == null) throw new IOException("missing " + FILE);
			DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(file), 1 << 16));
			em = in.readInt();
			int fonts = in.readInt();
			for (int f = 0; f < fonts; f++) {
				for (int n = in.readInt(); n > 0; n--) {
					char c = in.readChar();
					float advance = in.readShort() / 64f;
					int left = in.readShort(), top = in.readShort(), w = in.readUnsignedShort(), h = in.readUnsignedShort();
					FONTS[f].put(c, new Glyph(advance, left, top, w, h, in.readNBytes(w * h)));
				}
				for (int n = in.readInt(); n > 0; n--) {
					int pair = in.readChar() << 16 | in.readChar();
					KERNING[f].put(pair, in.readShort() / 64f);
				}
			}
			for (int n = in.readInt(); n > 0; n--) {
				String name = in.readUTF();
				ICONS.put(name, new Glyph(em, 0, em, em, em, in.readNBytes(em * em)));
			}
		} catch (IOException e) {
			throw new IllegalStateException("Could not read the letters", e);
		}
	}

	private Type() {}

	@SuppressWarnings("unchecked")
	private static <K, V> Map<K, V>[] maps() {
		return new Map[]{new HashMap<K, V>(), new HashMap<K, V>()};
	}

	/** Are all letters known? If not, Minecraft's own font has to draw the text. */
	public static boolean knows(String text) {
		for (int i = 0; i < text.length(); i++) if (!FONTS[0].containsKey(text.charAt(i))) return false;
		return true;
	}

	/** Width for font size 1. */
	public static float width(String text, boolean bold) {
		int f = bold ? 1 : 0;
		float x = 0;
		for (int i = 0; i < text.length(); i++) {
			Glyph g = FONTS[f].get(text.charAt(i));
			if (g == null) continue;
			if (i > 0) x += KERNING[f].getOrDefault(text.charAt(i - 1) << 16 | text.charAt(i), 0f);
			x += g.advance();
		}
		return x / em;
	}

	/** White letters. The left end of the text is at x = pad, the line under the letters at {@link #baseline}. */
	static Raster line(String text, float size, boolean bold, int pad) {
		int f = bold ? 1 : 0, w = (int) Math.ceil(width(text, bold) * size) + 2 + pad * 2, h = (int) Math.ceil(size * 1.3f) + 1 + pad * 2;
		float[] cover = new float[w * h];
		float k = size / em, x = pad, base = baseline(size, pad);
		for (int i = 0; i < text.length(); i++) {
			Glyph g = FONTS[f].get(text.charAt(i));
			if (g == null) continue;
			if (i > 0) x += KERNING[f].getOrDefault(text.charAt(i - 1) << 16 | text.charAt(i), 0f) * k;
			stamp(cover, w, h, g, x + g.left() * k, base - g.top() * k, k);
			x += g.advance() * k;
		}
		return white(cover, w, h);
	}

	static int baseline(float size, int pad) {
		return pad + (int) Math.ceil(size * 0.98f);
	}

	static Raster icon(String name, int size) {
		Glyph g = ICONS.get(name);
		if (g == null) throw new IllegalArgumentException("No icon " + name);
		float[] cover = new float[size * size];
		stamp(cover, size, size, g, 0, 0, size / (float) em);
		return white(cover, size, size);
	}

	private static Raster white(float[] cover, int w, int h) {
		Raster out = new Raster(w, h);
		// a little stronger than the real coverage: thin light letters look too weak on dark glass
		for (int i = 0; i < cover.length; i++) out.px[i] = cover[i] <= 0 ? 0xFFFFFF : (int) (Math.pow(Math.min(1, cover[i]), 0.82) * 255 + 0.5) << 24 | 0xFFFFFF;
		return out;
	}

	/** Adds a glyph with its top left corner at (x, y), k times as big as it is stored. */
	private static void stamp(float[] cover, int w, int h, Glyph g, float x, float y, float k) {
		if (g.w() == 0 || g.h() == 0) return;
		int x0 = Math.max(0, (int) Math.floor(x)), x1 = Math.min(w, (int) Math.ceil(x + g.w() * k) + 1);
		int y0 = Math.max(0, (int) Math.floor(y)), y1 = Math.min(h, (int) Math.ceil(y + g.h() * k) + 1);
		float half = Math.max(0.5f, 0.5f / k); // half the size of a target pixel in the stored picture
		for (int ty = y0; ty < y1; ty++) {
			float cy = (ty + 0.5f - y) / k;
			int sy0 = Math.max(0, (int) Math.floor(cy - half)), sy1 = Math.min(g.h() - 1, (int) Math.floor(cy + half));
			for (int tx = x0; tx < x1; tx++) {
				float cx = (tx + 0.5f - x) / k, sum = 0;
				int sx0 = Math.max(0, (int) Math.floor(cx - half)), sx1 = Math.min(g.w() - 1, (int) Math.floor(cx + half));
				for (int sy = sy0; sy <= sy1; sy++) {
					float wy = Math.min(sy + 1, cy + half) - Math.max(sy, cy - half);
					if (wy <= 0) continue;
					for (int sx = sx0; sx <= sx1; sx++) {
						float wx = Math.min(sx + 1, cx + half) - Math.max(sx, cx - half);
						if (wx > 0) sum += (g.data()[sy * g.w() + sx] & 255) * wx * wy;
					}
				}
				cover[ty * w + tx] += sum / (255 * 4 * half * half);
			}
		}
	}
}

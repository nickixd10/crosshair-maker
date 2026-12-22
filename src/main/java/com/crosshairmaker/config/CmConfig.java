package com.crosshairmaker.config;

import com.crosshairmaker.CrosshairMaker;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Every crosshair setting. Saved as config/crosshairmaker.json.
 * Colors are 0xAARRGGBB.
 */
public final class CmConfig {
	public static final int GRID = 15;
	public static final int MIN_SIZE = 25, MAX_SIZE = 400;
	/** The fixed colors of the pixel editor, letters a to p. */
	public static final int[] PALETTE = {
		0xFFFFFFFF, 0xFFB9B9C6, 0xFF64646F, 0xFF1B1B22, 0xFFFF4B4B, 0xFFFF9A3C, 0xFFFFE14D, 0xFF7CE04F,
		0xFF2E9E4F, 0xFF45E0E6, 0xFF4D8BFF, 0xFF2F4BC4, 0xFF9A5BFF, 0xFFFF6FD8, 0xFF9C6138, 0xFFFFD2A6
	};
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Gson COMPACT = new Gson();
	private static final String CODE_PREFIX = "CM1:";

	private static CmConfig instance = new CmConfig();
	/** Bumped on every change, so cached drawings know when to rebuild. */
	private static int revision;

	// --- general
	public boolean enabled = true;
	/** "shape" (built from the settings below), "pixels" (drawn in the pixel editor) or "image" (a PNG file). */
	public String mode = "shape";
	/** Id of the last preset picked (only informative). */
	public String preset = "classic";
	/** Size in percent of the normal size (which follows the GUI scale). */
	public int size = 100;
	/** File name in the crosshairs folder, used when mode is "image". */
	public String image = "";

	// --- shape
	public boolean armTop = true, armBottom = true, armLeft = true, armRight = true;
	public int armLength = 4;
	public int thickness = 1;
	public int gap = 2;
	/** Arms on the diagonals (an X) instead of a plus. */
	public boolean diagonal = false;
	public boolean dot = false;
	public int dotSize = 1;
	public boolean circle = false;
	public int circleRadius = 6;
	public int circleThickness = 1;
	/** Black (or any color) border around everything, in pixels. 0 = none. */
	public int outline = 1;

	// --- pixels (rows of '.' = empty, '#' = the crosshair color, 'a' to 'p' = a color of PALETTE)
	public String[] pixels = emptyPixels();

	// --- colors
	public int color = 0xFFFFFFFF;
	public int outlineColor = 0xFF000000;
	public boolean targetColorEnabled = false;
	public int targetColor = 0xFFFF4040;

	// --- extras
	public boolean hitMarker = false;
	public int hitMarkerColor = 0xFFFFFFFF;
	/** Arms move apart while you move, jump or fall. */
	public boolean dynamicGap = false;

	public static CmConfig get() {
		return instance;
	}

	public static int revision() {
		return revision;
	}

	/** Call after changing any setting. */
	public static void changed() {
		revision++;
	}

	public static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("crosshairmaker.json");
	}

	public static void load() {
		Path f = file();
		if (Files.exists(f)) {
			try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
				CmConfig c = GSON.fromJson(r, CmConfig.class);
				instance = c == null ? new CmConfig() : c.sanitize();
			} catch (Exception e) {
				CrosshairMaker.LOGGER.warn("Could not read {}, using defaults", f, e);
				instance = new CmConfig();
			}
		} else {
			instance = new CmConfig();
		}
		changed();
	}

	public static void save() {
		changed();
		try {
			Files.createDirectories(file().getParent());
			try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
				GSON.toJson(instance, w);
			}
		} catch (Exception e) {
			CrosshairMaker.LOGGER.warn("Could not save {}", file(), e);
		}
	}

	public static void reset() {
		instance = new CmConfig();
		save();
	}

	/** Keeps every number in a range the editor can show. */
	public CmConfig sanitize() {
		if (!"pixels".equals(mode) && !"image".equals(mode)) mode = "shape";
		if (image == null) image = "";
		size = clamp(size, MIN_SIZE, MAX_SIZE);
		armLength = clamp(armLength, 0, 20);
		thickness = clamp(thickness, 1, 6);
		gap = clamp(gap, 0, 15);
		dotSize = clamp(dotSize, 1, 6);
		circleRadius = clamp(circleRadius, 2, 20);
		circleThickness = clamp(circleThickness, 1, 4);
		outline = clamp(outline, 0, 3);
		if (pixels == null) pixels = emptyPixels();
		String[] fixed = emptyPixels();
		for (int y = 0; y < GRID && y < pixels.length; y++) {
			StringBuilder row = new StringBuilder(fixed[y]);
			String src = pixels[y] == null ? "" : pixels[y];
			for (int x = 0; x < GRID && x < src.length(); x++) {
				if (isPixel(src.charAt(x))) row.setCharAt(x, src.charAt(x));
			}
			fixed[y] = row.toString();
		}
		pixels = fixed;
		return this;
	}

	private static boolean isPixel(char c) {
		return c == '#' || c >= 'a' && c < 'a' + PALETTE.length;
	}

	/** Own color of a pixel, 0 = none (empty, or the crosshair color). */
	public static int paletteColor(char c) {
		return c >= 'a' && c < 'a' + PALETTE.length ? PALETTE[c - 'a'] : 0;
	}

	public boolean pixel(int x, int y) {
		return pixelAt(x, y) != '.';
	}

	public char pixelAt(int x, int y) {
		return x >= 0 && y >= 0 && x < GRID && y < GRID ? pixels[y].charAt(x) : '.';
	}

	public void setPixel(int x, int y, boolean on) {
		setPixel(x, y, on ? '#' : '.');
	}

	/** Always replaces the array and the row, so copies of the old picture stay as they are. */
	public void setPixel(int x, int y, char c) {
		if (x < 0 || y < 0 || x >= GRID || y >= GRID) return;
		StringBuilder row = new StringBuilder(pixels[y]);
		row.setCharAt(x, isPixel(c) ? c : '.');
		pixels[y] = row.toString();
	}

	public static String[] emptyPixels() {
		String[] rows = new String[GRID];
		Arrays.fill(rows, ".".repeat(GRID));
		return rows;
	}

	public CmConfig copy() {
		return COMPACT.fromJson(COMPACT.toJson(this), CmConfig.class).sanitize();
	}

	/** Copies the look (not on/off and size settings) of another config into this one. */
	public void copyLookFrom(CmConfig other) {
		boolean keepEnabled = enabled;
		int keepSize = size;
		boolean keepHit = hitMarker, keepTarget = targetColorEnabled, keepDynamic = dynamicGap;
		CmConfig c = other.copy();
		for (var f : CmConfig.class.getDeclaredFields()) {
			if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
			try {
				f.set(this, f.get(c));
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}
		enabled = keepEnabled;
		size = keepSize;
		hitMarker = keepHit;
		targetColorEnabled = keepTarget;
		dynamicGap = keepDynamic;
	}

	/** A short text that contains the whole crosshair, to share it with friends. */
	public String toCode() {
		return CODE_PREFIX + Base64.getUrlEncoder().withoutPadding()
			.encodeToString(COMPACT.toJson(this).getBytes(StandardCharsets.UTF_8));
	}

	/** Reads a code made by {@link #toCode()}, or returns null if it is not one. */
	public static CmConfig fromCode(String code) {
		if (code == null) return null;
		code = code.trim();
		if (!code.startsWith(CODE_PREFIX)) return null;
		try {
			String json = new String(Base64.getUrlDecoder().decode(code.substring(CODE_PREFIX.length())), StandardCharsets.UTF_8);
			CmConfig c = COMPACT.fromJson(json, CmConfig.class);
			return c == null ? null : c.sanitize();
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Everything, as text (for undo). */
	public String snapshot() {
		return COMPACT.toJson(this);
	}

	/** Puts a {@link #snapshot()} back into the live settings. */
	public static void restore(String snapshot) {
		instance = COMPACT.fromJson(snapshot, CmConfig.class).sanitize();
		changed();
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}
}

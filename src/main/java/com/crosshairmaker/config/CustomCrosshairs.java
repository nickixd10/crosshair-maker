package com.crosshairmaker.config;

import com.crosshairmaker.CrosshairMaker;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The player's own crosshairs, in config/crosshairmaker/crosshairs/:
 *  - .png images (up to 64 x 64; transparent pixels are left out), drawn in their own colors;
 *  - .json designs saved from the editor with the Save button.
 * Each one shows up as a tile after the built-in presets.
 */
public final class CustomCrosshairs {
	public static final int MAX_IMAGE = 64;
	public static final String ID_PREFIX = "file:";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** A loaded image: width, height and 0xAARRGGBB pixels (row by row). */
	public record Image(int width, int height, int[] argb) {}

	private static final List<Presets.Preset> list = new ArrayList<>();
	private static final Map<String, Image> images = new HashMap<>();

	private CustomCrosshairs() {}

	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve("crosshairmaker").resolve("crosshairs");
	}

	public static List<Presets.Preset> list() {
		return list;
	}

	/** The image with this file name, or null. */
	public static Image image(String fileName) {
		return images.get(fileName);
	}

	public static Presets.Preset byId(String id) {
		for (Presets.Preset p : list) if (p.id().equalsIgnoreCase(id)) return p;
		return null;
	}

	/** Scans the folder again. */
	public static void reload() {
		list.clear();
		images.clear();
		Path dir = folder();
		try {
			Files.createDirectories(dir);
			Path readme = dir.resolve("README.txt");
			if (!Files.exists(readme)) {
				Files.writeString(readme, """
					Your own crosshairs for Crosshair Maker.

					- Put .png images here (up to 64 x 64 pixels, with a transparent background).
					  The middle of the image goes on the middle of the screen. Each image pixel is
					  one crosshair pixel, so small images (for example 15 x 15) work best.
					- The Save button in the Library tab stores your current design here as a .json file.

					Then press Reload in the Extras tab (or type /crosshair reload).
					""");
			}
		} catch (IOException e) {
			CrosshairMaker.LOGGER.warn("Could not create {}", dir, e);
			return;
		}
		List<Path> files;
		try (Stream<Path> s = Files.list(dir)) {
			files = s.filter(Files::isRegularFile).sorted().toList();
		} catch (IOException e) {
			CrosshairMaker.LOGGER.warn("Could not read {}", dir, e);
			return;
		}
		for (Path f : files) {
			String name = f.getFileName().toString();
			String lower = name.toLowerCase(Locale.ROOT);
			try {
				if (lower.endsWith(".png")) {
					Image img = readImage(f);
					if (img == null) continue;
					images.put(name, img);
					CmConfig look = new CmConfig();
					look.mode = "image";
					look.image = name;
					look.outline = 0;
					look.preset = ID_PREFIX + name;
					list.add(new Presets.Preset(ID_PREFIX + name, displayName(name), Presets.Group.MINE, look));
				} else if (lower.endsWith(".json")) {
					try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
						CmConfig look = GSON.fromJson(r, CmConfig.class);
						if (look == null) continue;
						look.sanitize();
						look.preset = ID_PREFIX + name;
						list.add(new Presets.Preset(ID_PREFIX + name, displayName(name), Presets.Group.MINE, look));
					}
				}
			} catch (Exception e) {
				CrosshairMaker.LOGGER.warn("Skipping crosshair file {}: {}", name, e.toString());
			}
		}
	}

	private static Image readImage(Path f) throws IOException {
		BufferedImage img = ImageIO.read(f.toFile());
		if (img == null) return null;
		if (img.getWidth() > MAX_IMAGE || img.getHeight() > MAX_IMAGE) {
			CrosshairMaker.LOGGER.warn("Crosshair image {} is {}x{}, the most is {}x{}: skipped",
				f.getFileName(), img.getWidth(), img.getHeight(), MAX_IMAGE, MAX_IMAGE);
			return null;
		}
		int w = img.getWidth(), h = img.getHeight();
		return new Image(w, h, img.getRGB(0, 0, w, h, null, 0, w));
	}

	/** Saves a design as a new .json file and returns its preset id. */
	public static String save(CmConfig look) throws IOException {
		Files.createDirectories(folder());
		int n = 1;
		Path f;
		do {
			f = folder().resolve("my_crosshair_" + n++ + ".json");
		} while (Files.exists(f));
		CmConfig copy = look.copy();
		copy.preset = ID_PREFIX + f.getFileName();
		try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
			GSON.toJson(copy, w);
		}
		reload();
		return copy.preset;
	}

	/** Deletes a saved .json design (images are never deleted). */
	public static boolean delete(String id) throws IOException {
		if (id == null || !id.startsWith(ID_PREFIX) || !id.toLowerCase(Locale.ROOT).endsWith(".json")) return false;
		String name = id.substring(ID_PREFIX.length());
		if (name.contains("/") || name.contains("\\")) return false;
		boolean deleted = Files.deleteIfExists(folder().resolve(name));
		reload();
		return deleted;
	}

	public static boolean isDeletable(String id) {
		return id != null && id.startsWith(ID_PREFIX) && id.toLowerCase(Locale.ROOT).endsWith(".json") && byId(id) != null;
	}

	private static String displayName(String file) {
		String base = file.substring(0, file.lastIndexOf('.')).replace('_', ' ').replace('-', ' ');
		return base.isEmpty() ? file : Character.toUpperCase(base.charAt(0)) + base.substring(1);
	}
}

package com.crosshairmaker.config;

import com.crosshairmaker.CrosshairMaker;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads the crosshairs in crosshairs.txt. Each one starts with a line
 * <pre>= id | Name | group | color | options</pre>
 * followed either by its picture (see {@link CmConfig#pixels} for the letters), or by nothing when
 * the options describe a shape.
 *
 * <p>A picture with rows of 8 letters is the left half: it is mirrored to 15. With the option
 * "quarter" the rows are the top half as well. Options are separated by spaces: outline=0,
 * top=3 (row of the first line, normally centered), or any number / switch of a shape, such as
 * arms=4 gap=2 thick=2 diagonal dot=3 ring=6 ringwidth=2 sides=ulr.
 */
final class CrosshairLibrary {
	private static final String FILE = "/assets/crosshairmaker/crosshairs.txt";

	private CrosshairLibrary() {}

	static List<Presets.Preset> read() {
		List<Presets.Preset> out = new ArrayList<>();
		try (InputStream in = CrosshairLibrary.class.getResourceAsStream(FILE)) {
			if (in == null) throw new IOException("missing " + FILE);
			BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String header = null;
			List<String> rows = new ArrayList<>();
			for (String line = r.readLine(); ; line = r.readLine()) {
				if (line == null || line.startsWith("=")) {
					if (header != null) out.add(parse(header, rows));
					rows.clear();
					header = line;
					if (line == null) break;
				} else if (!line.isBlank() && !line.startsWith(";")) {
					rows.add(line.strip());
				}
			}
		} catch (IOException | RuntimeException e) {
			CrosshairMaker.LOGGER.error("Could not read the crosshair library", e);
		}
		return out;
	}

	private static Presets.Preset parse(String header, List<String> rows) {
		String[] part = header.substring(1).split("\\|", -1);
		String id = part[0].strip();
		CmConfig c = new CmConfig();
		c.preset = id;
		c.color = 0xFF000000 | Integer.parseInt(part[3].strip().substring(1), 16);
		boolean quarter = false;
		int top = -1;
		if (rows.isEmpty()) c.armTop = c.armBottom = c.armLeft = c.armRight = false;
		for (String option : part.length > 4 ? part[4].strip().split(" +") : new String[0]) {
			if (option.isEmpty()) continue;
			int eq = option.indexOf('=');
			String key = eq < 0 ? option : option.substring(0, eq), value = eq < 0 ? "" : option.substring(eq + 1);
			switch (key) {
				case "quarter" -> quarter = true;
				case "top" -> top = Integer.parseInt(value);
				case "outline" -> c.outline = Integer.parseInt(value);
				case "edge" -> c.outlineColor = 0xFF000000 | Integer.parseInt(value.substring(1), 16);
				case "arms" -> {
					c.armLength = Integer.parseInt(value);
					c.armTop = c.armBottom = c.armLeft = c.armRight = true;
				}
				case "sides" -> {
					c.armTop = value.contains("u");
					c.armBottom = value.contains("d");
					c.armLeft = value.contains("l");
					c.armRight = value.contains("r");
				}
				case "gap" -> c.gap = Integer.parseInt(value);
				case "thick" -> c.thickness = Integer.parseInt(value);
				case "diagonal" -> c.diagonal = true;
				case "dot" -> {
					c.dot = true;
					c.dotSize = Integer.parseInt(value);
				}
				case "ring" -> {
					c.circle = true;
					c.circleRadius = Integer.parseInt(value);
				}
				case "ringwidth" -> c.circleThickness = Integer.parseInt(value);
				default -> throw new IllegalArgumentException("unknown option " + option + " of " + id);
			}
		}
		if (!rows.isEmpty()) {
			c.mode = "pixels";
			c.armLength = 3; // a matching shape, used if the player switches to shape mode
			c.pixels = picture(id, rows, quarter, top);
		}
		return new Presets.Preset(id, part[1].strip(), Presets.Group.valueOf(part[2].strip().toUpperCase(Locale.ROOT)), c.sanitize());
	}

	private static String[] picture(String id, List<String> rows, boolean quarter, int top) {
		List<String> full = new ArrayList<>();
		for (String row : rows) {
			if (row.length() == CmConfig.GRID / 2 + 1) {
				row += new StringBuilder(row.substring(0, CmConfig.GRID / 2)).reverse();
			}
			if (row.length() != CmConfig.GRID) throw new IllegalArgumentException("bad row in " + id + ": " + row);
			full.add(row);
		}
		if (quarter) for (int i = rows.size() - 2; i >= 0; i--) full.add(full.get(i));
		if (top < 0) top = (CmConfig.GRID - full.size()) / 2;
		String[] grid = CmConfig.emptyPixels();
		for (int i = 0; i < full.size(); i++) grid[top + i] = full.get(i);
		return grid;
	}
}

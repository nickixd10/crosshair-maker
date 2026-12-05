package com.crosshairmaker.config;

import java.util.List;
import java.util.function.Consumer;

/** The built-in crosshairs. Picking one copies its look into the current settings. */
public final class Presets {
	public record Preset(String id, String name, CmConfig look) {
		public boolean isVanilla() {
			return look == null;
		}
	}

	private static final List<Preset> ALL = List.of(
		new Preset("vanilla", "Vanilla", null),
		shape("classic", "Classic", c -> {
		}),
		shape("dot", "Dot", c -> {
			arms(c, false);
			c.dot = true;
			c.dotSize = 3;
			c.color = 0xFF3DFF7A;
		}),
		shape("competitive", "Competitive", c -> {
			c.armLength = 4;
			c.gap = 3;
			c.dot = true;
			c.color = 0xFF00F0FF;
		}),
		shape("thin_cross", "Thin Cross", c -> {
			c.armLength = 6;
			c.gap = 0;
			c.dot = true;
			c.outline = 0;
		}),
		shape("bold", "Bold Plus", c -> {
			c.armLength = 5;
			c.thickness = 3;
			c.gap = 2;
			c.color = 0xFFFFE040;
		}),
		shape("t_shape", "T Shape", c -> {
			c.armTop = false;
			c.armLength = 5;
			c.gap = 2;
			c.dot = true;
			c.color = 0xFF8CFF4F;
		}),
		shape("x_cross", "X Cross", c -> {
			c.diagonal = true;
			c.armLength = 4;
			c.gap = 2;
			c.color = 0xFFFF5050;
		}),
		shape("circle_dot", "Circle Dot", c -> {
			arms(c, false);
			c.circle = true;
			c.circleRadius = 6;
			c.dot = true;
		}),
		shape("scope", "Scope", c -> {
			c.armLength = 3;
			c.gap = 9;
			c.circle = true;
			c.circleRadius = 8;
			c.dot = true;
			c.color = 0xFF50FF50;
		}),
		shape("ring", "Ring", c -> {
			arms(c, false);
			c.circle = true;
			c.circleRadius = 4;
			c.circleThickness = 2;
			c.color = 0xFFFF66FF;
		}),
		pixels("chevron", "Chevron", 0xFFFFA530,
			".......#.......",
			"......#.#......",
			".....#...#.....",
			"....#.....#...."),
		pixels("brackets", "Brackets", 0xFFFFFFFF,
			"...###...###...",
			"...#.......#...",
			"...#.......#...",
			"...............",
			".......#.......",
			"...............",
			"...#.......#...",
			"...#.......#...",
			"...###...###..."),
		pixels("heart", "Heart", 0xFFFF6FA8,
			".....##.##.....",
			"....#######....",
			"....#######....",
			".....#####.....",
			"......###......",
			".......#......."),
		pixels("diamond", "Diamond", 0xFF55FFFF,
			".......#.......",
			"......#.#......",
			".....#...#.....",
			"....#..#..#....",
			".....#...#.....",
			"......#.#......",
			".......#......."),
		pixels("sparkle", "Sparkle", 0xFFFFFF60,
			".......#.......",
			".......#.......",
			"......#.#......",
			".....#...#.....",
			"...##..#..##...",
			".....#...#.....",
			"......#.#......",
			".......#.......",
			".......#.......")
	);

	private Presets() {}

	public static List<Preset> all() {
		return ALL;
	}

	public static Preset byId(String id) {
		for (Preset p : ALL) if (p.id().equalsIgnoreCase(id)) return p;
		return null;
	}

	/** Applies a preset to the live settings (does not save). */
	public static void apply(Preset p) {
		CmConfig c = CmConfig.get();
		if (p.isVanilla()) {
			c.enabled = false;
		} else {
			c.copyLookFrom(p.look());
			c.enabled = true;
		}
		c.preset = p.id();
		CmConfig.changed();
	}

	private static Preset shape(String id, String name, Consumer<CmConfig> setup) {
		CmConfig c = new CmConfig();
		c.preset = id;
		setup.accept(c);
		return new Preset(id, name, c.sanitize());
	}

	/** rows are centered vertically on the middle row (7) of the grid. */
	private static Preset pixels(String id, String name, int color, String... rows) {
		CmConfig c = new CmConfig();
		c.preset = id;
		c.mode = "pixels";
		c.color = color;
		int top = CmConfig.GRID / 2 - rows.length / 2;
		if (id.equals("chevron")) top = CmConfig.GRID / 2; // tip of the arrow on the center
		if (id.equals("heart")) top = 5;
		String[] grid = CmConfig.emptyPixels();
		for (int i = 0; i < rows.length; i++) grid[top + i] = rows[i];
		c.pixels = grid;
		// a matching shape, used if the user switches to shape mode
		c.armLength = 3;
		return new Preset(id, name, c.sanitize());
	}

	private static void arms(CmConfig c, boolean on) {
		c.armTop = c.armBottom = c.armLeft = c.armRight = on;
	}
}

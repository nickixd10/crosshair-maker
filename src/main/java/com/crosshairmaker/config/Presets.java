package com.crosshairmaker.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/** The built-in crosshairs. Picking one copies its look into the current settings. */
public final class Presets {
	/** The filters of the library. */
	public enum Group {
		CLASSIC("Classic"), RINGS("Rings"), ARROWS("Arrows"), SHAPES("Shapes"), FUN("Fun"), COLORFUL("Colorful"), MINE("Mine");

		public final String label;

		Group(String label) {
			this.label = label;
		}
	}

	public record Preset(String id, String name, Group group, CmConfig look) {
		public boolean isVanilla() {
			return look == null;
		}
	}

	private static final List<Preset> BASE = List.of(
		new Preset("vanilla", "Vanilla", Group.CLASSIC, null),
		shape(Group.CLASSIC, "classic", "Classic", c -> {
		}),
		shape(Group.CLASSIC, "dot", "Dot", c -> {
			arms(c, false);
			c.dot = true;
			c.dotSize = 3;
			c.color = 0xFF3DFF7A;
		}),
		shape(Group.CLASSIC, "competitive", "Competitive", c -> {
			c.armLength = 4;
			c.gap = 3;
			c.dot = true;
			c.color = 0xFF00F0FF;
		}),
		shape(Group.CLASSIC, "thin_cross", "Thin Cross", c -> {
			c.armLength = 6;
			c.gap = 0;
			c.dot = true;
			c.outline = 0;
		}),
		shape(Group.CLASSIC, "bold", "Bold Plus", c -> {
			c.armLength = 5;
			c.thickness = 3;
			c.gap = 2;
			c.color = 0xFFFFE040;
		}),
		shape(Group.CLASSIC, "t_shape", "T Shape", c -> {
			c.armTop = false;
			c.armLength = 5;
			c.gap = 2;
			c.dot = true;
			c.color = 0xFF8CFF4F;
		}),
		shape(Group.CLASSIC, "x_cross", "X Cross", c -> {
			c.diagonal = true;
			c.armLength = 4;
			c.gap = 2;
			c.color = 0xFFFF5050;
		}),
		shape(Group.RINGS, "circle_dot", "Circle Dot", c -> {
			arms(c, false);
			c.circle = true;
			c.circleRadius = 6;
			c.dot = true;
		}),
		shape(Group.RINGS, "scope", "Scope", c -> {
			c.armLength = 3;
			c.gap = 9;
			c.circle = true;
			c.circleRadius = 8;
			c.dot = true;
			c.color = 0xFF50FF50;
		}),
		shape(Group.RINGS, "ring", "Ring", c -> {
			arms(c, false);
			c.circle = true;
			c.circleRadius = 4;
			c.circleThickness = 2;
			c.color = 0xFFFF66FF;
		}),
		pixels(Group.ARROWS, "chevron", "Chevron", 0xFFFFA530,
			".......#.......",
			"......#.#......",
			".....#...#.....",
			"....#.....#...."),
		pixels(Group.SHAPES, "brackets", "Brackets", 0xFFFFFFFF,
			"...###...###...",
			"...#.......#...",
			"...#.......#...",
			"...............",
			".......#.......",
			"...............",
			"...#.......#...",
			"...#.......#...",
			"...###...###..."),
		pixels(Group.FUN, "heart", "Heart", 0xFFFF6FA8,
			".....##.##.....",
			"....#######....",
			"....#######....",
			".....#####.....",
			"......###......",
			".......#......."),
		pixels(Group.SHAPES, "diamond", "Diamond", 0xFF55FFFF,
			".......#.......",
			"......#.#......",
			".....#...#.....",
			"....#..#..#....",
			".....#...#.....",
			"......#.#......",
			".......#......."),
		pixels(Group.SHAPES, "sparkle", "Sparkle", 0xFFFFFF60,
			".......#.......",
			".......#.......",
			"......#.#......",
			".....#...#.....",
			"...##..#..##...",
			".....#...#.....",
			"......#.#......",
			".......#.......",
			".......#......."),
		shape(Group.CLASSIC, "crossroads", "Crossroads", c -> {
			c.armLength = 5;
			c.thickness = 3;
			c.gap = 0;
			c.dot = true;
			c.dotSize = 3;
			c.color = 0xFFFF6B81;
		}),
		shape(Group.RINGS, "sniper", "Sniper", c -> {
			c.armLength = 6;
			c.gap = 2;
			c.circle = true;
			c.circleRadius = 5;
			c.outline = 0;
			c.color = 0xFFFF3030;
		}),
		shape(Group.RINGS, "circle_x", "Circle X", c -> {
			c.diagonal = true;
			c.armLength = 3;
			c.gap = 1;
			c.circle = true;
			c.circleRadius = 7;
		}),
		shape(Group.CLASSIC, "micro", "Micro Dot", c -> {
			arms(c, false);
			c.dot = true;
			c.dotSize = 1;
			c.color = 0xFFFFFFFF;
		}),
		drawn(Group.RINGS, "target", "Target", 0xFFFF4A4A, (x, y) -> {
			double d = Math.sqrt(x * x + y * y);
			return Math.abs(d - 6) < 0.5 || Math.abs(d - 3) < 0.5 || (x == 0 && y == 0);
		}),
		drawn(Group.SHAPES, "square", "Square", 0xFF7CFFB2, (x, y) -> Math.max(Math.abs(x), Math.abs(y)) == 4 || (x == 0 && y == 0)),
		drawn(Group.SHAPES, "triangle", "Triangle", 0xFFFFD040, (x, y) -> {
			if (x == 0 && y == 0) return true;
			if (y < -4 || y > 4) return false;
			int halfWidth = (y + 4) * 5 / 8;
			return y == 4 ? Math.abs(x) <= 5 : Math.abs(x) == halfWidth;
		}),
		drawn(Group.CLASSIC, "dashed", "Dashed", 0xFFFFFFFF, (x, y) -> {
			int ax = Math.abs(x), ay = Math.abs(y);
			boolean dash = (ay == 2 || ay == 3 || ay == 5 || ay == 6);
			boolean dashX = (ax == 2 || ax == 3 || ax == 5 || ax == 6);
			return (x == 0 && y == 0) || (x == 0 && dash) || (y == 0 && dashX);
		}),
		drawn(Group.ARROWS, "arrow", "Arrow", 0xFF60C8FF, (x, y) -> Math.abs(x) <= 4 && y == -Math.abs(x) - 1 || (x == 0 && y == 0))
	);

	private static final List<Preset> ALL = merge();

	private Presets() {}

	private static List<Preset> merge() {
		List<Preset> l = new ArrayList<>(BASE);
		l.addAll(CrosshairLibrary.read());
		return List.copyOf(l);
	}

	/** The built-in presets. */
	public static List<Preset> all() {
		return ALL;
	}

	/** Built-in presets, then the player's own crosshairs. */
	public static List<Preset> allWithCustom() {
		List<Preset> l = new ArrayList<>(ALL);
		l.addAll(CustomCrosshairs.list());
		return l;
	}

	public static Preset byId(String id) {
		for (Preset p : ALL) if (p.id().equalsIgnoreCase(id)) return p;
		return CustomCrosshairs.byId(id);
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

	private static Preset shape(Group group, String id, String name, Consumer<CmConfig> setup) {
		CmConfig c = new CmConfig();
		c.preset = id;
		setup.accept(c);
		return new Preset(id, name, group, c.sanitize());
	}

	/** rows are centered vertically on the middle row (7) of the grid. */
	private static Preset pixels(Group group, String id, String name, int color, String... rows) {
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
		return new Preset(id, name, group, c.sanitize());
	}

	/** Pixel art made from a rule on the offset (x, y) from the center. */
	private static Preset drawn(Group group, String id, String name, int color, BiPredicate<Integer, Integer> on) {
		CmConfig c = new CmConfig();
		c.preset = id;
		c.mode = "pixels";
		c.color = color;
		int h = CmConfig.GRID / 2;
		for (int y = 0; y < CmConfig.GRID; y++)
			for (int x = 0; x < CmConfig.GRID; x++)
				c.setPixel(x, y, on.test(x - h, y - h));
		c.armLength = 3;
		return new Preset(id, name, group, c.sanitize());
	}

	private static void arms(CmConfig c, boolean on) {
		c.armTop = c.armBottom = c.armLeft = c.armRight = on;
	}
}

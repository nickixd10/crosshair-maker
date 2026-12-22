package com.crosshairmaker.gui;

import com.crosshairmaker.render.Painter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;

/**
 * Colors and frames of the interface. The purples are taken from amethyst and obsidian, and all
 * edges are hard one-pixel bevels, so the screens sit next to Minecraft's own menus.
 */
public final class Theme {
	public static final int INK = 0xFF0D0815;
	public static final int BODY = 0xFF2C1E41, BODY_HI = 0xFF5B4180, BODY_LO = 0xFF1B1229;
	public static final int WELL = 0xFF180F25, WELL_LO = 0xFF0A0610, WELL_HI = 0xFF432F61;
	public static final int RAISED = 0xFF432F63, RAISED_HI = 0xFF7356A0, RAISED_LO = 0xFF261939;
	public static final int HOVER = 0xFF563D7E, HOVER_HI = 0xFF9474C4;
	public static final int AMETHYST = 0xFF8D6ACC, AMETHYST_HI = 0xFFCFA0F3, AMETHYST_LO = 0xFF54398A;
	public static final int TEXT = 0xFFF1E7FA, MUTED = 0xFFB09BC9, FAINT = 0xFF7D6799, BLUSH = 0xFFFECBE6;

	private Theme() {}

	/** Window: dark outline with cut corners, light from the top left. */
	public static void window(Painter p, int x, int y, int w, int h) {
		cut(p, x, y, w, h, INK, 2);
		cut(p, x + 1, y + 1, w - 2, h - 2, BODY, 1);
		p.fill(x + 2, y + 1, x + w - 2, y + 2, BODY_HI);
		p.fill(x + 1, y + 2, x + 2, y + h - 2, BODY_HI);
		p.fill(x + 2, y + h - 3, x + w - 2, y + h - 1, BODY_LO);
		p.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, BODY_LO);
	}

	/** A filled box without its corners (n = 1: one pixel, n = 2: three pixels per corner). */
	public static void cut(Painter p, int x, int y, int w, int h, int color, int n) {
		if (n == 2) {
			p.fill(x + 2, y, x + w - 2, y + 1, color);
			p.fill(x + 1, y + 1, x + w - 1, y + 2, color);
			p.fill(x, y + 2, x + w, y + h - 2, color);
			p.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
			p.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
		} else {
			p.fill(x + 1, y, x + w - 1, y + 1, color);
			p.fill(x, y + 1, x + w, y + h - 1, color);
			p.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
		}
	}

	/** A sunken area (lists, text fields, slider tracks). */
	public static void well(Painter p, int x, int y, int w, int h) {
		well(p, x, y, w, h, WELL);
	}

	public static void well(Painter p, int x, int y, int w, int h, int fill) {
		p.fill(x, y, x + w, y + h, fill);
		p.fill(x, y, x + w, y + 1, WELL_LO);
		p.fill(x, y, x + 1, y + h, WELL_LO);
		p.fill(x + 1, y + h - 1, x + w, y + h, WELL_HI);
		p.fill(x + w - 1, y + 1, x + w, y + h, WELL_HI);
	}

	public enum Look { NORMAL, HOVER, ON, OFF }

	/** A button: outline, light top edge, thick dark bottom edge. */
	public static void button(Painter p, int x, int y, int w, int h, Look look) {
		int fill, hi, lo;
		switch (look) {
			case HOVER -> {
				fill = HOVER;
				hi = HOVER_HI;
				lo = RAISED_LO;
			}
			case ON -> {
				fill = AMETHYST;
				hi = AMETHYST_HI;
				lo = AMETHYST_LO;
			}
			case OFF -> {
				fill = BODY;
				hi = BODY;
				lo = BODY_LO;
			}
			default -> {
				fill = RAISED;
				hi = RAISED_HI;
				lo = RAISED_LO;
			}
		}
		cut(p, x, y, w, h, INK, 1);
		p.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
		p.fill(x + 1, y + 1, x + w - 1, y + 2, hi);
		p.fill(x + 1, y + h - (h > 11 ? 3 : 2), x + w - 1, y + h - 1, lo);
	}

	/** One pixel frame. */
	public static void frame(Painter p, int x, int y, int w, int h, int color) {
		p.fill(x, y, x + w, y + 1, color);
		p.fill(x, y + h - 1, x + w, y + h, color);
		p.fill(x, y + 1, x + 1, y + h - 1, color);
		p.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

	/** Title strip: solid on the left, breaking up into single pixels towards the right. */
	public static void strip(Painter p, int x, int y, int w, int h, int color) {
		int solid = w / 2, cell = 2;
		p.fill(x, y, x + solid, y + h, color);
		int columns = (w - solid) / cell;
		for (int i = 0; i < columns; i++) {
			int density = 16 - 16 * i / columns;
			int px = x + solid + i * cell;
			for (int j = 0; j * cell < h; j++) {
				if (BAYER[(j & 3) * 4 + (i & 3)] < density) p.fill(px, y + j * cell, px + cell, Math.min(y + h, y + (j + 1) * cell), color);
			}
		}
	}

	/** Section heading with a rule after it. */
	public static void heading(Painter p, String text, int x, int y, int w) {
		p.text(text, x, y, AMETHYST_HI, false);
		int tx = x + p.textWidth(text) + 4;
		if (tx < x + w) {
			p.fill(tx, y + 4, x + w, y + 5, BODY_LO);
			p.fill(tx, y + 5, x + w, y + 6, BODY_HI);
		}
	}

	/** Cuts text that is too wide and ends it with dots. */
	public static String fit(Painter p, String text, int width) {
		if (text.isEmpty() || p.textWidth(text) <= width) return text;
		int n = text.length();
		while (n > 0 && p.textWidth(text.substring(0, n) + "..") > width) n--;
		return text.substring(0, n).stripTrailing() + "..";
	}

	/** Splits text into lines that fit a width. */
	public static List<String> wrap(Painter p, String text, int width) {
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			if (!line.isEmpty() && p.textWidth(line + " " + word) > width) {
				lines.add(line.toString());
				line.setLength(0);
			}
			if (!line.isEmpty()) line.append(' ');
			line.append(word);
		}
		if (!line.isEmpty()) lines.add(line.toString());
		return lines;
	}

	/** Keyboard focus is only shown to people who use the keyboard. */
	public static void focus(Painter p, AbstractWidget w) {
		if (w.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
			frame(p, w.getX() - 1, w.getY() - 1, w.getWidth() + 2, w.getHeight() + 2, BLUSH);
		}
	}

	private static final String[] CLUSTER = {
		"..........##..........",
		".........#io#.........",
		"........#iooh#........",
		"........#iohh#...##...",
		"...##...#iohd#..#io#..",
		"..#io#..#iohd#.#iooh#.",
		".#iooh#.#iohd#.#iohd#.",
		".#iohd#.#iohd#.#iohd#.",
		".#iohd#.#iohd###iohd#.",
		".#iohd###iohd##ioohd#.",
		".#iohdd#iiohd##iohhd#.",
		"##iohhd#iohhd#iiohdd##",
		"#io#hdd#iohdd#iohdd#o#",
		"#ohd##d#iohd##ohdd#ohd",
	};

	/** A little amethyst cluster; (x, y) is the bottom right corner. */
	public static void cluster(Painter p, int x, int y) {
		int h = CLUSTER.length, w = CLUSTER[0].length();
		for (int r = 0; r < h; r++) {
			for (int c = 0; c < w; c++) {
				int color = switch (CLUSTER[r].charAt(c)) {
					case '#' -> 0xFF3A2563;
					case 'i' -> BLUSH;
					case 'o' -> AMETHYST_HI;
					case 'h' -> 0xFFA678F1;
					case 'd' -> 0xFF6F4FAB;
					default -> 0;
				};
				if (color != 0) p.fill(x - w + c, y - h + r, x - w + c + 1, y - h + r + 1, color);
			}
		}
	}
}

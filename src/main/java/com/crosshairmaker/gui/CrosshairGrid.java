package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.glass.Canvas;
import com.crosshairmaker.glass.GlassScreen;
import com.crosshairmaker.glass.Scroll;
import com.crosshairmaker.glass.Style;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Every built-in crosshair and the player's own ones as cards. */
final class CrosshairGrid extends Scroll {
	private static final float GAP = 11, HEADING = 30, CORNER = 14, BUTTON = 26, TOP = 8;

	/** A heading (preset == null) or a crosshair. */
	private static final class Cell {
		final String heading;
		final Presets.Preset preset;
		final float x, y;
		final String extra;
		float hot;

		Cell(String heading, Presets.Preset preset, float x, float y) {
			this.heading = heading;
			this.preset = preset;
			this.x = x;
			this.y = y;
			// own images can change while the game runs
			this.extra = preset == null ? "" : preset.id() + Crosshairs.look(preset).snapshot().hashCode() + (preset.group() == Presets.Group.MINE ? " " + CmConfig.revision() : "");
		}
	}

	private final CrosshairScreen owner;
	private final Presets.Group filter;
	private String query;
	private final int columns;
	private final float cw, ch;
	private final List<Cell> cells = new ArrayList<>();
	private float height;
	private int column;

	CrosshairGrid(CrosshairScreen screen, float x, float y, float w, float h, Presets.Group filter, String query) {
		super(screen, x, y, w, h, "Crosshairs");
		this.owner = screen;
		this.filter = filter;
		columns = Math.max(5, (int) ((room() + GAP) / (140 + GAP)));
		cw = (room() - GAP * (columns - 1)) / columns;
		ch = cw * 0.66f;
		fill(query);
	}

	void fill(String text) {
		query = text;
		String q = text.trim().toLowerCase(Locale.ROOT);
		cells.clear();
		column = 0;
		height = TOP;
		Presets.Group group = null;
		List<Presets.Preset> all = new ArrayList<>(Presets.allWithCustom());
		all.sort(java.util.Comparator.comparing(Presets.Preset::group)); // stable: keeps the order inside a group
		for (Presets.Preset p : all) {
			if (filter != null && p.group() != filter) continue;
			if (!q.isEmpty() && !p.name().toLowerCase(Locale.ROOT).contains(q) && !p.group().label.toLowerCase(Locale.ROOT).startsWith(q)) continue;
			if (p.group() != group) {
				group = p.group();
				if (filter == null) heading(group.label);
			}
			cells.add(new Cell(null, p, column * (cw + GAP), height));
			if (++column == columns) {
				column = 0;
				height += ch + GAP;
			}
		}
		if (column > 0) height += ch + GAP;
		column = 0;
	}

	private void heading(String text) {
		if (column > 0) height += ch + GAP;
		column = 0;
		cells.add(new Cell(text, null, 0, height));
		height += HEADING;
	}

	List<Presets.Preset> shown() {
		return cells.stream().filter(c -> c.preset != null).map(c -> c.preset).toList();
	}

	@Override
	protected float contentHeight() {
		return height + 8;
	}

	private static boolean chosen(Presets.Preset p) {
		CmConfig c = CmConfig.get();
		return p.isVanilla() ? !c.enabled : c.enabled && p.id().equals(c.preset);
	}

	private Cell at(float px, float py) {
		if (py < 0) return null;
		for (Cell c : cells) if (c.preset != null && px >= x + c.x && px < x + c.x + cw && py >= y + c.y && py < y + c.y + ch) return c;
		return null;
	}

	private boolean onDelete(Cell c, float px, float py) {
		return CustomCrosshairs.isDeletable(c.preset.id()) && px >= x + c.x + cw - BUTTON - 8 && py >= y + c.y + ch - BUTTON - 8;
	}

	void revealSelected(boolean now) {
		for (Cell c : cells) if (c.preset != null && chosen(c.preset)) reveal(c.y - HEADING, c.y + ch, now);
	}

	/** Where the n-th crosshair is (for the self test): x, y, w, h. */
	float[] box(int n) {
		int i = 0;
		for (Cell c : cells) if (c.preset != null && i++ == n) return new float[]{x + c.x, y + c.y - offset(), cw, ch};
		return null;
	}

	/** The number of the first crosshair that is completely visible. */
	int firstVisible() {
		int i = 0;
		for (Cell c : cells) {
			if (c.preset == null) continue;
			if (c.y >= offset() && c.x == 0) return i;
			i++;
		}
		return 0;
	}

	@Override
	protected void click(float px, float py) {
		Cell c = at(px, py);
		if (c == null) return;
		if (onDelete(c, px, py)) owner.delete(c.preset);
		else Presets.apply(c.preset);
	}

	@Override
	protected boolean nudge(int direction) {
		List<Presets.Preset> all = shown();
		if (all.isEmpty()) return true;
		int i = 0;
		while (i < all.size() && !chosen(all.get(i))) i++;
		Presets.apply(all.get(i == all.size() ? 0 : Math.max(0, Math.min(all.size() - 1, i + direction))));
		revealSelected(false);
		return true;
	}

	@Override
	protected void content(Canvas c) {
		if (cells.isEmpty()) {
			boolean searching = !query.isBlank();
			c.icon(searching ? "search" : "bookmark", x + w / 2, y + h / 2 - 26, 30, GlassScreen.FAINT);
			c.center(Canvas.fit(searching ? "Nothing found for “" + query.trim() + "”" : "Nothing saved yet", 15, true, w - 40), x + w / 2, y + h / 2 + 8, 15, true, GlassScreen.TEXT);
			if (!searching) c.center("Save a design with the button at the top, or put .png files in the folder (Extras).", x + w / 2, y + h / 2 + 30, 12, false, GlassScreen.MUTED);
			return;
		}
		float py = contentMouse();
		Cell under = at(mx(), py);
		for (Cell cell : cells) {
			float top = y + cell.y - offset();
			if (top > y + h || top + ch + 4 < y) continue;
			if (cell.preset == null) {
				c.text(cell.heading, x + 3, top + 14, 13.5f, true, GlassScreen.TEXT);
				continue;
			}
			cell.hot = screen.approach(cell.hot, cell == under ? 1 : 0, 16);
			float cx = x + cell.x, cy = top - cell.hot * 2;
			Presets.Preset p = cell.preset;
			if (!c.card(owner.gallery(), Crosshairs.card(p), cx, cy, cw, ch, CORNER, true, cell.extra, Crosshairs.on(Crosshairs.look(p)))) {
				c.round(Style.TILE, cx, cy, cw, ch, CORNER);
			}
			boolean on = chosen(p);
			if (on) c.round(Style.FRAME, cx, cy, cw, ch, CORNER);
			else if (cell.hot > 0.01f) {
				c.alpha(cell.hot);
				c.round(Style.FRAME_HOT, cx, cy, cw, ch, CORNER);
				c.alpha(1);
			}
			boolean deletable = CustomCrosshairs.isDeletable(p.id());
			c.text(Canvas.fit(p.name(), 12, true, cw - 22 - (deletable ? BUTTON : 0)), cx + 11, cy + ch - 14, 12, true, GlassScreen.WHITE, true);
			float bx = cx + cw - BUTTON - 7;
			if (on) {
				c.round(Style.ON, bx + 1, cy + 8, BUTTON - 2, BUTTON - 2, BUTTON / 2);
				c.icon("check", bx + BUTTON / 2, cy + 7 + BUTTON / 2, 14, GlassScreen.DARK);
			}
			if (deletable && cell.hot > 0.01f) {
				boolean over = cell == under && onDelete(cell, mx(), py);
				c.alpha(cell.hot);
				c.round(over ? Style.INK_HOT : Style.INK, bx, cy + ch - BUTTON - 7, BUTTON, BUTTON, BUTTON / 2);
				c.icon("trash-2", bx + BUTTON / 2, cy + ch - BUTTON / 2 - 7, 14, GlassScreen.WHITE);
				c.alpha(1);
				if (over) screen.tip("Delete this saved crosshair", bx + BUTTON / 2, cy + ch - BUTTON - 7, cy + ch);
			}
		}
	}
}

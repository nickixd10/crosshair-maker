package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.CrosshairRaster;
import com.crosshairmaker.render.Painter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Every built-in crosshair and the player's own ones, with filters. */
final class LibraryPage {
	private static Presets.Group filter; // null = all
	private static double scroll;
	private static boolean revealSelected = true;

	private LibraryPage() {}

	/** Next time the page opens, scroll to the crosshair in use. */
	static void showSelected() {
		filter = null;
		revealSelected = true;
	}

	static void build(CrosshairScreen s, int x, int y, int w, int h) {
		// filters, wrapped over as many lines as needed
		int cx = x, cy = y, chipHeight = 13;
		Presets.Group[] groups = Presets.Group.values();
		for (int i = -1; i < groups.length; i++) {
			Presets.Group g = i < 0 ? null : groups[i];
			String label = g == null ? "All" : g.label;
			int cw = net.minecraft.client.Minecraft.getInstance().font.width(label) + 9;
			if (cx + cw > x + w) {
				cx = x;
				cy += chipHeight + 2;
			}
			s.add(FlatButton.text(cx, cy, cw, chipHeight, label, () -> {
				filter = g;
				scroll = 0;
				s.refresh();
			}).on(() -> filter == g));
			cx += cw + 2;
		}
		int top = cy + chipHeight + 4, bottom = y + h - 16;
		List<Presets.Preset> shown = Presets.allWithCustom().stream().filter(p -> filter == null || p.group() == filter).toList();
		Grid grid = s.add(new Grid(s, x, top, w, bottom - 4 - top, shown));
		grid.restoreScroll(scroll);
		if (revealSelected) grid.revealSelected();
		revealSelected = false;

		int bx = x + w - 16;
		boolean deletable = CustomCrosshairs.isDeletable(CmConfig.get().preset);
		FlatButton delete = FlatButton.icon(bx, bottom, 16, Icon.TRASH, deletable ? "Delete this saved crosshair" : "Only crosshairs you saved can be deleted", () -> {
			try {
				String name = CrosshairScreen.designName();
				if (CustomCrosshairs.delete(CmConfig.get().preset)) s.say("Deleted " + name);
				CmConfig.get().preset = "custom";
				CmConfig.changed();
			} catch (Exception e) {
				s.say("Could not delete: " + e.getMessage());
			}
			s.refresh();
		});
		s.add(delete.enabled(deletable));
		s.add(FlatButton.icon(bx - 18, bottom, 16, Icon.SAVE, "Save your crosshair to the library", s::saveDesign));
		s.add(FlatButton.icon(bx - 36, bottom, 16, Icon.DICE, "Surprise me", () -> {
			if (shown.isEmpty()) return;
			Presets.apply(shown.get(ThreadLocalRandom.current().nextInt(shown.size())));
			revealSelected = true;
			s.refresh();
		}));
		s.add(new Picture(x, bottom, w - 56, 16, p -> {
			String text = grid.hoveredName();
			if (text == null) text = shown.isEmpty() ? "" : shown.size() + (shown.size() == 1 ? " crosshair" : " crosshairs");
			p.text(Theme.fit(p, text, w - 58), x + 1, bottom + 4, Theme.MUTED, false);
		}));
	}

	private static final class Grid extends ScrollPane {
		private static final int TILE = 28;
		private static final Map<String, CrosshairRaster> RASTERS = new HashMap<>();
		private final CrosshairScreen screen;
		private final List<Presets.Preset> items;
		private final int columns;
		private int hovered = -1;

		Grid(CrosshairScreen screen, int x, int y, int w, int h, List<Presets.Preset> items) {
			super(x, y, w, h, "Crosshairs");
			this.screen = screen;
			this.items = items;
			this.columns = Math.max(1, (innerWidth() - 1) / TILE);
		}

		@Override
		protected int contentHeight() {
			return (items.size() + columns - 1) / columns * TILE + 1;
		}

		/** Left edge of a column; the leftover pixels are spread over the tiles. */
		private int columnX(int c) {
			return 1 + (innerWidth() - 1) * c / columns;
		}

		private int indexAt(double x, double y) {
			if (x < 0 || y < 0 || x >= innerWidth()) return -1;
			int i = (int) (y / TILE) * columns + Math.min(columns - 1, (int) (x * columns / innerWidth()));
			return i < items.size() ? i : -1;
		}

		private int selected() {
			CmConfig c = CmConfig.get();
			for (int i = 0; i < items.size(); i++) {
				Presets.Preset p = items.get(i);
				if (p.isVanilla() ? !c.enabled : c.enabled && p.id().equals(c.preset)) return i;
			}
			return -1;
		}

		void revealSelected() {
			int i = selected();
			if (i >= 0) reveal(i / columns * TILE - TILE / 2, i / columns * TILE + TILE * 3 / 2);
			scroll = scrollPosition();
		}

		String hoveredName() {
			return hovered < 0 || hovered >= items.size() ? null : items.get(hovered).name();
		}

		@Override
		protected void clickContent(double x, double y) {
			pick(indexAt(x, y));
		}

		@Override
		protected boolean nudge(int direction) {
			int i = Math.max(0, Math.min(items.size() - 1, selected() + direction));
			if (!items.isEmpty()) {
				Presets.apply(items.get(i));
				revealSelected();
			}
			return true;
		}

		private void pick(int i) {
			if (i < 0) return;
			boolean couldDelete = CustomCrosshairs.isDeletable(CmConfig.get().preset);
			Presets.apply(items.get(i));
			scroll = scrollPosition();
			if (couldDelete != CustomCrosshairs.isDeletable(CmConfig.get().preset)) screen.refresh();
		}

		@Override
		protected int wheelStep() {
			return TILE * 3 / 2;
		}

		@Override
		protected void paintContent(Painter p, int x, int y, int w, int mouseX, int mouseY) {
			scroll = scrollPosition();
			hovered = indexAt(mouseX - x, mouseY - y);
			int selected = selected();
			if (items.isEmpty()) {
				int ty = y + 10;
				for (String line : Theme.wrap(p, "Nothing here yet. Save a design with the disk button, or put .png files in the crosshairs folder (Extras tab).", w - 16)) {
					p.text(line, x + 8, ty, Theme.MUTED, false);
					ty += 11;
				}
				return;
			}
			for (int i = 0; i < items.size(); i++) {
				int ty = y + i / columns * TILE + 1;
				if (ty > getY() + getHeight() || ty + TILE < getY()) continue;
				int tx = x + columnX(i % columns), tw = columnX(i % columns + 1) - columnX(i % columns) - 1, th = TILE - 1;
				Presets.Preset preset = items.get(i);
				boolean on = i == selected, hot = i == hovered;
				p.fill(tx, ty, tx + tw, ty + th, on ? Theme.AMETHYST_LO : hot ? Theme.RAISED : 0xFF241736);
				if (on) Theme.frame(p, tx, ty, tw, th, Theme.AMETHYST_HI);
				else p.fill(tx, ty + th - 1, tx + tw, ty + th, Theme.WELL);
				int cx = tx + tw / 2, cy = ty + th / 2;
				if (preset.isVanilla()) {
					PreviewPane.vanilla(p, cx, cy, 1);
				} else {
					CrosshairRaster r = RASTERS.computeIfAbsent(preset.id() + preset.look().snapshot().hashCode(), id -> CrosshairRaster.build(preset.look(), 0));
					p.clip(tx + 1, Math.max(ty + 1, getY() + 1), tx + tw - 1, Math.max(ty + 1, Math.min(ty + th - 1, getY() + getHeight() - 1)));
					CrosshairHud.draw(p, r, cx, cy, 1, preset.look().color, preset.look(), -1);
					p.unclip();
				}
			}
		}
	}
}

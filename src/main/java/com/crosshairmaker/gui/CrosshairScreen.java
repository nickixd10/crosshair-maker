package com.crosshairmaker.gui;

import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.glass.Canvas;
import com.crosshairmaker.glass.Drawing;
import com.crosshairmaker.glass.Field;
import com.crosshairmaker.glass.Gallery;
import com.crosshairmaker.glass.Glass;
import com.crosshairmaker.glass.GlassScreen;
import com.crosshairmaker.glass.Pill;
import com.crosshairmaker.glass.Segments;
import com.crosshairmaker.glass.Slider;
import com.crosshairmaker.glass.Style;
import com.crosshairmaker.glass.Toggle;
import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.CrosshairRaster;
import com.crosshairmaker.render.Painter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The crosshair editor. At the top the crosshair in a landscape, below on a sheet of glass the open
 * page. Each page is its own class (ShapePage, ColorPage, ...).
 */
public class CrosshairScreen extends GlassScreen {
	private static final int LIBRARY = 0, SHAPE = 1, COLORS = 2, DRAW = 3, EXTRAS = 4;
	private static final List<String> TABS = List.of("Library", "Shape", "Colors", "Draw", "Extras");
	private static final float SIDE = 20, INSET = 24;

	// remembered while the game runs
	private static int tab;
	private static Place place = Place.PLAINS;
	private static Presets.Group filter; // null = all
	private static String query = "";
	private static float scroll;
	private static boolean reveal = true;
	private static final float[] TAB_PILL = new float[2], GROUP_PILL = new float[2];

	private final Screen parent;
	private CrosshairGrid grid;

	// undo
	private final List<String> history = new ArrayList<>();
	private int position;
	private int seenRevision;
	private int quietTicks;

	public CrosshairScreen(Screen parent) {
		super(Component.literal("Crosshair Maker"));
		this.parent = parent;
		history.add(CmConfig.get().snapshot());
		seenRevision = CmConfig.revision();
		reveal = true;
	}

	/** Opens the editor on a tab (0 = Library ... 4 = Extras). */
	public static CrosshairScreen onTab(Screen parent, int index) {
		tab = index;
		return new CrosshairScreen(parent);
	}

	Gallery gallery() {
		return gallery;
	}

	@Override
	protected String photo() {
		return place.picture();
	}

	@Override
	protected boolean landscape() {
		return true;
	}

	@Override
	protected float heroHeight() {
		return Math.max(224, Math.min(350, high * 0.4f));
	}

	private float heroMiddle() {
		return 58 + (heroHeight() - 58) / 2 - 7;
	}

	// ------------------------------------------------------------------ building

	@Override
	protected void build() {
		grid = null;
		top();
		float px = SIDE, py = heroHeight(), pw = wide - SIDE * 2, ph = high - py - 18;
		plate(px, py, pw, ph, 26, TINT, 17);
		hero();
		float x = px + INSET, y = py + 18, w = pw - INSET * 2, bottom = py + ph;
		switch (tab) {
			case LIBRARY -> library(x, y, w, bottom);
			case SHAPE -> ShapePage.build(this, x, y, w, bottom - 18 - y);
			case COLORS -> ColorPage.build(this, x, y, w, bottom - 18 - y);
			case DRAW -> DrawPage.build(this, x, y, w, bottom - 18 - y);
			default -> ExtrasPage.build(this, x, y, w, bottom - 18 - y);
		}
	}

	private void top() {
		float y = 16, h = 40, right = wide - SIDE, padding = wide < 1100 ? 15 : 20;
		add(new Drawing(this, SIDE, y, 200, h, c -> {
			c.card(gallery, "@icon", SIDE, y + 1, 38, 38, 12, false);
			c.text("Crosshair Maker", SIDE + 49, y + h / 2, 17, true, WHITE, true);
		}));
		float tw = Segments.widthOf(TABS, 13.5f, padding), tx = (wide - tw) / 2;
		plate(tx, y, tw, h, h / 2, TINT_LIGHT, 9);
		add(new Segments(this, tx, y, tw, h, "Pages", TABS, 13.5f, padding, TAB_PILL, () -> tab, i -> {
			tab = i;
			reveal = true;
			refresh();
		}));
		plate(right - h, y, h, h, h / 2, TINT_LIGHT, 9);
		add(Pill.icon(this, right - h, y, h, Pill.Kind.PLATE, "x", "Save and close", this::onClose));
		float pw = 122, px = right - h - 8 - pw;
		plate(px, y, pw, h, h / 2, TINT_LIGHT, 9);
		add(new PowerSwitch(px, y, pw, h));
		float ux = px - 8 - 76;
		plate(ux, y, 76, h, h / 2, TINT_LIGHT, 9);
		add(Pill.icon(this, ux + 3, y + 3, 34, Pill.Kind.PLATE, "undo-2", "Undo", () -> travel(-1)).works(() -> position > 0 || !CmConfig.get().snapshot().equals(history.get(position))));
		add(Pill.icon(this, ux + 39, y + 3, 34, Pill.Kind.PLATE, "redo-2", "Redo", () -> travel(1)).works(() -> position < history.size() - 1));
	}

	private void hero() {
		float x = SIDE + INSET, mid = heroMiddle(), y = mid + 30, h = 40;
		add(new Drawing(this, 0, 58, wide * 0.5f, heroHeight() - 58, c -> {
			CmConfig look = CmConfig.get();
			Presets.Preset p = Presets.byId(look.preset);
			String label = !look.enabled ? "Minecraft" : p != null ? p.group().label : switch (look.mode) {
				case "pixels" -> "Drawing";
				case "image" -> "Image";
				default -> "Shape";
			};
			int size = CrosshairHud.raster(look, 0).size;
			String note = !look.enabled ? "The normal crosshair. Choose one below, or make your own." : p != null ? size + " × " + size + " pixels" : "Not saved yet  •  " + size + " × " + size + " pixels";
			c.round(Style.LIT, x + 1, mid - 66, 8, 8, 4);
			c.text(label, x + 17, mid - 62, 13, true, TEXT, true);
			float room = wide * 0.46f, big = Math.min(46, 46 * room / Math.max(1, Canvas.width(designName(), 46, true)));
			c.text(big < 24 ? Canvas.fit(designName(), 24, true, room) : designName(), x - 1, mid - 27, Math.max(24, big), true, WHITE, true);
			c.text(Canvas.fit(note, 13.5f, false, room), x, mid + 9, 13.5f, false, TEXT, true);
		}));
		add(Pill.text(this, x, y, 106, h, Pill.Kind.PRIMARY, "save", "Save", this::saveDesign).tip("Save your crosshair to the library"));
		plate(x + 116, y, 144, h, h / 2, TINT_LIGHT, 9);
		add(Pill.text(this, x + 116, y, 144, h, Pill.Kind.PLATE, "dices", "Surprise me", this::surprise));
		float sx = x + 270, sw = 226;
		plate(sx, y, sw, h, h / 2, TINT_LIGHT, 9);
		add(new Drawing(this, sx, y, sw, h, c -> {
			c.text("Size", sx + 18, y + h / 2, 13, true, WHITE);
			c.right(CmConfig.get().size + "%", sx + sw - 16, y + h / 2, 13, true, WHITE);
		}));
		add(new Slider(this, sx + 54, y + 11, sw - 54 - 60, 18.5f, "", CmConfig.MIN_SIZE, CmConfig.MAX_SIZE, () -> CmConfig.get().size, String::valueOf, v -> {
			CmConfig.get().size = v;
			CmConfig.changed();
		}).step(25).tip("Size on your screen. 100% follows your GUI scale."));

		float box = 62, bx = wide - SIDE - box - 4;
		add(new Preview(wide * 0.56f, 62, bx - 14 - wide * 0.56f, heroHeight() - 62 - 10));
		plate(bx, mid - 44, box, box, 18, 0x142E1760, 1);
		add(new Drawing(this, bx, mid - 44, box, box + 20, c -> {
			c.clip(bx + 2, mid - 42, box - 4, box - 4);
			realSize(c, bx + box / 2, mid - 44 + box / 2);
			c.unclip();
			c.text("Real size", bx + (box - Canvas.width("Real size", 11, true)) / 2, mid - 44 + box + 11, 11, true, TEXT, true);
		}));
		float d = 32, gap = 9;
		Place[] all = Place.values();
		for (Place p : all) add(new PlaceButton(wide - SIDE - 4 - (all.length - p.ordinal()) * (d + gap) + gap, heroHeight() - d - 11, d, p));
	}

	private void library(float x, float y, float w, float bottom) {
		float h = 34, sw = 226, gw = w - sw - 12;
		Presets.Group[] groups = Presets.Group.values();
		List<String> labels = new ArrayList<>();
		labels.add("All");
		for (Presets.Group g : groups) labels.add(g.label);
		float use = Math.min(gw, Segments.widthOf(labels, 12.5f, 16));
		add(new Drawing(this, x, y, use, h, c -> c.round(Style.SOFT, x, y, use, h, h / 2)));
		add(new Segments(this, x, y, use, h, "Groups", labels, 12.5f, 16, GROUP_PILL, () -> filter == null ? 0 : filter.ordinal() + 1, i -> {
			filter = i == 0 ? null : groups[i - 1];
			scroll = 0;
			reveal = i == 0;
			refresh();
		}));
		CrosshairGrid g = new CrosshairGrid(this, x, y + h + 5, w, bottom - y - h - 6, filter, query);
		add(new Field(this, x + w - sw, y, sw, h, "search", "Search", "Search " + Presets.allWithCustom().size() + " crosshairs", query, text -> {
			if (text.equals(query)) return;
			query = text;
			g.fill(text);
			g.scrollTo(0, true);
		}));
		grid = add(g);
		if (reveal) g.revealSelected(true);
		else g.scrollTo(scroll, true);
		reveal = false;
	}

	// ------------------------------------------------------------------ used by the pages

	/** Where the content of the panel ends. */
	float pageBottom() {
		return high - 36;
	}

	/** The player edited the look: it is not a preset any more. */
	static void edited() {
		CmConfig c = CmConfig.get();
		c.preset = "custom";
		c.enabled = true;
		CmConfig.changed();
	}

	/** Same, for the settings of the Shape page. */
	static void shapeEdited() {
		CmConfig.get().mode = "shape";
		edited();
	}

	static String designName() {
		CmConfig c = CmConfig.get();
		if (!c.enabled) return "Vanilla";
		Presets.Preset p = Presets.byId(c.preset);
		return p != null ? p.name() : "Your design";
	}

	private void saveDesign() {
		try {
			CmConfig c = CmConfig.get();
			c.preset = CustomCrosshairs.save(c);
			c.enabled = true;
			CmConfig.changed();
			filter = null;
			query = "";
			reveal = true;
			toast("Saved as " + designName());
		} catch (Exception e) {
			toast("Could not save: " + e.getMessage());
		}
		refresh();
	}

	void delete(Presets.Preset p) {
		try {
			if (CustomCrosshairs.delete(p.id())) toast("Deleted " + p.name());
			// the look stays, so it can be saved again
			if (CmConfig.get().preset.equals(p.id())) CmConfig.get().preset = "custom";
			CmConfig.changed();
		} catch (Exception e) {
			toast("Could not delete: " + e.getMessage());
		}
		refresh();
	}

	/** A random crosshair of the ones that are shown, or of all. */
	private void surprise() {
		List<Presets.Preset> from = grid != null && !grid.shown().isEmpty() ? grid.shown() : Presets.all();
		Presets.apply(from.get(ThreadLocalRandom.current().nextInt(from.size())));
		if (grid != null) grid.revealSelected(false);
		else refresh();
	}

	// ------------------------------------------------------------------ undo

	@Override
	protected void frame() {
		if (grid != null) scroll = grid.offset();
	}

	@Override
	public void tick() {
		super.tick();
		if (CmConfig.revision() != seenRevision) {
			seenRevision = CmConfig.revision();
			quietTicks = 0;
		} else if (++quietTicks == 6) {
			remember();
		}
	}

	/** Adds the current look to the undo list, if it is new. */
	private void remember() {
		String now = CmConfig.get().snapshot();
		if (now.equals(history.get(position))) return;
		while (history.size() > position + 1) history.remove(history.size() - 1);
		history.add(now);
		if (history.size() > 100) history.remove(0);
		position = history.size() - 1;
	}

	private void travel(int direction) {
		remember();
		int to = position + direction;
		if (to < 0 || to >= history.size()) return;
		position = to;
		CmConfig.restore(history.get(position));
		seenRevision = CmConfig.revision();
		refresh();
	}

	@Override
	public void onClose() {
		CmConfig.save();
		Compat.setScreen(parent);
	}

	// ------------------------------------------------------------------ widgets of the frame

	/** The crosshair exactly as big as it will be on the screen. */
	private void realSize(Canvas c, float x, float y) {
		CmConfig look = CmConfig.get();
		double guiScale = (double) Minecraft.getInstance().getWindow().getGuiScale();
		int cell = Math.max(1, (int) Math.round(guiScale * (look.enabled ? look.size : 100) / 100.0));
		CmConfig shown = look.enabled ? look : Crosshairs.VANILLA;
		CrosshairHud.draw(c.pixels(), CrosshairHud.raster(shown, 0), c.px(x) - cell / 2, c.px(y) - cell / 2, cell, shown.color, shown, -1);
	}

	/** The crosshair enlarged on the landscape. */
	private final class Preview extends Glass {
		Preview(float x, float y, float w, float h) {
			super(CrosshairScreen.this, x, y, w, h, "Preview");
		}

		@Override
		protected void activate() {
			CrosshairHud.showHitMarker();
		}

		@Override
		protected boolean silent() {
			return true;
		}

		@Override
		protected void draw(Canvas c) {
			CmConfig look = CmConfig.get();
			Painter p = c.pixels();
			int cx = c.px(x + w / 2), cy = c.px(y + h / 2 - 6);
			CmConfig shown = look.enabled ? look : Crosshairs.VANILLA;
			long hitAge = CrosshairHud.hitAge();
			if (hitAge >= CrosshairHud.HIT_MARKER_MS || !look.hitMarker || !look.enabled) hitAge = -1;
			boolean aim = look.enabled && look.targetColorEnabled && hover();
			// the gap opens and closes to show what "dynamic" means
			boolean moving = look.enabled && look.dynamicGap;
			int extra = moving ? (int) Math.round(1.5 - 1.5 * Math.cos(System.currentTimeMillis() / 320.0)) : 0;
			CrosshairRaster still = CrosshairHud.raster(shown, 0);
			CrosshairRaster r = extra == 0 ? still : CrosshairRaster.build(shown, extra);
			int cell = Math.max(1, Math.min(c.px(9), c.px(Math.min(w, h) * 0.86f) / (still.size + (moving ? 6 : 0))));
			CrosshairHud.draw(p, r, cx - cell / 2, cy - cell / 2, cell, aim ? shown.targetColor : shown.color, !aim, shown, hitAge);
			if (hover() && look.enabled && (look.targetColorEnabled || look.hitMarker)) {
				screen.tip(look.hitMarker ? "Click to see the hit marker" : "This is the aim color", x + w / 2, y + h - 4, y + h);
			}
		}
	}

	private final class PlaceButton extends Glass {
		private final Place target;
		private float lit;

		PlaceButton(float x, float y, float size, Place target) {
			super(CrosshairScreen.this, x, y, size, size, "Background: " + target.label);
			this.target = target;
			this.lit = place == target ? 1 : 0;
			tip(target.label);
		}

		@Override
		protected void activate() {
			place = target;
		}

		@Override
		protected void draw(Canvas c) {
			lit = approach(lit, place == target ? 1 : 0, 16);
			c.card(gallery, target.picture(), x, y, w, h, w / 2, false);
			c.alpha(Math.max(hot, keyboard() ? 1 : 0));
			c.round(Style.FRAME_HOT, x, y, w, h, w / 2);
			c.alpha(lit);
			c.round(Style.FRAME, x, y, w, h, w / 2);
			c.alpha(1);
		}
	}

	/** Mod on / off. */
	private final class PowerSwitch extends Glass {
		private float knob = CmConfig.get().enabled ? 1 : 0;

		PowerSwitch(float x, float y, float w, float h) {
			super(CrosshairScreen.this, x, y, w, h, "Custom crosshair");
			tip("Use your crosshair. Off shows the normal Minecraft one.");
		}

		@Override
		protected void activate() {
			CmConfig c = CmConfig.get();
			c.enabled = !c.enabled;
			CmConfig.changed();
			toast(c.enabled ? "Your crosshair is on" : "Vanilla crosshair");
		}

		@Override
		protected void draw(Canvas c) {
			boolean on = CmConfig.get().enabled;
			knob = approach(knob, on ? 1 : 0, 18);
			c.alpha(Math.max(hot, keyboard() ? 1 : 0));
			c.round(Style.HOVER, x, y, w, h, h / 2);
			c.alpha(1);
			c.text(on ? "It is on" : "It is off", x + 18, y + h / 2, 13, true, on ? WHITE : MUTED);
			Toggle.paint(c, x + w - 11 - Toggle.W, y + h / 2 - Toggle.H / 2, Toggle.W, Toggle.H, knob, 0, 1);
		}
	}
}

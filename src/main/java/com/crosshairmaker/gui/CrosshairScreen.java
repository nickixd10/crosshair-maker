package com.crosshairmaker.gui;

import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.CrosshairRaster;
import com.crosshairmaker.render.Painter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The crosshair editor: tabs along the top, the settings of the open tab on the left and a live
 * preview on the right. Everything is drawn with vanilla widgets, plus a few "canvas" buttons
 * that paint their own picture.
 */
public class CrosshairScreen extends ScreenBase {
	private static final int PANEL_WIDTH = 310;
	private static final int PANEL_HEIGHT = 238;
	private static final int COLUMN = 150;
	private static final int HALF = 74;
	private static final int ROW = 22;

	enum Tab {
		PRESETS("Presets"), SHAPE("Shape"), COLORS("Colors"), PIXELS("Pixel Art"), EXTRAS("Extras");

		final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	enum ColorSlot {
		MAIN("Color", "The crosshair color"),
		OUTLINE("Edge", "The outline color"),
		TARGET("Aim", "Color while aiming at a mob or player"),
		HIT("Hit", "Hit marker color");

		final String label;
		final String tooltip;

		ColorSlot(String label, String tooltip) {
			this.label = label;
			this.tooltip = tooltip;
		}
	}

	enum Backdrop {
		SKY("Sky"), CAVE("Cave"), SNOW("Snow"), NETHER("Nether");

		final String label;

		Backdrop(String label) {
			this.label = label;
		}
	}

	private static final int[] SWATCHES = {
		0xFFFFFFFF, 0xFF000000, 0xFFFF4040, 0xFFFFE040, 0xFF40FF60, 0xFF40F0FF, 0xFF4F7BFF, 0xFFFF55FF
	};

	// remembered while the game runs
	private static Tab tab = Tab.PRESETS;

	/** Opens the editor on a tab (0 = Presets ... 4 = Extras). */
	public static CrosshairScreen onTab(Screen parent, int index) {
		tab = Tab.values()[index];
		return new CrosshairScreen(parent);
	}
	private static ColorSlot colorSlot = ColorSlot.MAIN;
	private static Backdrop backdrop = Backdrop.SKY;
	private static int mirror = 1; // 0 off, 1 left-right, 2 four-way
	private static int presetPage;

	private final Screen parent;
	private final Map<String, CrosshairRaster> presetRasters = new HashMap<>();
	private String status = "";
	private int left;
	private int top;

	// color tab widgets that update each other
	private final IntSlider[] rgbaSliders = new IntSlider[4];
	private EditBox hexBox;
	private boolean syncing;

	public CrosshairScreen(Screen parent) {
		super(Component.literal("Crosshair Maker"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		left = (this.width - PANEL_WIDTH) / 2;
		top = Math.max(2, (this.height - PANEL_HEIGHT) / 2);
		CmConfig c = CmConfig.get();

		addRenderableWidget(new Label(left, top + 2, PANEL_WIDTH, 12, p -> {
			String t = "Crosshair Maker";
			p.text(t, left + (PANEL_WIDTH - p.textWidth(t)) / 2, top + 4, 0xFFFFFFFF);
		}));

		// tabs
		int tabWidth = 60;
		for (int i = 0; i < Tab.values().length; i++) {
			Tab t = Tab.values()[i];
			Button b = Button.builder(Component.literal(t.label), x -> {
				tab = t;
				rebuildWidgets();
			}).bounds(left + 1 + i * (tabWidth + 2), top + 16, tabWidth, 20).build();
			b.active = t != tab;
			addRenderableWidget(b);
		}

		int y0 = top + 42;
		switch (tab) {
			case PRESETS -> initPresets(y0);
			case SHAPE -> initShape(c, y0);
			case COLORS -> initColors(c, y0);
			case PIXELS -> initPixels(c, y0);
			case EXTRAS -> initExtras(c, y0);
		}

		// live preview
		int px = left + COLUMN + 10;
		Preview preview = new Preview(px, y0, COLUMN, 146);
		preview.setTooltip(Tooltip.create(Component.literal("Live preview (zoomed in).\nClick: show the hit marker.\nHover: the aim color, if it is on.")));
		addRenderableWidget(preview);
		addRenderableWidget(Button.builder(Component.literal("Background: " + backdrop.label), b -> {
			backdrop = Backdrop.values()[(backdrop.ordinal() + 1) % Backdrop.values().length];
			b.setMessage(Component.literal("Background: " + backdrop.label));
		}).bounds(px, y0 + 150, COLUMN, 20).build());

		// bottom row
		int by = top + PANEL_HEIGHT - 22;
		addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
			CmConfig.reset();
			status = "Reset to the default crosshair.";
			rebuildWidgets();
		}).bounds(left, by, HALF, 20).tooltip(Tooltip.create(Component.literal("Go back to the default crosshair."))).build());
		addRenderableWidget(Button.builder(Component.literal(c.enabled ? "Mod: ON" : "Mod: OFF").withStyle(c.enabled ? ChatFormatting.GREEN : ChatFormatting.RED), b -> {
			c.enabled = !c.enabled;
			changed();
			rebuildWidgets();
		}).bounds(left + HALF + 2, by, HALF, 20).tooltip(Tooltip.create(Component.literal("OFF shows the normal Minecraft crosshair."))).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(px, by, COLUMN, 20).build());
	}

	// ------------------------------------------------------------------ tabs

	private void initPresets(int y0) {
		List<Presets.Preset> all = Presets.allWithCustom();
		int size = 28, cols = 5, perPage = cols * 4;
		int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
		presetPage = Math.max(0, Math.min(presetPage, pages - 1));
		for (int i = presetPage * perPage; i < Math.min(all.size(), (presetPage + 1) * perPage); i++) {
			Presets.Preset p = all.get(i);
			int slot = i - presetPage * perPage;
			int x = left + (slot % cols) * (size + 2) + 1;
			int y = y0 + (slot / cols) * (size + 2);
			PresetTile tile = new PresetTile(x, y, size, p);
			String tip = p.isVanilla() ? "Vanilla\nThe normal Minecraft crosshair"
				: p.id().startsWith(CustomCrosshairs.ID_PREFIX) ? p.name() + "\nYour crosshair (" + p.id().substring(CustomCrosshairs.ID_PREFIX.length()) + ")"
				: p.name();
			tile.setTooltip(Tooltip.create(Component.literal(tip)));
			addRenderableWidget(tile);
		}
		int y = y0 + 4 * (size + 2) + 2;
		final int pageCount = pages;
		Button prev = Button.builder(Component.literal("<"), b -> {
			presetPage--;
			rebuildWidgets();
		}).bounds(left, y, 20, 20).tooltip(Tooltip.create(Component.literal("Page " + (presetPage + 1) + " of " + pages))).build();
		prev.active = presetPage > 0;
		addRenderableWidget(prev);
		addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
			try {
				CmConfig c = CmConfig.get();
				c.preset = CustomCrosshairs.save(c);
				changed();
				presetPage = pageCount; // jump to the last page, where the new tile is
				status = "Saved as " + c.preset.substring(CustomCrosshairs.ID_PREFIX.length());
			} catch (Exception e) {
				status = "Could not save: " + e.getMessage();
			}
			rebuildWidgets();
		}).bounds(left + 22, y, 52, 20).tooltip(Tooltip.create(Component.literal(
			"Save your current crosshair as a new tile.\nSaved in config/crosshairmaker/crosshairs"))).build());
		Button delete = Button.builder(Component.literal("Delete"), b -> {
			try {
				String id = CmConfig.get().preset;
				if (CustomCrosshairs.delete(id)) status = "Deleted " + id.substring(CustomCrosshairs.ID_PREFIX.length());
				CmConfig.get().preset = "custom";
				changed();
			} catch (Exception e) {
				status = "Could not delete: " + e.getMessage();
			}
			rebuildWidgets();
		}).bounds(left + 76, y, 52, 20).tooltip(Tooltip.create(Component.literal("Delete the selected saved crosshair.\n(Your .png images are never deleted.)"))).build();
		delete.active = CustomCrosshairs.isDeletable(CmConfig.get().preset);
		addRenderableWidget(delete);
		Button next = Button.builder(Component.literal(">"), b -> {
			presetPage++;
			rebuildWidgets();
		}).bounds(left + 130, y, 20, 20).tooltip(Tooltip.create(Component.literal("Page " + (presetPage + 1) + " of " + pages))).build();
		next.active = presetPage < pages - 1;
		addRenderableWidget(next);
	}

	private void initShape(CmConfig c, int y0) {
		int x2 = left + HALF + 2;
		String style = switch (c.mode) {
			case "pixels" -> "Pixel art";
			case "image" -> "Image";
			default -> "Shape";
		};
		addRenderableWidget(Button.builder(Component.literal("Style: " + style), b -> {
			c.mode = "shape".equals(c.mode) ? "pixels" : "shape";
			changed();
			rebuildWidgets();
		}).bounds(left, y0, HALF, 20).tooltip(Tooltip.create(Component.literal(
			"Shape: built from the settings below.\nPixel art: drawn in the Pixel Art tab.\nImage: one of your own .png files."))).build());
		addRenderableWidget(sizeSlider(c, x2, y0, HALF));

		String[] names = {"Up", "Down", "Left", "Right"};
		for (int i = 0; i < 4; i++) {
			final int arm = i;
			boolean on = arm(c, arm);
			addRenderableWidget(Button.builder(Component.literal(names[i]).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY), b -> {
				setArm(c, arm, !arm(c, arm));
				shapeChanged(c);
				rebuildWidgets();
			}).bounds(left + i * 38, y0 + ROW, 36, 20).tooltip(Tooltip.create(Component.literal("Show the " + names[i].toLowerCase(Locale.ROOT) + " arm"))).build());
		}

		int y = y0 + ROW * 2;
		addRenderableWidget(new IntSlider(left, y, HALF, "Length", 0, 20, c.armLength, String::valueOf, v -> {
			c.armLength = v;
			shapeChanged(c);
		}));
		addRenderableWidget(new IntSlider(x2, y, HALF, "Gap", 0, 15, c.gap, String::valueOf, v -> {
			c.gap = v;
			shapeChanged(c);
		}));
		y += ROW;
		addRenderableWidget(new IntSlider(left, y, HALF, "Thickness", 1, 6, c.thickness, String::valueOf, v -> {
			c.thickness = v;
			shapeChanged(c);
		}));
		addRenderableWidget(Button.builder(Component.literal(c.diagonal ? "Arms: X" : "Arms: +"), b -> {
			c.diagonal = !c.diagonal;
			shapeChanged(c);
			rebuildWidgets();
		}).bounds(x2, y, HALF, 20).tooltip(Tooltip.create(Component.literal("+ : straight arms\nX : diagonal arms"))).build());
		y += ROW;
		addRenderableWidget(toggle(left, y, HALF, "Dot", c.dot, "A dot in the middle", v -> c.dot = v));
		addRenderableWidget(new IntSlider(x2, y, HALF, "Dot size", 1, 6, c.dotSize, String::valueOf, v -> {
			c.dotSize = v;
			shapeChanged(c);
		}));
		y += ROW;
		addRenderableWidget(toggle(left, y, HALF, "Circle", c.circle, "A ring around the center", v -> c.circle = v));
		addRenderableWidget(new IntSlider(x2, y, HALF, "Radius", 2, 20, c.circleRadius, String::valueOf, v -> {
			c.circleRadius = v;
			shapeChanged(c);
		}));
		y += ROW;
		addRenderableWidget(new IntSlider(left, y, HALF, "Ring width", 1, 4, c.circleThickness, String::valueOf, v -> {
			c.circleThickness = v;
			shapeChanged(c);
		}));
		addRenderableWidget(new IntSlider(x2, y, HALF, "Outline", 0, 3, c.outline, v -> v == 0 ? "Off" : String.valueOf(v), v -> {
			c.outline = v;
			custom(c);
		}));
	}

	private void initColors(CmConfig c, int y0) {
		ColorSlot[] slots = ColorSlot.values();
		for (int i = 0; i < slots.length; i++) {
			ColorSlot s = slots[i];
			Button b = Button.builder(Component.literal(s.label), x -> {
				colorSlot = s;
				rebuildWidgets();
			}).bounds(left + i * 38, y0, 36, 20).tooltip(Tooltip.create(Component.literal(s.tooltip))).build();
			b.active = s != colorSlot;
			addRenderableWidget(b);
		}
		for (int i = 0; i < SWATCHES.length; i++) {
			int color = SWATCHES[i];
			Swatch sw = new Swatch(left + i * 19, y0 + ROW, color);
			sw.setTooltip(Tooltip.create(Component.literal(hex(color))));
			addRenderableWidget(sw);
		}
		int argb = slotColor(c);
		String[] names = {"Red", "Green", "Blue", "Opacity"};
		int[] shifts = {16, 8, 0, 24};
		for (int i = 0; i < 4; i++) {
			final int shift = shifts[i];
			IntFunction<String> fmt = shift == 24 ? v -> Math.round(v * 100 / 255f) + "%" : String::valueOf;
			IntSlider s = new IntSlider(left, y0 + ROW * (2 + i), COLUMN, names[i], 0, 255, (argb >>> shift) & 0xFF, fmt, v -> {
				int cur = slotColor(c);
				setSlotColor(c, (cur & ~(0xFF << shift)) | (v << shift));
				syncHex();
			});
			rgbaSliders[i] = s;
			addRenderableWidget(s);
		}
		int y = y0 + ROW * 6;
		hexBox = new EditBox(this.font, left + 1, y + 1, HALF - 2, 18, Component.literal("Hex color"));
		hexBox.setMaxLength(9);
		hexBox.setValue(hex(argb));
		hexBox.setTooltip(Tooltip.create(Component.literal("Type a color like #FF8800")));
		hexBox.setResponder(text -> {
			if (syncing) return;
			Integer rgb = parseHex(text);
			if (rgb != null) {
				setSlotColor(c, (slotColor(c) & 0xFF000000) | rgb);
				syncSliders();
			}
		});
		addRenderableWidget(hexBox);
		int x2 = left + HALF + 2;
		switch (colorSlot) {
			case MAIN -> addRenderableWidget(Button.builder(Component.literal("Swap edge"), b -> {
				int main = c.color;
				c.color = c.outlineColor;
				c.outlineColor = main;
				custom(c);
				rebuildWidgets();
			}).bounds(x2, y, HALF, 20).tooltip(Tooltip.create(Component.literal("Swap the crosshair and outline colors"))).build());
			case OUTLINE -> addRenderableWidget(new IntSlider(x2, y, HALF, "Outline", 0, 3, c.outline, v -> v == 0 ? "Off" : String.valueOf(v), v -> {
				c.outline = v;
				custom(c);
			}));
			case TARGET -> addRenderableWidget(toggle(x2, y, HALF, "Aim", c.targetColorEnabled,
				"Change color while aiming at a mob or player", v -> c.targetColorEnabled = v));
			case HIT -> addRenderableWidget(toggle(x2, y, HALF, "Marker", c.hitMarker,
				"Show a hit marker when you hit something", v -> c.hitMarker = v));
		}
	}

	private void initPixels(CmConfig c, int y0) {
		int cell = 8;
		int gridSize = CmConfig.GRID * cell + 2;
		PixelGrid grid = new PixelGrid(left + (COLUMN - gridSize) / 2, y0, gridSize, cell);
		grid.setTooltip(Tooltip.create(Component.literal("Click a square to switch it on or off.")));
		addRenderableWidget(grid);
		int y = y0 + gridSize + 4;
		addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
			c.pixels = CmConfig.emptyPixels();
			pixelsChanged(c);
		}).bounds(left, y, 40, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Copy shape"), b -> {
			CmConfig shape = c.copy();
			shape.mode = "shape";
			shape.outline = 0;
			CrosshairRaster r = CrosshairRaster.build(shape, 0);
			int h = CmConfig.GRID / 2;
			for (int py = 0; py < CmConfig.GRID; py++)
				for (int px = 0; px < CmConfig.GRID; px++)
					c.setPixel(px, py, r.at(px - h, py - h) == CrosshairRaster.MAIN);
			pixelsChanged(c);
		}).bounds(left + 42, y, 66, 20).tooltip(Tooltip.create(Component.literal("Start from the crosshair of the Shape tab."))).build());
		addRenderableWidget(Button.builder(Component.literal("Invert"), b -> {
			for (int py = 0; py < CmConfig.GRID; py++)
				for (int px = 0; px < CmConfig.GRID; px++)
					c.setPixel(px, py, !c.pixel(px, py));
			pixelsChanged(c);
		}).bounds(left + 110, y, 40, 20).build());
		String[] mirrors = {"Mirror: Off", "Mirror: Left-Right", "Mirror: 4-way"};
		addRenderableWidget(Button.builder(Component.literal(mirrors[mirror]), b -> {
			mirror = (mirror + 1) % 3;
			b.setMessage(Component.literal(mirrors[mirror]));
		}).bounds(left, y + ROW, COLUMN, 20).tooltip(Tooltip.create(Component.literal("Paint both sides at once."))).build());
	}

	private void initExtras(CmConfig c, int y0) {
		int y = y0;
		addRenderableWidget(sizeSlider(c, left, y, COLUMN));
		y += ROW;
		addRenderableWidget(toggle(left, y, COLUMN, "Dynamic gap", c.dynamicGap,
			"The arms move apart while you walk, sprint or jump", v -> c.dynamicGap = v));
		y += ROW;
		addRenderableWidget(toggle(left, y, COLUMN, "Hit marker", c.hitMarker,
			"Show an X for a moment when you hit a mob or player", v -> c.hitMarker = v));
		y += ROW;
		addRenderableWidget(toggle(left, y, COLUMN, "Aim color", c.targetColorEnabled,
			"Change color while aiming at a mob or player (set it in Colors > Aim)", v -> c.targetColorEnabled = v));
		y += ROW;
		addRenderableWidget(Button.builder(Component.literal("Copy code"), b -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(c.toCode());
			status = "Code copied to the clipboard!";
		}).bounds(left, y, HALF, 20).tooltip(Tooltip.create(Component.literal("Copy a code of this crosshair to share it."))).build());
		addRenderableWidget(Button.builder(Component.literal("Paste code"), b -> {
			CmConfig pasted = CmConfig.fromCode(Minecraft.getInstance().keyboardHandler.getClipboard());
			if (pasted == null) {
				status = "No crosshair code in the clipboard.";
			} else {
				c.copyLookFrom(pasted);
				c.enabled = true;
				changed();
				status = "Crosshair pasted!";
				rebuildWidgets();
			}
		}).bounds(left + HALF + 2, y, HALF, 20).tooltip(Tooltip.create(Component.literal("Load a crosshair code from the clipboard."))).build());
		y += ROW;
		addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> {
			CustomCrosshairs.reload();
			Compat.openFolder(CustomCrosshairs.folder());
		}).bounds(left, y, HALF, 20).tooltip(Tooltip.create(Component.literal(
			"Put your own .png crosshairs here (up to 64 x 64, transparent background), then press Reload."))).build());
		addRenderableWidget(Button.builder(Component.literal("Reload"), b -> {
			CustomCrosshairs.reload();
			status = CustomCrosshairs.list().size() + " own crosshair(s) found.";
			changed();
		}).bounds(left + HALF + 2, y, HALF, 20).tooltip(Tooltip.create(Component.literal("Look for new files in the crosshairs folder."))).build());
		y += ROW;
		addRenderableWidget(new Label(left, y, COLUMN, 30, p -> {
			p.text(status, left, y0 + ROW * 6 + 2, 0xFFFFFF80);
			p.text("Command: /crosshair", left, y0 + ROW * 6 + 14, 0xFFA0A0A0);
		}));
	}

	// ------------------------------------------------------------------ helpers

	private Button toggle(int x, int y, int w, String name, boolean value, String tooltip, java.util.function.Consumer<Boolean> setter) {
		return Button.builder(onOff(name, value), b -> {
			setter.accept(!value);
			custom(CmConfig.get());
			rebuildWidgets();
		}).bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal(tooltip))).build();
	}

	private static Component onOff(String name, boolean on) {
		return Component.literal(name + ": ").append(Component.literal(on ? "ON" : "OFF").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	private static IntSlider sizeSlider(CmConfig c, int x, int y, int w) {
		IntSlider s = new IntSlider(x, y, w, "Size", CmConfig.MIN_SIZE / 25, CmConfig.MAX_SIZE / 25, Math.round(c.size / 25f),
			v -> (v * 25) + "%", v -> {
				c.size = v * 25;
				changed();
			});
		s.setTooltip(Tooltip.create(Component.literal("Make the crosshair smaller or bigger.\n100% = normal (follows your GUI scale).")));
		return s;
	}

	private static boolean arm(CmConfig c, int i) {
		return switch (i) {
			case 0 -> c.armTop;
			case 1 -> c.armBottom;
			case 2 -> c.armLeft;
			default -> c.armRight;
		};
	}

	private static void setArm(CmConfig c, int i, boolean v) {
		switch (i) {
			case 0 -> c.armTop = v;
			case 1 -> c.armBottom = v;
			case 2 -> c.armLeft = v;
			default -> c.armRight = v;
		}
	}

	private static void changed() {
		CmConfig.changed();
	}

	/** The user edited the look: it is not a preset any more. */
	private static void custom(CmConfig c) {
		c.preset = "custom";
		c.enabled = true;
		changed();
	}

	private static void shapeChanged(CmConfig c) {
		c.mode = "shape";
		custom(c);
	}

	private static void pixelsChanged(CmConfig c) {
		c.mode = "pixels";
		custom(c);
	}

	private static int slotColor(CmConfig c) {
		return switch (colorSlot) {
			case MAIN -> c.color;
			case OUTLINE -> c.outlineColor;
			case TARGET -> c.targetColor;
			case HIT -> c.hitMarkerColor;
		};
	}

	private static void setSlotColor(CmConfig c, int argb) {
		switch (colorSlot) {
			case MAIN -> c.color = argb;
			case OUTLINE -> c.outlineColor = argb;
			case TARGET -> {
				c.targetColor = argb;
				c.targetColorEnabled = true;
			}
			case HIT -> {
				c.hitMarkerColor = argb;
				c.hitMarker = true;
			}
		}
		custom(c);
	}

	private void syncHex() {
		if (hexBox == null) return;
		syncing = true;
		hexBox.setValue(hex(slotColor(CmConfig.get())));
		syncing = false;
	}

	private void syncSliders() {
		int argb = slotColor(CmConfig.get());
		int[] shifts = {16, 8, 0, 24};
		for (int i = 0; i < 4; i++) if (rgbaSliders[i] != null) rgbaSliders[i].set((argb >>> shifts[i]) & 0xFF);
	}

	static String hex(int argb) {
		return String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
	}

	static Integer parseHex(String text) {
		String t = text.trim();
		if (t.startsWith("#")) t = t.substring(1);
		if (t.length() != 6) return null;
		try {
			return Integer.parseInt(t, 16);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	@Override
	public void onClose() {
		CmConfig.save();
		Compat.setScreen(parent);
	}

	// ------------------------------------------------------------------ painting

	/** Draws a crosshair scaled to fit a box, centered on (cx, cy). */
	private static void paintCrosshair(Painter p, CrosshairRaster r, int cx, int cy, int box, int maxCell, CmConfig c, int mainColor, long hitAge) {
		int cell = Math.max(1, Math.min(maxCell, box / r.size));
		CrosshairHud.draw(p, r, cx, cy, cell, mainColor, c, hitAge);
	}

	private static void paintBackdrop(Painter p, int x, int y, int w, int h) {
		switch (backdrop) {
			case SKY -> {
				int horizon = y + h * 3 / 5;
				int[] sky = {0xFF6E9BFF, 0xFF7BA7FF, 0xFF8AB3FF, 0xFF99BEFF, 0xFFA8C9FF};
				int band = Math.max(1, (horizon - y) / sky.length + 1);
				for (int i = 0; i < sky.length; i++) p.fill(x, y + i * band, x + w, Math.min(horizon, y + (i + 1) * band), sky[i]);
				p.fill(x, horizon, x + w, horizon + 3, 0xFF5FA83A);
				p.fill(x, horizon + 3, x + w, y + h, 0xFF866043);
				for (int i = 0; i < w; i += 12) p.fill(x + i, horizon + 3, x + i + 6, horizon + 5, 0xFF5FA83A);
			}
			case CAVE -> {
				p.fill(x, y, x + w, y + h, 0xFF4A4A4A);
				for (int i = 0; i < w; i += 16)
					for (int j = (i / 16) % 2 * 8; j < h; j += 16) p.fill(x + i, y + j, x + Math.min(w, i + 8), y + Math.min(h, j + 8), 0xFF555555);
			}
			case SNOW -> {
				p.fill(x, y, x + w, y + h, 0xFFF2F6FF);
				p.fill(x, y + h * 2 / 3, x + w, y + h, 0xFFDDE6F2);
			}
			case NETHER -> {
				p.fill(x, y, x + w, y + h, 0xFF6E2222);
				p.fill(x, y + h * 2 / 3, x + w, y + h, 0xFFFF7A1A);
			}
		}
	}

	/** Non-clickable text or decoration. */
	private static final class Label extends CanvasButton {
		private final java.util.function.Consumer<Painter> painter;

		Label(int x, int y, int w, int h, java.util.function.Consumer<Painter> painter) {
			super(x, y, w, h, Component.empty(), false, b -> {
			});
			this.painter = painter;
			this.active = false;
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			painter.accept(p);
		}
	}

	/** The big live preview. */
	private final class Preview extends CanvasButton {
		Preview(int x, int y, int w, int h) {
			super(x, y, w, h, Component.literal("Preview"), false, b -> CrosshairHud.showHitMarker());
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), w = getWidth(), h = getHeight();
			p.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
			paintBackdrop(p, x, y, w, h);
			CmConfig c = CmConfig.get();
			int cx = x + w / 2, cy = y + h / 2;
			long hitAge = CrosshairHud.hitAge();
			if (hitAge >= CrosshairHud.HIT_MARKER_MS) hitAge = -1;
			if (!c.enabled) {
				// a stand-in for the vanilla crosshair
				int s = 4;
				p.fill(cx - s / 2, cy - 7 * s - s / 2, cx + s - s / 2, cy + 8 * s - s / 2, 0xFFE0E0E0);
				p.fill(cx - 7 * s - s / 2, cy - s / 2, cx + 8 * s - s / 2, cy + s - s / 2, 0xFFE0E0E0);
				p.text("Vanilla crosshair", x + 4, y + h - 12, 0xFFFFFFFF);
				return;
			}
			boolean aim = c.targetColorEnabled && contains(mouseX, mouseY);
			CrosshairRaster r = CrosshairHud.raster(c, 0);
			int cell = Math.max(1, Math.min(8, (Math.min(w, h) - 16) / r.size));
			CrosshairHud.draw(p, r, cx, cy, cell, aim ? c.targetColor : c.color, !aim, c, hitAge);
			if (c.size != 100) p.text("Size " + c.size + "%", x + 4, y + 4, 0xFFFFFFFF);
			p.text(cell + "x", x + w - 4 - p.textWidth(cell + "x"), y + h - 12, 0xFFFFFFFF);
			if (aim) p.text("Aim color", x + 4, y + h - 12, 0xFFFFFFFF);
		}
	}

	private final class PresetTile extends CanvasButton {
		private final Presets.Preset preset;

		PresetTile(int x, int y, int size, Presets.Preset preset) {
			super(x, y, size, size, Component.literal(preset.name()), true, b -> {
				Presets.apply(preset);
				CmConfig.changed();
			});
			this.preset = preset;
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), s = getWidth();
			CmConfig c = CmConfig.get();
			boolean selected = preset.isVanilla() ? !c.enabled : c.enabled && preset.id().equals(c.preset);
			p.fill(x + 3, y + 3, x + s - 3, y + s - 3, 0xFF2B2B2B);
			int cx = x + s / 2, cy = y + s / 2;
			if (preset.isVanilla()) {
				p.fill(cx, cy - 7, cx + 1, cy + 8, 0xFFE0E0E0);
				p.fill(cx - 7, cy, cx + 8, cy + 1, 0xFFE0E0E0);
			} else {
				CrosshairRaster r = presetRasters.computeIfAbsent(preset.id(), id -> CrosshairRaster.build(preset.look(), 0));
				paintCrosshair(p, r, cx, cy, s - 8, 3, preset.look(), preset.look().color, -1);
			}
			if (selected) {
				int col = 0xFFFFD84A;
				p.fill(x, y, x + s, y + 1, col);
				p.fill(x, y + s - 1, x + s, y + s, col);
				p.fill(x, y, x + 1, y + s, col);
				p.fill(x + s - 1, y, x + s, y + s, col);
			}
		}
	}

	private final class Swatch extends CanvasButton {
		private final int color;

		Swatch(int x, int y, int color) {
			super(x, y, 17, 20, Component.literal(hex(color)), true, b -> ((Swatch) b).pick());
			this.color = color;
		}

		void pick() {
			CmConfig c = CmConfig.get();
			setSlotColor(c, (slotColor(c) & 0xFF000000) | (color & 0xFFFFFF));
			syncSliders();
			syncHex();
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY();
			p.fill(x + 3, y + 3, x + getWidth() - 3, y + getHeight() - 3, 0xFF000000);
			p.fill(x + 4, y + 4, x + getWidth() - 4, y + getHeight() - 4, color);
			if ((slotColor(CmConfig.get()) & 0xFFFFFF) == (color & 0xFFFFFF)) {
				p.fill(x + 1, y + getHeight() - 2, x + getWidth() - 1, y + getHeight() - 1, 0xFFFFD84A);
			}
		}
	}

	private final class PixelGrid extends CanvasButton {
		private final int cell;
		private int lastMouseX = -1, lastMouseY = -1;

		PixelGrid(int x, int y, int size, int cell) {
			super(x, y, size, size, Component.literal("Pixel grid"), false, b -> ((PixelGrid) b).click());
			this.cell = cell;
		}

		private int cellAt(int mouse, int origin) {
			int v = (mouse - origin - 1) / cell;
			return mouse - origin - 1 < 0 ? -1 : v;
		}

		void click() {
			int gx = cellAt(lastMouseX, getX()), gy = cellAt(lastMouseY, getY());
			int n = CmConfig.GRID;
			if (gx < 0 || gy < 0 || gx >= n || gy >= n) return;
			CmConfig c = CmConfig.get();
			boolean on = !c.pixel(gx, gy);
			c.setPixel(gx, gy, on);
			if (mirror >= 1) c.setPixel(n - 1 - gx, gy, on);
			if (mirror == 2) {
				c.setPixel(gx, n - 1 - gy, on);
				c.setPixel(n - 1 - gx, n - 1 - gy, on);
			}
			pixelsChanged(c);
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			lastMouseX = mouseX;
			lastMouseY = mouseY;
			CmConfig c = CmConfig.get();
			int x = getX(), y = getY(), n = CmConfig.GRID;
			p.fill(x, y, x + getWidth(), y + getHeight(), 0xFF000000);
			int hx = contains(mouseX, mouseY) ? cellAt(mouseX, x) : -1, hy = contains(mouseX, mouseY) ? cellAt(mouseY, y) : -1;
			int color = c.color | 0xFF000000;
			for (int gy = 0; gy < n; gy++) {
				for (int gx = 0; gx < n; gx++) {
					int x1 = x + 1 + gx * cell, y1 = y + 1 + gy * cell;
					int bg = ((gx + gy) % 2 == 0) ? 0xFF3A3A3A : 0xFF333333;
					if (gx == n / 2 || gy == n / 2) bg = ((gx + gy) % 2 == 0) ? 0xFF46464E : 0xFF404048;
					p.fill(x1, y1, x1 + cell, y1 + cell, c.pixel(gx, gy) ? color : bg);
					if (gx == hx && gy == hy) {
						p.fill(x1, y1, x1 + cell, y1 + 1, 0xFFFFD84A);
						p.fill(x1, y1 + cell - 1, x1 + cell, y1 + cell, 0xFFFFD84A);
						p.fill(x1, y1, x1 + 1, y1 + cell, 0xFFFFD84A);
						p.fill(x1 + cell - 1, y1, x1 + cell, y1 + cell, 0xFFFFD84A);
					}
				}
			}
			if (!"pixels".equals(c.mode)) {
				String t = "Click to draw";
				p.text(t, x + (getWidth() - p.textWidth(t)) / 2, y + getHeight() / 2 - 4, 0xFFFFFFFF);
			}
		}
	}

	/** Whole-number slider that writes straight into the config. */
	private static final class IntSlider extends AbstractSliderButton {
		private final String label;
		private final int min;
		private final int max;
		private final IntFunction<String> format;
		private final IntConsumer setter;
		private int last;

		IntSlider(int x, int y, int width, String label, int min, int max, int value, IntFunction<String> format, IntConsumer setter) {
			super(x, y, width, 20, Component.empty(), (value - min) / (double) (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.format = format;
			this.setter = setter;
			this.last = value;
			updateMessage();
		}

		private int current() {
			return (int) Math.round(min + (max - min) * this.value);
		}

		void set(int v) {
			this.value = (v - min) / (double) (max - min);
			this.last = v;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.literal(label + ": " + format.apply(current())));
		}

		@Override
		protected void applyValue() {
			int v = current();
			if (v != last) {
				last = v;
				setter.accept(v);
			}
		}
	}
}

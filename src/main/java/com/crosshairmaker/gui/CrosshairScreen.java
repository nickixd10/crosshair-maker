package com.crosshairmaker.gui;

import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.render.Painter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The crosshair editor: tabs on the left edge of the window, the open page in the middle and a
 * live preview on the right. Each page is its own class (LibraryPage, ShapePage, ...).
 */
public class CrosshairScreen extends ScreenBase {
	/** Height of the title strip. */
	private static final int TITLE = 17;
	private static final int PAD = 6;
	private static final long MESSAGE_MS = 3500;

	enum Tab {
		LIBRARY("Library", Icon.LIBRARY), SHAPE("Shape", Icon.SHAPE), COLORS("Colors", Icon.COLORS),
		DRAW("Draw", Icon.DRAW), EXTRAS("Extras", Icon.EXTRAS);

		final String label;
		final Icon icon;

		Tab(String label, Icon icon) {
			this.label = label;
			this.icon = icon;
		}
	}

	// remembered while the game runs
	private static Tab tab = Tab.LIBRARY;
	static Backdrop backdrop = Backdrop.PLAINS;

	/** Opens the editor on a tab (0 = Library ... 4 = Extras). */
	public static CrosshairScreen onTab(Screen parent, int index) {
		tab = Tab.values()[index];
		return new CrosshairScreen(parent);
	}

	private final Screen parent;
	private String message = "";
	private long messageTime;

	// undo
	private final List<String> history = new ArrayList<>();
	private int position;
	private int seenRevision;
	private int quietTicks;
	private FlatButton undo, redo;

	public CrosshairScreen(Screen parent) {
		super(Component.literal("Crosshair Maker"));
		this.parent = parent;
		history.add(CmConfig.get().snapshot());
		seenRevision = CmConfig.revision();
	}

	@Override
	protected void init() {
		int total = Math.min(this.width - 8, 446), h = Math.min(this.height - 8, 246);
		boolean wide = total >= 400;
		int tabWidth = wide ? 64 : 24;
		int w = total - tabWidth;
		int x = (this.width - total) / 2 + tabWidth, y = (this.height - h) / 2;

		add(new Picture(x, y, w, h, p -> paintWindow(p, x, y, w, h, tabWidth)));
		for (Tab t : Tab.values()) add(new TabButton(x - tabWidth, y + TITLE + 5 + t.ordinal() * 25, tabWidth + 2, t, wide));

		// title strip
		int bx = x + w - 5 - 13;
		add(FlatButton.icon(bx, y + 3, 13, Icon.CLOSE, "Save and close", this::onClose));
		add(new PowerSwitch(bx - 26, y + 4));
		redo = add(FlatButton.icon(bx - 26 - 18, y + 3, 13, Icon.REDO, "Redo", () -> travel(1)));
		undo = add(FlatButton.icon(bx - 26 - 32, y + 3, 13, Icon.UNDO, "Undo", () -> travel(-1)));
		updateUndo();

		// right column
		int side = w >= 340 ? 116 : 92;
		int cx = x + PAD + 1, cy = y + TITLE + PAD, ch = h - TITLE - PAD * 2 - 1;
		int sx = x + w - PAD - 1 - side;
		initSide(sx, cy, side, ch);

		int cw = sx - 7 - cx;
		switch (tab) {
			case LIBRARY -> LibraryPage.build(this, cx, cy, cw, ch);
			case SHAPE -> ShapePage.build(this, cx, cy, cw, ch);
			case COLORS -> ColorPage.build(this, cx, cy, cw, ch);
			case DRAW -> DrawPage.build(this, cx, cy, cw, ch);
			case EXTRAS -> ExtrasPage.build(this, cx, cy, cw, ch);
		}
	}

	private void initSide(int x, int y, int w, int h) {
		int bottom = y + h;
		int previewHeight = Math.min(w, h - 16 - 32 - 15 - 40);
		add(new PreviewPane(x, y, w, previewHeight));
		int cy = y + previewHeight + 3;
		int n = Backdrop.values().length, bw = (w - (n - 1) * 2) / n;
		for (Backdrop b : Backdrop.values()) add(new BackdropButton(x + b.ordinal() * (bw + 2), cy, b.ordinal() == n - 1 ? w - (n - 1) * (bw + 2) : bw, b));
		int sizeY = bottom - 16 - 7 - 22;
		int box = 31, boxY = cy + 12 + Math.max(3, (sizeY - cy - 12 - box) / 2);
		add(new Picture(x, boxY, w, box, p -> {
			PreviewPane.paintRealSize(p, x, boxY, box);
			List<String> lines = Theme.wrap(p, designName(), w - box - 6);
			int ty = boxY + (box - Math.min(3, lines.size()) * 10) / 2 + 1;
			for (int i = 0; i < Math.min(3, lines.size()); i++) p.text(Theme.fit(p, lines.get(i), w - box - 5), x + box + 6, ty + i * 10, Theme.BLUSH);
			String size = CmConfig.get().size + "%";
			p.text("Size", x, sizeY, Theme.TEXT);
			p.text(size, x + w - p.textWidth(size) + 1, sizeY, Theme.BLUSH, false);
		}));
		add(new SliderRow(x, sizeY + 10, w, "", 0, 0, CmConfig.MIN_SIZE / 25, CmConfig.MAX_SIZE / 25,
			() -> Math.round(CmConfig.get().size / 25f), v -> "", v -> {
				CmConfig.get().size = v * 25;
				CmConfig.changed();
			}).tip("Size on your screen. 100% follows your GUI scale."));
		add(FlatButton.text(x, bottom - 16, w, 16, "Done", this::onClose).on(() -> true));
	}

	private void paintWindow(Painter p, int x, int y, int w, int h, int tabWidth) {
		if (tabWidth > 30) {
			// a ledge with crystals under the tabs
			int ledge = x - tabWidth + 14, base = y + h - 8;
			Theme.cut(p, ledge, base, x - ledge + 2, 6, Theme.INK, 1);
			p.fill(ledge + 1, base + 1, x, base + 5, Theme.BODY);
			p.fill(ledge + 1, base + 1, x, base + 2, Theme.BODY_HI);
			p.fill(ledge + 1, base + 4, x, base + 5, Theme.BODY_LO);
			Theme.cluster(p, x - 13, base + 1);
		}
		Theme.window(p, x, y, w, h);
		Theme.strip(p, x + 2, y + 2, w - 92, TITLE - 2, Theme.AMETHYST_LO);
		p.fill(x + 2, y + TITLE, x + w - 2, y + TITLE + 1, Theme.INK);
		boolean showMessage = System.currentTimeMillis() - messageTime < MESSAGE_MS;
		p.text(Theme.fit(p, showMessage ? message : "Crosshair Maker", w - 90), x + 8, y + 6, showMessage ? Theme.BLUSH : 0xFFFFFFFF);
	}

	// ------------------------------------------------------------------ used by the pages

	<T extends AbstractWidget> T add(T widget) {
		return addRenderableWidget(widget);
	}

	/** A text field in the style of the window. */
	EditBox field(int x, int y, int w, String name, int maxLength) {
		add(new Picture(x, y, w, 14, p -> Theme.well(p, x, y, w, 14)));
		EditBox box = new EditBox(this.font, x + 4, y + 3, w - 8, 10, Component.literal(name));
		box.setBordered(false);
		box.setMaxLength(maxLength);
		box.setTextColor(Theme.TEXT);
		return add(box);
	}

	void refresh() {
		rebuildWidgets();
	}

	/** Shows a short text in the title strip for a moment. */
	void say(String text) {
		message = text;
		messageTime = System.currentTimeMillis();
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

	void saveDesign() {
		try {
			CmConfig c = CmConfig.get();
			c.preset = CustomCrosshairs.save(c);
			c.enabled = true;
			CmConfig.changed();
			LibraryPage.showSelected();
			say("Saved as " + designName());
		} catch (Exception e) {
			say("Could not save: " + e.getMessage());
		}
		refresh();
	}

	// ------------------------------------------------------------------ undo

	@Override
	public void tick() {
		super.tick();
		if (CmConfig.revision() != seenRevision) {
			seenRevision = CmConfig.revision();
			quietTicks = 0;
		} else if (++quietTicks == 6) {
			remember();
		}
		updateUndo();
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

	private void updateUndo() {
		undo.active = position > 0 || !CmConfig.get().snapshot().equals(history.get(position));
		redo.active = position < history.size() - 1;
	}

	void travel(int direction) {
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

	private final class TabButton extends CanvasButton {
		private final Tab target;
		private final boolean label;

		TabButton(int x, int y, int w, Tab target, boolean label) {
			super(x, y, w, 23, Component.literal(target.label));
			this.target = target;
			this.label = label;
			if (!label) setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(target.label)));
		}

		@Override
		protected void activate() {
			if (tab != target) {
				tab = target;
				refresh();
			}
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			boolean open = tab == target;
			int x = getX() + (open ? 0 : isHovered() ? 1 : 3), y = getY(), h = getHeight(), right = getX() + getWidth();
			p.fill(x + 2, y, right, y + 1, Theme.INK);
			p.fill(x + 1, y + 1, right, y + 2, Theme.INK);
			p.fill(x, y + 2, open ? right : right - 2, y + h - 2, Theme.INK);
			p.fill(x + 1, y + h - 2, right, y + h - 1, Theme.INK);
			p.fill(x + 2, y + h - 1, right, y + h, Theme.INK);
			int end = open ? right : right - 2;
			int fill = open ? Theme.BODY : isHovered() ? Theme.BODY : 0xFF21152F;
			p.fill(x + 2, y + 1, end, y + h - 1, fill);
			p.fill(x + 1, y + 2, end, y + h - 2, fill);
			p.fill(x + 2, y + 1, end, y + 2, open ? Theme.BODY_HI : Theme.BODY_HI & 0x90FFFFFF);
			p.fill(x + 1, y + 2, x + 2, y + h - 2, open ? Theme.AMETHYST_HI : Theme.BODY);
			if (open) p.fill(x + 2, y + 2, x + 3, y + h - 2, Theme.AMETHYST);
			p.fill(x + 2, y + h - 3, end, y + h - 1, Theme.BODY_LO);
			int color = open ? Theme.AMETHYST_HI : isHovered() ? Theme.TEXT : Theme.MUTED;
			target.icon.center(p, x + 4, y, 15, h - 1, color);
			if (label) p.text(target.label, x + 23, y + 8, open ? 0xFFFFFFFF : isHovered() ? Theme.TEXT : Theme.MUTED);
			Theme.focus(p, this);
		}
	}

	/** Mod on / off. */
	private final class PowerSwitch extends CanvasButton {
		private float knob = CmConfig.get().enabled ? 1 : 0;

		PowerSwitch(int x, int y) {
			super(x, y, SwitchRow.SWITCH_W, SwitchRow.SWITCH_H, Component.literal("Custom crosshair"));
			setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Use your crosshair. Off shows the normal Minecraft one.")));
		}

		@Override
		protected void activate() {
			CmConfig c = CmConfig.get();
			c.enabled = !c.enabled;
			CmConfig.changed();
			say(c.enabled ? "Your crosshair is on" : "Vanilla crosshair");
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			boolean on = CmConfig.get().enabled;
			knob += ((on ? 1 : 0) - knob) * 0.35f;
			SwitchRow.paintSwitch(p, getX(), getY(), on, knob, isHovered());
			Theme.focus(p, this);
		}
	}

	private static final class BackdropButton extends CanvasButton {
		private final Backdrop target;

		BackdropButton(int x, int y, int w, Backdrop target) {
			super(x, y, w, 12, Component.literal("Background: " + target.label));
			this.target = target;
			setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(target.label)));
		}

		@Override
		protected void activate() {
			backdrop = target;
		}

		@Override
		protected void paint(Painter p, int mouseX, int mouseY) {
			int x = getX(), y = getY(), w = getWidth(), h = getHeight();
			boolean on = backdrop == target;
			p.fill(x, y, x + w, y + h, Theme.INK);
			int[] c = switch (target) {
				case PLAINS -> new int[]{0xFF7FACF8, 0xFF6DB044};
				case CAVE -> new int[]{0xFF67676C, 0xFF46464A};
				case SNOW -> new int[]{0xFFB9CDE6, 0xFFFFFFFF};
				case NETHER -> new int[]{0xFF592222, 0xFFF0791F};
				case END -> new int[]{0xFF130D1C, 0xFFDDDFA5};
			};
			p.fill(x + 1, y + 1, x + w - 1, y + h - 5, c[0]);
			p.fill(x + 1, y + h - 5, x + w - 1, y + h - 1, c[1]);
			if (on || isHovered()) Theme.frame(p, x, y, w, h, on ? Theme.AMETHYST_HI : Theme.MUTED);
			Theme.focus(p, this);
		}
	}
}

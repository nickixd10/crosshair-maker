package com.crosshairmaker.glass;

import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.gui.ScreenBase;
import com.crosshairmaker.render.Painter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

/**
 * A screen that fills the window with a picture and sheets of glass. It has its own size unit, so
 * the layout does not depend on the GUI scale: the screen is always at least 1000 x 560 units.
 */
public abstract class GlassScreen extends ScreenBase {
	public static final int WHITE = 0xFFFFFFFF, TEXT = 0xEBF6F0FF, MUTED = 0xA8EADFFF, FAINT = 0x70E6DAFF, DARK = 0xFF2A1650, LILAC = 0xFFCBB0FF;
	/** The color of the glass sheets. */
	protected static final int TINT = 0x7A351872, TINT_LIGHT = 0x4A50289A;

	final Sheet sheet = new Sheet();
	protected final Gallery gallery = new Gallery();
	private final List<Scene.Plate> plates = new ArrayList<>();
	private final Map<String, Baked> baked = new HashMap<>();
	/** The size of the screen in units. */
	protected float wide, high;
	/** Pixels per unit, and pixels per GUI coordinate. */
	private float s = 1, gui = 1;
	/** True from the first to the last widget of a frame. */
	private boolean drawing;
	private boolean stale;
	private int pxW, pxH;
	/** The mouse in units. */
	float mouseX = -1, mouseY = -1;
	private long lastFrame;
	private float dt, opened;

	private String tip;
	private float tipX, tipTop, tipBottom, tipTime;
	private String shownTip = "";
	private String toast = "";
	private long toastTime;

	protected GlassScreen(Component title) {
		super(title);
	}

	/** Adds the widgets. Called when the screen opens, when the window changes and by {@link #refresh}. */
	protected abstract void build();

	/** The picture behind the glass, see {@link Gallery}. */
	protected abstract String photo();

	/** The high of the area above the panel, where the picture is sharp. */
	protected abstract float heroHeight();

	/** Where the middle of the sharp picture is, as a part of the wide. */
	protected float heroX() {
		return 0.7f;
	}

	/** Does the sharp picture fill the whole width? */
	protected boolean landscape() {
		return false;
	}

	@Override
	protected void init() {
		pxW = Minecraft.getInstance().getWindow().getWidth();
		pxH = Minecraft.getInstance().getWindow().getHeight();
		gui = (float) Minecraft.getInstance().getWindow().getGuiScale();
		s = Math.max(Math.min(pxW / 1180f, pxH / 640f), Math.min(0.85f, Math.min(pxW / 1000f, pxH / 560f)));
		wide = pxW / s;
		high = pxH / s;
		drawing = stale = false;
		plates.clear();
		addRenderableWidget(new Ground());
		build();
		addRenderableWidget(new Tip());
	}

	public <T extends AbstractWidget> T add(T widget) {
		return addRenderableWidget(widget);
	}

	/** A widget that gets keys but is not drawn. */
	<T extends AbstractWidget> T addHidden(T widget) {
		return addWidget(widget);
	}

	void focus(GuiEventListener widget) {
		setFocused(widget);
	}

	/** Makes all widgets again. While they are being drawn that has to wait until the next tick. */
	public void refresh() {
		if (drawing) stale = true;
		else rebuildWidgets();
	}

	@Override
	public void tick() {
		super.tick();
		if (stale) refresh();
	}

	/** A sheet of real glass behind the widgets. */
	protected void plate(float x, float y, float w, float h, float r, int tint, float frost) {
		plates.add(new Scene.Plate(x, y, w, h, r, tint, frost));
	}

	/** Units to screen pixels. */
	public int pixels(float units) {
		return Math.round(units * s);
	}

	/** Units to GUI coordinates. */
	int toGui(float units, boolean up) {
		return (int) (up ? Math.ceil(units * s / gui) : Math.floor(units * s / gui));
	}

	public double guiPerUnit() {
		return s / gui;
	}

	float toUnits(double guiCoordinate) {
		return (float) (guiCoordinate * gui / s);
	}

	/** Moves a value to a target, the same on slow and fast computers. */
	public float approach(float value, float target, float speed) {
		float v = target + (value - target) * (float) Math.exp(-dt * speed);
		return Math.abs(v - target) < 0.002f ? target : v;
	}

	/** The texture with this name; it stays as long as the screen is open. */
	public Baked baked(String name) {
		return baked.computeIfAbsent(name, n -> new Baked());
	}

	/** Seconds since the last frame. */
	public float dt() {
		return dt;
	}

	Canvas canvas(Painter p) {
		p.pushScale(1 / gui);
		Canvas c = new Canvas(p, sheet, s);
		c.fade(opened);
		return c;
	}

	/** Shows a short explanation next to the thing between top and bottom while the mouse stays there. */
	public void tip(String text, float x, float top, float bottom) {
		tip = text;
		tipX = x;
		tipTop = top;
		tipBottom = bottom;
	}

	/** Shows a short text at the bottom for a moment. */
	public void toast(String text) {
		toast = text;
		toastTime = System.nanoTime();
	}

	@Override
	protected boolean wheel(double x, double y, double amount) {
		mouseX = toUnits(x);
		mouseY = toUnits(y);
		return super.wheel(x, y, amount);
	}

	@Override
	public void removed() {
		super.removed();
		gallery.clear();
		sheet.clear();
		baked.values().forEach(Baked::close);
		baked.clear();
		lastFrame = 0;
		opened = 0;
	}

	/** Called at the start of every frame. */
	protected void frame() {
	}

	/** The first widget: the backdrop. It also starts the frame for everything after it. */
	private final class Ground extends Glass {
		Ground() {
			super(GlassScreen.this, 0, 0, GlassScreen.this.wide, GlassScreen.this.high, "");
			active = false;
		}

		@Override
		protected boolean decoration() {
			return true;
		}

		@Override
		protected void begin() {
			drawing = true;
			long now = System.nanoTime();
			dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1e9f);
			lastFrame = now;
			GlassScreen.this.mouseX = toUnits(Compat.mouseX());
			GlassScreen.this.mouseY = toUnits(Compat.mouseY());
			opened = 1;
			sheet.frame();
			gallery.frame();
			frame();
			gallery.backdrop(new Scene.Setup(photo(), pxW, pxH, s, heroX(), heroHeight(), landscape(), List.copyOf(plates)));
		}

		@Override
		protected void draw(Canvas c) {
			opened = gallery.paintBackdrop(c);
		}
	}

	/** The last widget: the explanation of the thing under the mouse. */
	private final class Tip extends Glass {
		private float alpha;

		Tip() {
			super(GlassScreen.this, 0, 0, 0.01f, 0.01f, "");
			active = false;
		}

		@Override
		protected boolean decoration() {
			return true;
		}

		private void toast(Canvas c) {
			float t = (System.nanoTime() - toastTime) / 1e9f;
			if (toast.isEmpty() || t > 2.4f) return;
			float in = Math.min(1, t / 0.18f), a = Math.min(in, (2.4f - t) / 0.3f), w = Canvas.width(toast, 13, true) + 40;
			float x = (GlassScreen.this.wide - w) / 2, y = GlassScreen.this.high - 66 + (1 - in) * 8;
			c.alpha(a);
			c.round(Style.TIP, x, y, w, 36, 18);
			c.center(toast, GlassScreen.this.wide / 2, y + 18, 13, true, WHITE);
		}

		@Override
		protected void draw(Canvas c) {
			drawing = false;
			toast(c);
			boolean same = tip != null && tip.equals(shownTip);
			if (tip != null && !same) {
				// from one thing to the next: no need to wait again
				tipTime = alpha > 0.5f ? 1 : 0;
				shownTip = tip;
				if (tipTime == 0) alpha = 0;
			}
			tipTime = tip == null ? 0 : tipTime + dt;
			alpha = approach(alpha, tip != null && tipTime > 0.45f ? 1 : 0, 16);
			tip = null;
			if (alpha < 0.02f) return;
			float w = Canvas.width(shownTip, 12, false) + 24, h = 28;
			float x = Math.max(10, Math.min(GlassScreen.this.wide - w - 10, tipX - w / 2));
			float y = tipTop - h - 9 > 8 ? tipTop - h - 9 : tipBottom + 9;
			c.alpha(alpha);
			c.round(Style.TIP, x, y, w, h, 10);
			c.text(shownTip, x + 12, y + h / 2, 12, false, TEXT);
		}
	}
}

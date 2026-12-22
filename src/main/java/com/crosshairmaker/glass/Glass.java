package com.crosshairmaker.glass;

import com.crosshairmaker.gui.CanvasButton;
import com.crosshairmaker.render.Painter;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Base of everything on a {@link GlassScreen}. Works in units instead of GUI coordinates. */
public abstract class Glass extends CanvasButton {
	protected final GlassScreen screen;
	protected final float x, y, w, h;
	/** 0 = not under the mouse, 1 = under the mouse for a while. */
	protected float hot;
	private String tip;

	protected Glass(GlassScreen screen, float x, float y, float w, float h, String name) {
		super(screen.toGui(x, false), screen.toGui(y, false), screen.toGui(x + w, true) - screen.toGui(x, false),
			screen.toGui(y + h, true) - screen.toGui(y, false), Component.literal(name));
		this.screen = screen;
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
	}

	/** An explanation that shows up when the mouse stays on the widget. */
	@SuppressWarnings("unchecked")
	public <T extends Glass> T tip(String text) {
		tip = text;
		return (T) this;
	}

	protected abstract void draw(Canvas c);

	/** Left click, in units. */
	protected void press(float x, float y) {
		activate();
	}

	protected void drag(float x, float y) {
	}

	/** Before the canvas for this widget is made. */
	protected void begin() {
	}

	protected final float mx() {
		return screen.mouseX;
	}

	protected final float my() {
		return screen.mouseY;
	}

	protected final boolean over(float x, float y, float w, float h) {
		return mx() >= x && my() >= y && mx() < x + w && my() < y + h;
	}

	protected final boolean hover() {
		return active && visible && !decoration() && over(x, y, w, h);
	}

	@Override
	public final boolean contains(double mouseX, double mouseY) {
		float mx = screen.toUnits(mouseX), my = screen.toUnits(mouseY);
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	@Override
	protected final void mouseDown(double mouseX, double mouseY) {
		press(screen.toUnits(mouseX), screen.toUnits(mouseY));
	}

	@Override
	protected final void mouseDrag(double mouseX, double mouseY) {
		drag(screen.toUnits(mouseX), screen.toUnits(mouseY));
	}

	/** Has the widget the focus of somebody who uses the keyboard? */
	protected final boolean keyboard() {
		return isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
	}

	@Override
	protected final void paint(Painter p, int mouseX, int mouseY) {
		begin();
		hot = screen.approach(hot, hover() ? 1 : 0, 16);
		if (tip != null && hover()) screen.tip(tip, x + w / 2, y, y + h);
		draw(screen.canvas(p));
		p.pop();
	}
}

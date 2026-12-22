package com.crosshairmaker.gui;

import com.crosshairmaker.render.Painter;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** A button with an icon, a text, or both. Lit up while {@link #on} is true. */
public class FlatButton extends CanvasButton {
	private final Icon icon;
	private final String label;
	private final Runnable action;
	private BooleanSupplier on = () -> false;

	public FlatButton(int x, int y, int w, int h, Icon icon, String label, Runnable action) {
		super(x, y, w, h, Component.literal(label));
		this.icon = icon;
		this.label = label;
		this.action = action;
	}

	/** Icon only; the name shows as a tooltip. */
	public static FlatButton icon(int x, int y, int size, Icon icon, String name, Runnable action) {
		FlatButton b = new FlatButton(x, y, size, size, icon, "", action);
		b.setMessage(Component.literal(name));
		return b.tip(name);
	}

	public static FlatButton text(int x, int y, int w, int h, String label, Runnable action) {
		return new FlatButton(x, y, w, h, null, label, action);
	}

	public FlatButton tip(String text) {
		setTooltip(Tooltip.create(Component.literal(text)));
		return this;
	}

	public FlatButton on(BooleanSupplier on) {
		this.on = on;
		return this;
	}

	public FlatButton enabled(boolean enabled) {
		this.active = enabled;
		return this;
	}

	@Override
	protected void activate() {
		action.run();
	}

	@Override
	protected void paint(Painter p, int mouseX, int mouseY) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		boolean lit = on.getAsBoolean();
		Theme.button(p, x, y, w, h, !active ? Theme.Look.OFF : lit ? Theme.Look.ON : isHovered() ? Theme.Look.HOVER : Theme.Look.NORMAL);
		int color = !active ? Theme.FAINT : lit ? 0xFFFFFFFF : Theme.TEXT;
		int face = h > 11 ? h - 2 : h - 1; // the bottom edge is thicker
		String text = Theme.fit(p, label, w - 6 - (icon == null ? 0 : icon.width() + 4));
		int tw = text.isEmpty() ? 0 : p.textWidth(text) - 1;
		int iw = icon == null ? 0 : icon.width() + (tw > 0 ? 4 : 0);
		int cx = x + (w - tw - iw) / 2;
		if (icon != null) icon.draw(p, cx, y + (face - icon.height() + 1) / 2, color);
		if (tw > 0) p.text(text, cx + iw, y + (face - 7 + 1) / 2, color, active);
		Theme.focus(p, this);
	}
}

package com.crosshairmaker.glass;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * A text field. The typing is done by one of Minecraft's own text fields that is not drawn; this
 * widget draws the text and turns clicks into cursor positions.
 */
public final class Field extends Glass {
	private static final float SIZE = 13;
	private final String icon, placeholder;
	private final EditBox box;
	/** Letters that are scrolled out at the left. */
	private int first;
	private int anchor;
	private boolean waiting;
	private long blink;
	private float lit;

	public Field(GlassScreen screen, float x, float y, float w, float h, String icon, String name, String placeholder, String value, Consumer<String> change) {
		super(screen, x, y, w, h, name);
		this.icon = icon;
		this.placeholder = placeholder;
		box = new EditBox(Minecraft.getInstance().font, -2000, -2000, 200, 12, Component.literal(name + " text"));
		box.setMaxLength(256);
		box.setValue(value);
		box.setResponder(text -> {
			blink = System.nanoTime();
			change.accept(text);
		});
		screen.addHidden(box);
	}

	public String value() {
		return box.getValue();
	}

	public void set(String text) {
		box.setValue(text);
	}

	public void focusNow() {
		waiting = false;
		blink = System.nanoTime();
		screen.focus(box);
	}

	public boolean typing() {
		return box.isFocused();
	}

	private float textX() {
		return icon.isEmpty() ? x + 14 : x + 36;
	}

	private float right() {
		return x + w - 34;
	}

	private boolean onClear(float px) {
		return !value().isEmpty() && px >= x + w - 32;
	}

	private int index(float px) {
		String t = value();
		int i = Math.min(first, t.length());
		while (i < t.length() && textX() + Canvas.width(t.substring(first, i + 1), SIZE, false) - Canvas.width(t.substring(i, i + 1), SIZE, false) / 2 < px) i++;
		return i;
	}

	@Override
	protected boolean silent() {
		return true;
	}

	@Override
	protected void activate() {
		waiting = true;
	}

	@Override
	protected void press(float px, float py) {
		waiting = true;
		if (onClear(px)) {
			set("");
			return;
		}
		anchor = index(px);
		box.setCursorPosition(anchor);
		box.setHighlightPos(anchor);
	}

	@Override
	protected void drag(float px, float py) {
		box.setCursorPosition(index(px));
		box.setHighlightPos(anchor);
	}

	@Override
	protected void draw(Canvas c) {
		// the keys go to the real text field, but only after the mouse button is up: dragging needs this widget
		if (waiting && !held()) focusNow();
		boolean typing = typing() || waiting;
		lit = screen.approach(lit, typing ? 1 : 0, 16);
		c.round(Style.WELL, x, y, w, h, h / 2);
		c.alpha(Math.max(lit, hot * 0.5f));
		c.round(Style.FRAME_HOT, x, y, w, h, h / 2);
		c.alpha(1);
		float cy = y + h / 2;
		if (!icon.isEmpty()) c.icon(icon, x + 20, cy, 15, Canvas.mix(GlassScreen.MUTED, GlassScreen.WHITE, lit));
		String t = value();
		int cursor = Math.min(box.getCursorPosition(), t.length());
		first = Math.min(first, cursor);
		while (first < cursor && Canvas.width(t.substring(first, cursor), SIZE, false) > right() - textX()) first++;
		c.clip(textX() - 2, y, right() - textX() + 4, h);
		if (t.isEmpty()) c.text(placeholder, textX(), cy, SIZE, false, GlassScreen.FAINT);
		String marked = box.getHighlighted();
		if (!marked.isEmpty() && typing) {
			int from = t.startsWith(marked, cursor) ? cursor : Math.max(0, cursor - marked.length()), to = from + marked.length();
			float a = textX() + Canvas.width(t.substring(first, Math.max(first, from)), SIZE, false);
			c.fill(a, cy - 9, textX() + Canvas.width(t.substring(first, Math.max(first, to)), SIZE, false) - a, 18, 0x80A070FF);
		}
		c.text(t.substring(first), textX(), cy, SIZE, false, GlassScreen.WHITE);
		if (typing && (System.nanoTime() - blink) / 500_000_000L % 2 == 0) {
			c.fill(textX() + Canvas.width(t.substring(first, cursor), SIZE, false) + 0.5f, cy - 8.5f, 1.3f, 17, GlassScreen.WHITE);
		}
		c.unclip();
		if (!t.isEmpty()) c.icon("x", x + w - 19, cy, 14, hover() && onClear(mx()) ? GlassScreen.WHITE : GlassScreen.MUTED);
	}
}

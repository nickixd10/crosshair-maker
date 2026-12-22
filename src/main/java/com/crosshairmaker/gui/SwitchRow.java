package com.crosshairmaker.gui;

import com.crosshairmaker.render.Painter;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;

/** A line of text (and an optional explanation under it) with an on/off switch at the right end. */
public class SwitchRow extends CanvasButton {
	public static final int SWITCH_W = 19, SWITCH_H = 10;
	private final String label;
	private final String note;
	private final BooleanSupplier value;
	private final Consumer<Boolean> setter;
	private float knob;

	public SwitchRow(int x, int y, int w, int h, String label, String note, BooleanSupplier value, Consumer<Boolean> setter) {
		super(x, y, w, h, Component.literal(label));
		this.label = label;
		this.note = note;
		this.value = value;
		this.setter = setter;
		this.knob = value.getAsBoolean() ? 1 : 0;
	}

	@Override
	protected void activate() {
		setter.accept(!value.getAsBoolean());
	}

	@Override
	protected void paint(Painter p, int mouseX, int mouseY) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		boolean on = value.getAsBoolean();
		knob += ((on ? 1 : 0) - knob) * 0.35f;
		boolean twoLines = note != null && !note.isEmpty();
		int textWidth = w - SWITCH_W - 6;
		int ty = twoLines ? y + (h - 18) / 2 : y + (h - 7) / 2;
		p.text(Theme.fit(p, label, textWidth), x, ty, isHovered() ? 0xFFFFFFFF : Theme.TEXT);
		if (twoLines) p.text(Theme.fit(p, note, textWidth), x, ty + 10, Theme.MUTED, false);
		paintSwitch(p, x + w - SWITCH_W, y + (h - SWITCH_H) / 2, on, knob, isHovered());
		Theme.focus(p, this);
	}

	/** knob: 0 = off (left) ... 1 = on (right). */
	public static void paintSwitch(Painter p, int x, int y, boolean on, float knob, boolean hovered) {
		Theme.well(p, x, y, SWITCH_W, SWITCH_H, on ? Theme.AMETHYST : Theme.WELL);
		if (on) p.fill(x + 1, y + SWITCH_H - 3, x + SWITCH_W - 1, y + SWITCH_H - 1, Theme.AMETHYST_LO);
		int kw = 9;
		int kx = x + Math.round((SWITCH_W - kw) * knob);
		p.fill(kx, y, kx + kw, y + SWITCH_H, Theme.INK);
		p.fill(kx + 1, y + 1, kx + kw - 1, y + SWITCH_H - 1, on ? 0xFFE9D3FB : hovered ? Theme.HOVER_HI : Theme.RAISED_HI);
		p.fill(kx + 1, y + 1, kx + kw - 1, y + 2, on ? 0xFFFFFFFF : Theme.AMETHYST);
		p.fill(kx + 1, y + SWITCH_H - 3, kx + kw - 1, y + SWITCH_H - 1, on ? Theme.AMETHYST_HI : Theme.RAISED);
	}
}

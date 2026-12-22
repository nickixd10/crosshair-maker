package com.crosshairmaker.gui;

import com.crosshairmaker.render.Painter;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Label, track and value on one line. Drag it, scroll over it, or use the arrow keys. */
public class SliderRow extends CanvasButton {
	private final String label;
	private final int labelWidth, valueWidth, min, max;
	private final IntSupplier value;
	private final IntConsumer setter;
	private final IntFunction<String> format;

	public SliderRow(int x, int y, int w, String label, int labelWidth, int valueWidth, int min, int max,
			IntSupplier value, IntFunction<String> format, IntConsumer setter) {
		super(x, y, w, 12, Component.literal(label.isEmpty() ? "Size" : label));
		this.label = label;
		this.labelWidth = labelWidth;
		this.valueWidth = valueWidth;
		this.min = min;
		this.max = max;
		this.value = value;
		this.format = format;
		this.setter = setter;
	}

	public SliderRow tip(String text) {
		setTooltip(Tooltip.create(Component.literal(text)));
		return this;
	}

	private int trackX() {
		return getX() + labelWidth;
	}

	private int trackWidth() {
		return getWidth() - labelWidth - valueWidth;
	}

	private void set(int v) {
		v = Math.max(min, Math.min(max, v));
		if (v != value.getAsInt()) setter.accept(v);
	}

	private void pick(double mouseX) {
		double t = (mouseX - trackX() - 3) / (trackWidth() - 6);
		set((int) Math.round(min + (max - min) * Math.max(0, Math.min(1, t))));
	}

	@Override
	protected void mouseDown(double mouseX, double mouseY) {
		if (mouseX >= trackX() - 3) pick(mouseX);
	}

	@Override
	protected void mouseDrag(double mouseX, double mouseY) {
		pick(mouseX);
	}

	@Override
	protected boolean wheel(double amount) {
		set(value.getAsInt() + (amount > 0 ? step() : -step()));
		return true;
	}

	@Override
	protected boolean nudge(int direction) {
		set(value.getAsInt() + direction * step());
		return true;
	}

	private int step() {
		return Math.max(1, (max - min) / 50);
	}

	@Override
	protected boolean silent() {
		return true;
	}

	@Override
	protected void paint(Painter p, int mouseX, int mouseY) {
		int x = getX(), y = getY(), h = getHeight(), tx = trackX(), tw = trackWidth();
		boolean hot = isHovered();
		if (!label.isEmpty()) p.text(Theme.fit(p, label, labelWidth - 3), x, y + 2, active ? (hot ? 0xFFFFFFFF : Theme.TEXT) : Theme.FAINT);
		int v = value.getAsInt();
		float t = (v - min) / (float) (max - min);
		int ty = y + h / 2 - 2;
		Theme.well(p, tx, ty, tw, 5);
		int kx = tx + Math.round((tw - 6) * t);
		if (active) {
			p.fill(tx + 1, ty + 1, kx + 1, ty + 3, Theme.AMETHYST);
			p.fill(tx + 1, ty + 3, kx + 1, ty + 4, Theme.AMETHYST_LO);
		}
		// steps, when there are few enough to see
		int steps = max - min;
		if (steps <= 8) for (int i = 1; i < steps; i++) {
			int sx = tx + 3 + Math.round((tw - 6) * i / (float) steps);
			p.fill(sx, ty + 5, sx + 1, ty + 7, Theme.BODY_HI);
		}
		p.fill(kx, y + 1, kx + 6, y + h - 1, Theme.INK);
		p.fill(kx + 1, y + 2, kx + 5, y + h - 2, active ? (hot ? 0xFFE9D3FB : Theme.AMETHYST_HI) : Theme.RAISED);
		if (active) {
			p.fill(kx + 1, y + 2, kx + 5, y + 3, 0xFFFFFFFF);
			p.fill(kx + 1, y + h - 4, kx + 5, y + h - 2, Theme.AMETHYST);
		}
		String s = format.apply(v);
		p.text(s, x + getWidth() - p.textWidth(s) + 1, y + 2, active ? Theme.BLUSH : Theme.FAINT, false);
		Theme.focus(p, this);
	}
}

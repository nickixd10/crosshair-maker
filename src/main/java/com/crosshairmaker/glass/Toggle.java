package com.crosshairmaker.glass;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A tile with a name, a short note and a switch. Without a name it is only the switch. */
public final class Toggle extends Glass {
	public static final float W = 34, H = 20;
	private final String icon, label, note;
	private final BooleanSupplier value;
	private final Consumer<Boolean> change;
	private float knob;
	private BooleanSupplier works = () -> true;

	public Toggle(GlassScreen screen, float x, float y, float w, float h, String icon, String label, String note, BooleanSupplier value, Consumer<Boolean> change) {
		super(screen, x, y, w, h, label);
		this.icon = icon;
		this.label = label;
		this.note = note;
		this.value = value;
		this.change = change;
		this.knob = value.getAsBoolean() ? 1 : 0;
	}

	public Toggle works(BooleanSupplier works) {
		this.works = works;
		return this;
	}

	/** Draws only a switch. knob: 0 = off, 1 = on. */
	public static void paint(Canvas c, float x, float y, float w, float h, float knob, float hot, float alpha) {
		c.alpha(alpha);
		c.round(Style.WELL, Style.LIT, knob, x, y, w, h, h / 2);
		if (hot > 0.01f) {
			c.alpha(alpha * hot);
			c.round(Style.HOVER, x, y, w, h, h / 2);
		}
		c.alpha(alpha * (0.72f + 0.28f * knob));
		float d = h - 5;
		c.round(Style.KNOB, x + 2.5f + (w - d - 5) * knob, y + 2.5f, d, d, d / 2);
		c.alpha(1);
	}

	@Override
	protected void activate() {
		if (works.getAsBoolean()) change.accept(!value.getAsBoolean());
	}

	@Override
	protected void draw(Canvas c) {
		active = works.getAsBoolean();
		float alpha = active ? 1 : 0.45f, glow = Math.max(hot, keyboard() ? 1 : 0);
		knob = screen.approach(knob, value.getAsBoolean() ? 1 : 0, 18);
		c.alpha(alpha);
		c.round(Style.TILE, Style.SOFT_HOT, glow * 0.6f, x, y, w, h, 16);
		float cy = y + h / 2, tx = x + 18;
		if (!icon.isEmpty()) {
			c.icon(icon, x + 28, cy, 19, Canvas.mix(GlassScreen.MUTED, GlassScreen.LILAC, knob));
			tx = x + 52;
		}
		float room = x + w - 18 - W - 10 - tx;
		if (note.isEmpty()) c.text(Canvas.fit(label, 13.5f, true, room), tx, cy, 13.5f, true, GlassScreen.TEXT);
		else {
			c.text(Canvas.fit(label, 13.5f, true, room), tx, cy - 8.5f, 13.5f, true, GlassScreen.TEXT);
			c.text(Canvas.fit(note, 11.5f, false, room), tx, cy + 9, 11.5f, false, GlassScreen.MUTED);
		}
		paint(c, x + w - 18 - W, cy - H / 2, W, H, knob, hot, alpha);
	}
}

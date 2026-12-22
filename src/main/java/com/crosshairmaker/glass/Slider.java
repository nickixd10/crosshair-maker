package com.crosshairmaker.glass;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/** A name, a value and a line to drag a handle on. */
public final class Slider extends Glass {
	private final String label;
	private final int min, max;
	private final IntSupplier value;
	private final IntFunction<String> format;
	private final IntConsumer change;
	private BooleanSupplier works = () -> true;
	/** Painted instead of the line, e.g. the colors to choose from. */
	private Track track;
	private int step = 1;
	private float shown;
	private boolean grabbed;

	/** Paints the area of the line. */
	public interface Track {
		void paint(Canvas c, float x, float y, float w, float h);
	}

	public Slider(GlassScreen screen, float x, float y, float w, float h, String label, int min, int max, IntSupplier value, IntFunction<String> format, IntConsumer change) {
		super(screen, x, y, w, h, label);
		this.label = label;
		this.min = min;
		this.max = max;
		this.value = value;
		this.format = format;
		this.change = change;
		this.shown = part();
	}

	public Slider works(BooleanSupplier works) {
		this.works = works;
		return this;
	}

	public Slider track(Track track) {
		this.track = track;
		return this;
	}

	/** Only values that are this far apart. */
	public Slider step(int step) {
		this.step = step;
		return this;
	}

	private float part() {
		return (Math.max(min, Math.min(max, value.getAsInt())) - min) / (float) (max - min);
	}

	private static final float KNOB = 17;

	private float lineX() {
		return x + KNOB / 2;
	}

	private float lineW() {
		return w - KNOB;
	}

	@Override
	protected void press(float px, float py) {
		grabbed = works.getAsBoolean();
		drag(px, py);
	}

	@Override
	protected void drag(float px, float py) {
		if (grabbed) set(min + Math.max(0, Math.min(1, (px - lineX()) / lineW())) * (max - min));
	}

	private void set(float v) {
		int n = Math.max(min, Math.min(max, min + Math.round((v - min) / step) * step));
		if (n != value.getAsInt()) change.accept(n);
	}

	@Override
	protected boolean nudge(int direction) {
		set(value.getAsInt() + direction * Math.max(step, (max - min) / 50f));
		return true;
	}

	@Override
	protected boolean silent() {
		return true;
	}

	@Override
	protected void draw(Canvas c) {
		active = works.getAsBoolean();
		shown = held() ? part() : screen.approach(shown, part(), 22);
		float glow = Math.max(held() ? 1 : hot, keyboard() ? 1 : 0), ly = y + h - KNOB / 2 - 1;
		c.alpha(active ? 1 : 0.4f);
		if (!label.isEmpty()) {
			String v = format.apply(value.getAsInt());
			c.right(v, x + w, y + 8, 12.5f, true, GlassScreen.WHITE);
			c.text(Canvas.fit(label, 12.5f, false, w - Canvas.width(v, 12.5f, true) - 8), x, y + 8, 12.5f, false, GlassScreen.MUTED);
		}
		float kx = lineX() + lineW() * shown;
		if (track != null) track.paint(c, x, ly - 6, w, 12);
		else {
			c.round(Style.WELL, x, ly - 3.5f, w, 7, 3.5f);
			float from = min < 0 ? lineX() + lineW() * -min / (max - min) : x;
			float a = Math.min(from, kx), b = Math.max(from, kx);
			if (b - a > 7) c.round(Style.LIT, a, ly - 3.5f, b - a, 7, 3.5f);
		}
		float d = KNOB + glow * 2;
		c.round(Style.KNOB, kx - d / 2, ly - d / 2, d, d, d / 2);
	}
}

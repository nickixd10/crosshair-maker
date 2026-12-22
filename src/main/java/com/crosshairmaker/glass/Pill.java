package com.crosshairmaker.glass;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** A round button with an icon, a text or both. */
public final class Pill extends Glass {
	public enum Kind {
		/** Bright: the most important thing to do. */
		PRIMARY,
		/** On a glass plate that is a part of the backdrop. */
		PLATE,
		/** On a panel. */
		SOFT
	}

	private final Kind kind;
	private final Supplier<String> icon, text;
	private final Runnable action;
	private BooleanSupplier on = () -> false, works = () -> true;
	private float lit = -1;
	private boolean quiet;

	public Pill(GlassScreen screen, float x, float y, float w, float h, Kind kind, String name, Supplier<String> icon, Supplier<String> text, Runnable action) {
		super(screen, x, y, w, h, name);
		this.kind = kind;
		this.icon = icon;
		this.text = text;
		this.action = action;
	}

	/** With a text; the name for screen readers is the same. */
	public static Pill text(GlassScreen screen, float x, float y, float w, float h, Kind kind, String icon, String text, Runnable action) {
		return new Pill(screen, x, y, w, h, kind, text, () -> icon, () -> text, action);
	}

	/** Only an icon; the name is the explanation as well. */
	public static Pill icon(GlassScreen screen, float x, float y, float size, Kind kind, String icon, String name, Runnable action) {
		return new Pill(screen, x, y, size, size, kind, name, () -> icon, () -> "", action).tip(name);
	}

	/** Lights up while this is true. */
	public Pill on(BooleanSupplier on) {
		this.on = on;
		return this;
	}

	public Pill works(BooleanSupplier works) {
		this.works = works;
		return this;
	}

	/** Does not click: for buttons that play a sound. */
	public Pill quiet() {
		quiet = true;
		return this;
	}

	@Override
	protected boolean silent() {
		return quiet;
	}

	@Override
	protected void activate() {
		if (works.getAsBoolean()) action.run();
	}

	@Override
	protected void draw(Canvas c) {
		active = works.getAsBoolean();
		lit = lit < 0 ? on.getAsBoolean() ? 1 : 0 : screen.approach(lit, on.getAsBoolean() ? 1 : 0, 14);
		float r = h / 2, glow = Math.max(hot, keyboard() ? 1 : 0);
		c.alpha(active ? 1 : 0.4f);
		int color;
		if (kind == Kind.PRIMARY) {
			c.round(Style.PRIMARY, Style.PRIMARY_HOT, glow, x, y, w, h, r);
			color = GlassScreen.WHITE;
		} else {
			if (kind == Kind.SOFT) c.round(Style.SOFT, Style.SOFT_HOT, glow, x, y, w, h, r);
			else if (glow > 0.01f) {
				c.alpha(glow);
				c.round(Style.HOVER, x, y, w, h, r);
			}
			if (lit > 0.01f) {
				c.alpha(lit);
				c.round(Style.ON, x, y, w, h, r);
			}
			c.alpha(active ? 1 : 0.4f);
			color = Canvas.mix(Canvas.mix(GlassScreen.TEXT, GlassScreen.WHITE, glow), GlassScreen.DARK, lit);
		}
		String i = icon.get(), t = text.get();
		float size = Math.min(14.5f, h * 0.37f), is = t.isEmpty() ? h * 0.44f : size * 1.2f, cy = y + h / 2;
		if (t.isEmpty()) {
			c.icon(i, x + w / 2, cy, is, color);
			return;
		}
		boolean bold = kind != Kind.SOFT;
		float gap = i.isEmpty() ? 0 : is + size * 0.55f;
		t = Canvas.fit(t, size, bold, w - gap - 16);
		float left = x + (w - gap - Canvas.width(t, size, bold)) / 2;
		if (!i.isEmpty()) c.icon(i, left + is / 2, cy, is, color);
		c.text(t, left + gap, cy, size, bold, color);
	}
}

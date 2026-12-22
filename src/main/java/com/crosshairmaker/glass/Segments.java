package com.crosshairmaker.glass;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Several choices in a row; a bright pill slides to the chosen one. Scrolls if there is not enough room. */
public final class Segments extends Glass {
	private final List<String> labels;
	private final IntSupplier chosen;
	private final IntConsumer choose;
	private final float[] left, wide, warm;
	private final float size, inset, total;
	/** The bright pill, kept between screens so that it can slide. */
	private final float[] pill;
	private float scroll, scrollTo;
	private float grabX, grabScroll;
	private boolean moved;
	private int pressed = -1;
	private boolean well;

	/** @param memory two numbers that are kept as long as the menu exists: where the bright pill is */
	public Segments(GlassScreen screen, float x, float y, float w, float h, String name, List<String> labels, float size, float padding, float[] memory, IntSupplier chosen, IntConsumer choose) {
		super(screen, x, y, w, h, name);
		this.labels = labels;
		this.chosen = chosen;
		this.choose = choose;
		this.size = size;
		this.inset = 3.5f;
		this.pill = memory;
		left = new float[labels.size()];
		wide = new float[labels.size()];
		warm = new float[labels.size()];
		float at = 0;
		for (int i = 0; i < left.length; i++) {
			left[i] = at;
			wide[i] = Canvas.width(labels.get(i), size, true) + padding * 2;
			at += wide[i];
		}
		if (at <= w - inset * 2) {
			// use all the room
			float extra = (w - inset * 2 - at) / left.length;
			for (int i = 0; i < left.length; i++) {
				left[i] += extra * i;
				wide[i] += extra;
			}
			at = w - inset * 2;
		}
		total = at;
		int now = chosen.getAsInt();
		reveal(now);
		scroll = scrollTo;
		if (pill[1] <= 0) {
			pill[0] = left[now];
			pill[1] = wide[now];
		}
	}

	/** With a dark sunken background, for places without a glass plate. */
	public Segments well() {
		well = true;
		return this;
	}

	/** The width that fits all choices without scrolling. */
	public static float widthOf(List<String> labels, float size, float padding) {
		float w = 7;
		for (String l : labels) w += Canvas.width(l, size, true) + padding * 2;
		return w;
	}

	private float room() {
		return w - inset * 2;
	}

	private float limited(float v) {
		return Math.max(0, Math.min(total - room(), v));
	}

	private void reveal(int i) {
		scrollTo = limited(Math.max(Math.min(scrollTo, left[i] - 40), left[i] + wide[i] + 40 - room()));
	}

	private int at(float px) {
		float v = px - x - inset + scroll;
		for (int i = 0; i < left.length; i++) if (v >= left[i] && v < left[i] + wide[i]) return i;
		return -1;
	}

	/** Where a choice is, for the self test. */
	public float[] box(String label) {
		int i = labels.indexOf(label);
		return i < 0 ? null : new float[]{x + inset + left[i] - scroll, y, wide[i], h};
	}

	@Override
	protected void press(float px, float py) {
		pressed = at(px);
		grabX = px;
		grabScroll = scroll;
		moved = false;
		if (total <= room()) pick(pressed);
	}

	private void pick(int i) {
		pressed = -1;
		if (i < 0 || i == chosen.getAsInt()) return;
		reveal(i);
		choose.accept(i);
	}

	@Override
	protected void drag(float px, float py) {
		if (total <= room()) return;
		if (Math.abs(px - grabX) > 5) moved = true;
		if (moved) scroll = scrollTo = limited(grabScroll + grabX - px);
	}

	@Override
	protected boolean wheel(double amount) {
		if (total <= room()) return false;
		scrollTo = limited(scrollTo - (float) amount * 90);
		return true;
	}

	@Override
	protected boolean nudge(int direction) {
		int i = chosen.getAsInt() + direction;
		if (i >= 0 && i < left.length) pick(i);
		return true;
	}

	@Override
	protected void draw(Canvas c) {
		// a strip that can be dragged chooses when the button is released
		if (pressed >= 0 && !held()) {
			int i = pressed;
			pressed = -1;
			if (!moved) pick(i);
		}
		scroll = screen.approach(scroll, scrollTo, 14);
		int now = chosen.getAsInt();
		pill[0] = screen.approach(pill[0], left[now], 18);
		pill[1] = screen.approach(pill[1], wide[now], 18);
		float ox = x + inset - scroll, r = (h - inset * 2) / 2;
		if (well) c.round(Style.WELL, x, y, w, h, h / 2);
		boolean cut = total > room() + 1;
		if (cut) c.clip(x + 2, y - 10, w - 4, h + 20);
		c.round(Style.ON, ox + pill[0], y + inset, pill[1], h - inset * 2, r);
		int under = hover() ? at(mx()) : -1;
		for (int i = 0; i < left.length; i++) {
			warm[i] = screen.approach(warm[i], i == under && i != now ? 1 : 0, 16);
			float lx = ox + left[i];
			if (lx > x + w || lx + wide[i] < x) continue;
			if (warm[i] > 0.01f) {
				c.alpha(warm[i]);
				c.round(Style.HOVER, lx, y + inset, wide[i], h - inset * 2, r);
				c.alpha(1);
			}
			// dark letters where the bright pill is
			float covered = Math.max(0, Math.min(lx + wide[i], ox + pill[0] + pill[1]) - Math.max(lx, ox + pill[0])) / wide[i];
			int color = Canvas.mix(Canvas.mix(GlassScreen.TEXT, GlassScreen.WHITE, warm[i]), GlassScreen.DARK, covered * covered);
			if (cut) c.alpha(Math.min(1, Math.max(0.12f, Math.min(lx + wide[i] - x, x + w - lx) / Math.min(60, wide[i]))));
			c.center(labels.get(i), lx + wide[i] / 2, y + h / 2, size, true, color);
			c.alpha(1);
		}
		c.unclip();
		if (keyboard()) c.round(Style.FRAME_HOT, x, y, w, h, h / 2);
	}
}

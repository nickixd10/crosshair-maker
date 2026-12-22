package com.crosshairmaker.glass;

/** An area with more content than fits: wheel, scroll bar, and soft edges. */
public abstract class Scroll extends Glass {
	private static final float BAR = 6, EDGE = 18;
	private float offset, target;
	private float grab = -1;
	private float bar;
	private boolean placed;

	protected Scroll(GlassScreen screen, float x, float y, float w, float h, String name) {
		super(screen, x, y, w, h, name);
	}

	protected abstract float contentHeight();

	/** Draws the content; everything moves up by {@link #offset()}. */
	protected abstract void content(Canvas c);

	/** A click on the content (not on the scroll bar), y without scrolling. */
	protected abstract void click(float x, float y);

	/** The width for the content; the scroll bar is at the right of it. */
	protected float room() {
		return w - BAR - 8;
	}

	public final float offset() {
		return offset;
	}

	public final boolean moving() {
		return Math.abs(offset - target) > 0.5f;
	}

	private float most() {
		return Math.max(0, contentHeight() - h);
	}

	public final void scrollTo(float v, boolean now) {
		target = Math.max(0, Math.min(most(), v));
		if (now) offset = target;
	}

	/** Scrolls just enough to see this part of the content. */
	public final void reveal(float top, float bottom, boolean now) {
		if (top < target + EDGE) scrollTo(top - EDGE, now);
		else if (bottom > target + h - EDGE) scrollTo(bottom - h + EDGE, now);
	}

	@Override
	protected boolean wheel(double amount) {
		scrollTo(target - (float) amount * 70, false);
		return true;
	}

	private float barHeight() {
		return Math.max(36, h * h / contentHeight());
	}

	@Override
	protected void press(float px, float py) {
		if (px >= x + w - BAR - 7 && most() > 0) {
			float bh = barHeight(), by = y + (h - bh) * offset / most();
			grab = py >= by && py < by + bh ? py - by : bh / 2;
			drag(px, py);
			return;
		}
		grab = -1;
		click(px, py + offset);
	}

	@Override
	protected void drag(float px, float py) {
		if (grab < 0) return;
		float bh = barHeight();
		scrollTo((py - grab - y) / (h - bh) * most(), true);
	}

	/** The mouse over the content, y without scrolling; -1 if it is not there. */
	protected final float contentMouse() {
		return hover() && mx() < x + w - BAR - 7 ? my() + offset : -1;
	}

	@Override
	protected final void draw(Canvas c) {
		if (!held()) grab = -1;
		target = Math.max(0, Math.min(most(), target));
		offset = screen.approach(offset, target, 16);
		c.clip(x - 14, y, w + 28, h);
		content(c);
		c.unclip();
		// the content fades out at the edges: the backdrop comes back row by row
		Texture back = screen.gallery.backdrop();
		if (back != null) {
			fade(c, back, y, Math.min(1, offset / EDGE), false);
			fade(c, back, y + h - EDGE, Math.min(1, (most() - offset) / EDGE), true);
		}
		if (most() > 0) {
			float bh = barHeight(), by = y + (h - bh) * offset / most();
			bar = screen.approach(bar, grab >= 0 || hover() && mx() >= x + w - BAR - 7 ? 1 : 0, 14);
			c.alpha(0.55f + 0.45f * bar);
			c.round(Style.SCROLL, x + w - BAR, by, BAR, bh, BAR / 2);
		}
	}

	private void fade(Canvas c, Texture back, float top, float strength, boolean down) {
		if (strength <= 0) return;
		int from = c.px(top), to = c.px(top + EDGE), x0 = c.px(x - 14), x1 = c.px(x + w - BAR - 4), step = Math.max(1, (to - from) / 16);
		for (int row = from; row < to; row += step) {
			float t = (row - from + step / 2f) / (to - from);
			if (!down) t = 1 - t;
			c.part(back, x0, row, x1 - x0, Math.min(step, to - row), strength * t * t * (3 - 2 * t));
		}
	}
}

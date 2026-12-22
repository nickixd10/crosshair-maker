package com.crosshairmaker.gui;

import com.crosshairmaker.render.Painter;
import net.minecraft.network.chat.Component;

/** A sunken box with content that scrolls smoothly, and a scroll bar you can drag. */
public abstract class ScrollPane extends CanvasButton {
	protected static final int BAR = 7;
	private double scroll, target;
	private boolean draggingBar;
	private double grab;

	protected ScrollPane(int x, int y, int w, int h, String name) {
		super(x, y, w, h, Component.literal(name));
	}

	/** Height of everything, in GUI pixels. */
	protected abstract int contentHeight();

	/** Draws the content; its top is at y (which moves while scrolling). mouse is outside when nothing is hovered. */
	protected abstract void paintContent(Painter p, int x, int y, int w, int mouseX, int mouseY);

	/** Click at a position relative to the top left of the content. */
	protected abstract void clickContent(double x, double y);

	/** How far one notch of the mouse wheel goes. */
	protected int wheelStep() {
		return 28;
	}

	protected int innerWidth() {
		return getWidth() - 2 - BAR;
	}

	protected int viewHeight() {
		return getHeight() - 2;
	}

	private double maxScroll() {
		return Math.max(0, contentHeight() - viewHeight());
	}

	public double scrollPosition() {
		return target;
	}

	/** Jumps without the smooth movement. */
	public void restoreScroll(double v) {
		scroll = target = Math.max(0, Math.min(maxScroll(), v));
	}

	/** Scrolls just far enough to show this part of the content. */
	public void reveal(int top, int bottom) {
		double t = target;
		if (top < t) t = top;
		if (bottom > t + viewHeight()) t = bottom - viewHeight();
		restoreScroll(t);
	}

	@Override
	protected void mouseDown(double mouseX, double mouseY) {
		draggingBar = maxScroll() > 0 && mouseX >= getX() + getWidth() - BAR - 1;
		if (draggingBar) {
			int[] thumb = thumb();
			grab = mouseY >= thumb[0] && mouseY < thumb[0] + thumb[1] ? mouseY - thumb[0] : thumb[1] / 2.0;
			mouseDrag(mouseX, mouseY);
		} else {
			clickContent(mouseX - getX() - 1, mouseY - getY() - 1 + scroll);
		}
	}

	@Override
	protected void mouseDrag(double mouseX, double mouseY) {
		if (!draggingBar) return;
		int[] thumb = thumb();
		double room = viewHeight() - thumb[1];
		if (room > 0) restoreScroll((mouseY - grab - getY() - 1) / room * maxScroll());
	}

	@Override
	protected boolean wheel(double amount) {
		target = Math.max(0, Math.min(maxScroll(), target - amount * wheelStep()));
		return true;
	}

	/** {y, height} of the handle. */
	private int[] thumb() {
		int view = viewHeight();
		int h = Math.max(14, (int) Math.round(view * (double) view / Math.max(view, contentHeight())));
		int y = maxScroll() <= 0 ? 0 : (int) Math.round((view - h) * scroll / maxScroll());
		return new int[]{getY() + 1 + y, h};
	}

	@Override
	protected void paint(Painter p, int mouseX, int mouseY) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		target = Math.max(0, Math.min(maxScroll(), target));
		scroll += (target - scroll) * 0.4;
		if (Math.abs(target - scroll) < 0.6) scroll = target;
		Theme.well(p, x, y, w, h);
		boolean inside = contains(mouseX, mouseY) && mouseX < x + w - BAR - 1 && mouseY > y && mouseY < y + h - 1;
		p.clip(x + 1, y + 1, x + w - 1, y + h - 1);
		paintContent(p, x + 1, y + 1 - (int) Math.round(scroll), innerWidth(), inside ? mouseX : -9999, inside ? mouseY : -9999);
		p.unclip();
		int bx = x + w - BAR;
		p.fill(bx - 1, y + 1, bx, y + h - 1, Theme.WELL_LO);
		p.fill(bx, y + 1, x + w - 1, y + h - 1, Theme.BODY_LO);
		if (maxScroll() > 0) {
			int[] t = thumb();
			boolean hot = draggingBar && isFocused() || contains(mouseX, mouseY) && mouseX >= bx;
			p.fill(bx, t[0], x + w - 1, t[0] + t[1], hot ? Theme.AMETHYST_HI : Theme.AMETHYST);
			p.fill(bx, t[0] + t[1] - 2, x + w - 1, t[0] + t[1], Theme.AMETHYST_LO);
			p.fill(bx + 1, t[0] + t[1] / 2 - 2, x + w - 2, t[0] + t[1] / 2 - 1, Theme.AMETHYST_LO);
			p.fill(bx + 1, t[0] + t[1] / 2, x + w - 2, t[0] + t[1] / 2 + 1, Theme.AMETHYST_LO);
		}
		Theme.focus(p, this);
	}
}

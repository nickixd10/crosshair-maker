package com.crosshairmaker.render;

/**
 * The few drawing calls the mod needs. Minecraft's drawing class changed name and methods
 * between versions, so each group of versions has its own GfxPainter (variants/gfx-*).
 */
public interface Painter {
	/** Fills the rectangle x1 <= x < x2, y1 <= y < y2 with a 0xAARRGGBB color. */
	void fill(int x1, int y1, int x2, int y2, int argb);

	/** Draws text with a shadow. */
	void text(String text, int x, int y, int argb);

	int textWidth(String text);

	/** Scales everything drawn until {@link #pop()}. */
	void pushScale(float scale);

	void pop();
}

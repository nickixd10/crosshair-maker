package com.crosshairmaker.render;

import net.minecraft.resources.Identifier;

/**
 * The few drawing calls the mod needs. Minecraft's drawing class changed name and methods
 * between versions, so each group of versions has its own GfxPainter (variants/gfx-*).
 */
public interface Painter {
	/** Fills the rectangle x1 <= x < x2, y1 <= y < y2 with a 0xAARRGGBB color. */
	void fill(int x1, int y1, int x2, int y2, int argb);

	void text(String text, int x, int y, int argb, boolean shadow);

	/** Draws text with a shadow. */
	default void text(String text, int x, int y, int argb) {
		text(text, x, y, argb, true);
	}

	int textWidth(String text);

	/** Draws the part (u, v, uw, vh) of a texture of tw x th pixels in the box (x, y, w, h), multiplied by a color. */
	void image(Identifier texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int tw, int th, int argb);

	/** Only draws inside this rectangle until {@link #unclip()}. */
	void clip(int x1, int y1, int x2, int y2);

	void unclip();

	/** Scales everything drawn until {@link #pop()}. */
	void pushScale(float scale);

	void pop();
}

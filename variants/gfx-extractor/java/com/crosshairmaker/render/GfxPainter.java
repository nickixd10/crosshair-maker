package com.crosshairmaker.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Minecraft 26.1+: GuiGraphicsExtractor. */
public final class GfxPainter implements Painter {
	private final GuiGraphicsExtractor g;

	public GfxPainter(GuiGraphicsExtractor g) {
		this.g = g;
	}

	@Override
	public void fill(int x1, int y1, int x2, int y2, int argb) {
		g.fill(x1, y1, x2, y2, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb, boolean shadow) {
		g.text(Minecraft.getInstance().font, text, x, y, argb, shadow);
	}

	@Override
	public int textWidth(String text) {
		return Minecraft.getInstance().font.width(text);
	}

	@Override
	public void clip(int x1, int y1, int x2, int y2) {
		g.enableScissor(x1, y1, x2, y2);
	}

	@Override
	public void unclip() {
		g.disableScissor();
	}

	@Override
	public void pushScale(float scale) {
		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
	}

	@Override
	public void pop() {
		g.pose().popMatrix();
	}

	@Override
	public void image(Identifier texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int tw, int th, int argb) {
		Blit.draw(g, texture, x, y, w, h, u, v, uw, vh, tw, th, argb);
	}
}

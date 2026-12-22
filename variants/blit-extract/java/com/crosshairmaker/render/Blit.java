package com.crosshairmaker.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Draws a part of a texture. Minecraft 26.1 - 26.3. */
final class Blit {
	private Blit() {}

	static void draw(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int tw, int th, int argb) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, uw, vh, tw, th, argb);
	}
}

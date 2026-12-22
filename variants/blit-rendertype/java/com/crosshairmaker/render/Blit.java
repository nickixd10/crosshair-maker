package com.crosshairmaker.render;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.Identifier;

/** Draws a part of a texture. Minecraft 1.21.2 - 1.21.5. */
final class Blit {
	private Blit() {}

	static void draw(GuiGraphics g, Identifier texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int tw, int th, int argb) {
		g.blit(RenderType::guiTextured, texture, x, y, u, v, w, h, uw, vh, tw, th, argb);
	}
}

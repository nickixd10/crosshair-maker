package com.crosshairmaker.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** Draws a part of a texture. Minecraft 1.20 - 1.21.1: the color is a setting of the graphics object. */
final class Blit {
	private Blit() {}

	static void draw(GuiGraphics g, Identifier texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int tw, int th, int argb) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		g.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
		g.blit(texture, x, y, w, h, u, v, uw, vh, tw, th);
		g.setColor(1, 1, 1, 1);
	}
}

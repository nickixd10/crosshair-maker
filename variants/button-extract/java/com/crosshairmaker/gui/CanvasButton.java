package com.crosshairmaker.gui;

import com.crosshairmaker.render.GfxPainter;
import com.crosshairmaker.render.Painter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A button that draws its own picture through a {@link Painter} (preset tiles, color swatches,
 * the preview and the pixel editor). With frame = false no button background is drawn.
 * Minecraft 26.1+ version.
 */
public abstract class CanvasButton extends Button {
	private final boolean frame;

	protected CanvasButton(int x, int y, int width, int height, Component name, boolean frame, OnPress onPress) {
		super(x, y, width, height, name, onPress, DEFAULT_NARRATION);
		this.frame = frame;
	}

	/** Draws the contents. mouseX / mouseY are in GUI coordinates. */
	protected abstract void paint(Painter p, int mouseX, int mouseY);

	public boolean contains(int mouseX, int mouseY) {
		return mouseX >= getX() && mouseY >= getY() && mouseX < getX() + getWidth() && mouseY < getY() + getHeight();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (frame) extractDefaultSprite(graphics);
		paint(new GfxPainter(graphics), mouseX, mouseY);
	}
}

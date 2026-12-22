package com.crosshairmaker.gui;

import com.crosshairmaker.render.GfxPainter;
import com.crosshairmaker.render.Painter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/**
 * A widget that draws its own picture through a {@link Painter} and gets the mouse as plain
 * coordinates, so the rest of the interface is the same code on every Minecraft version.
 * Minecraft 1.20 - 1.21.8 version.
 */
public abstract class CanvasButton extends Button {
	private boolean held;

	protected CanvasButton(int x, int y, int width, int height, Component name) {
		super(x, y, width, height, name, b -> {
		}, DEFAULT_NARRATION);
	}

	/** True between a click on this widget and the release of the button. */
	protected boolean held() {
		return held;
	}

	/** Draws the widget. mouseX / mouseY are in GUI coordinates. */
	protected abstract void paint(Painter p, int mouseX, int mouseY);

	/** Left click inside the widget. */
	protected void mouseDown(double mouseX, double mouseY) {
		activate();
	}

	/** The mouse moved while the button is held down after a click on this widget. */
	protected void mouseDrag(double mouseX, double mouseY) {
	}

	/** Enter or space while the widget has the keyboard focus. */
	protected void activate() {
	}

	/** Mouse wheel over the widget (positive = up). Returns false if it does nothing with it. */
	protected boolean wheel(double amount) {
		return false;
	}

	/** Left (-1) or right (1) arrow key while the widget has the keyboard focus. */
	protected boolean nudge(int direction) {
		return false;
	}

	/** Pictures that cannot be clicked: no hand cursor and no click sound. */
	protected boolean decoration() {
		return false;
	}

	/** Widgets that play their own sound. */
	protected boolean silent() {
		return false;
	}

	public boolean contains(double mouseX, double mouseY) {
		return mouseX >= getX() && mouseY >= getY() && mouseX < getX() + getWidth() && mouseY < getY() + getHeight();
	}

	@Override
	public boolean isHovered() {
		return !decoration() && super.isHovered();
	}

	@Override
	public void playDownSound(SoundManager sounds) {
		if (!silent()) super.playDownSound(sounds);
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		held = true;
		mouseDown(mouseX, mouseY);
	}

	/** Minecraft skips mouse moves when a frame takes long: go to the final position as well. */
	@Override
	public void onRelease(double mouseX, double mouseY) {
		if (held) mouseDrag(mouseX, mouseY);
		held = false;
	}

	@Override
	protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
		mouseDrag(mouseX, mouseY);
	}

	@Override
	public void onPress() {
		activate();
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		if (isFocused() && (key == 263 || key == 262) && nudge(key == 263 ? -1 : 1)) return true;
		return super.keyPressed(key, scanCode, modifiers);
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		paint(new GfxPainter(graphics), mouseX, mouseY);
	}
}

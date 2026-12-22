package com.crosshairmaker.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 1.20.1: screens must draw their own (dimmed) background, and the wheel has one direction. */
public abstract class ScreenBase extends Screen {
	protected ScreenBase(Component title) {
		super(title);
	}

	/** Mouse wheel (positive = up). Goes to the widget under the mouse. */
	protected boolean wheel(double mouseX, double mouseY, double amount) {
		for (GuiEventListener child : children()) {
			if (child instanceof CanvasButton b && b.active && b.contains(mouseX, mouseY) && b.wheel(amount)) return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		return wheel(mouseX, mouseY, amount) || super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		renderBackground(graphics);
		super.render(graphics, mouseX, mouseY, delta);
	}
}

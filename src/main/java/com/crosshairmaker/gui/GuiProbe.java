package com.crosshairmaker.gui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/** Lets the self test find things on a screen. */
public final class GuiProbe {
	private GuiProbe() {}

	/** {x, y, width, height} of the widget with this name in GUI pixels, or null. */
	public static int[] find(Screen screen, String name) {
		AbstractWidget w = widget(screen, name);
		return w == null ? null : new int[]{w.getX(), w.getY(), w.getWidth(), w.getHeight()};
	}

	public static double scroll(Screen screen, String name) {
		return widget(screen, name) instanceof ScrollPane s ? s.scrollPosition() : -1;
	}

	private static AbstractWidget widget(Screen screen, String name) {
		if (screen == null) return null;
		for (GuiEventListener child : screen.children()) {
			if (child instanceof AbstractWidget w && w.getMessage().getString().equals(name)) return w;
		}
		return null;
	}
}

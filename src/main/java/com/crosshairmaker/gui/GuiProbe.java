package com.crosshairmaker.gui;

import com.crosshairmaker.config.Presets;
import com.crosshairmaker.glass.Field;
import com.crosshairmaker.glass.Scroll;
import com.crosshairmaker.glass.Segments;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/** Lets the self test find things on a screen. */
public final class GuiProbe {
	private GuiProbe() {}

	/**
	 * {x, y, width, height} of a widget in GUI coordinates, or null.
	 * "Pages/Draw" is a choice in a row of choices, "Crosshairs/3" the third card that is visible.
	 */
	public static double[] find(Screen screen, String name) {
		int slash = name.indexOf('/');
		AbstractWidget w = widget(screen, slash < 0 ? name : name.substring(0, slash));
		if (w == null) return null;
		if (slash < 0) return new double[]{w.getX(), w.getY(), w.getWidth(), w.getHeight()};
		String part = name.substring(slash + 1);
		float[] box = w instanceof Segments s ? s.box(part) : w instanceof CrosshairGrid g ? g.box(g.firstVisible() + Integer.parseInt(part)) : null;
		if (box == null) return null;
		double k = ((CrosshairScreen) screen).guiPerUnit();
		return new double[]{box[0] * k, box[1] * k, box[2] * k, box[3] * k};
	}

	public static double scroll(Screen screen, String name) {
		return widget(screen, name) instanceof Scroll s ? s.offset() : -1;
	}

	public static boolean moving(Screen screen, String name) {
		return widget(screen, name) instanceof Scroll s && s.moving();
	}

	/** The text of an input field. */
	public static String text(Screen screen, String name) {
		return widget(screen, name) instanceof Field f ? f.value() : null;
	}

	/** Do the keys go to this input field? */
	public static boolean typing(Screen screen, String name) {
		return widget(screen, name) instanceof Field f && f.typing();
	}

	/** The names of the crosshairs that the library shows now. */
	public static List<String> shown(Screen screen) {
		return widget(screen, "Crosshairs") instanceof CrosshairGrid g ? g.shown().stream().map(Presets.Preset::name).toList() : List.of();
	}

	private static AbstractWidget widget(Screen screen, String name) {
		if (screen == null) return null;
		for (GuiEventListener child : screen.children()) {
			if (child instanceof AbstractWidget w && w.getMessage().getString().equals(name)) return w;
		}
		return null;
	}
}

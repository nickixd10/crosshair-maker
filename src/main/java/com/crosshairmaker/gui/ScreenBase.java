package com.crosshairmaker.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Base class of the settings screen. Versions that need extra drawing code (for example a background
 * on 1.20.1) replace this file in versions/<mc>/src/main/java.
 */
public abstract class ScreenBase extends Screen {
	protected ScreenBase(Component title) {
		super(title);
	}
}

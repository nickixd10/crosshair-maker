package com.crosshairmaker.gui;

import com.crosshairmaker.render.Painter;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;

/** Text or decoration that cannot be clicked. */
public final class Picture extends CanvasButton {
	private final Consumer<Painter> painter;

	public Picture(int x, int y, int w, int h, Consumer<Painter> painter) {
		super(x, y, w, h, Component.empty());
		this.painter = painter;
		this.active = false;
	}

	@Override
	protected boolean decoration() {
		return true;
	}

	@Override
	protected void paint(Painter p, int mouseX, int mouseY) {
		painter.accept(p);
	}
}

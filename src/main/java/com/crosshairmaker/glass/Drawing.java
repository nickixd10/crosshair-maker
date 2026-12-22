package com.crosshairmaker.glass;

import java.util.function.Consumer;

/** Something to look at only. */
public final class Drawing extends Glass {
	private final Consumer<Canvas> painter;

	public Drawing(GlassScreen screen, float x, float y, float w, float h, Consumer<Canvas> painter) {
		super(screen, x, y, w, h, "");
		this.painter = painter;
		this.active = false;
	}

	@Override
	protected boolean decoration() {
		return true;
	}

	@Override
	protected void draw(Canvas c) {
		painter.accept(c);
	}
}

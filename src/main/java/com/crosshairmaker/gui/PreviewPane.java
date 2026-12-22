package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.CrosshairRaster;
import com.crosshairmaker.render.Painter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** The crosshair enlarged on a landscape. */
final class PreviewPane extends CanvasButton {
	PreviewPane(int x, int y, int w, int h) {
		super(x, y, w, h, Component.literal("Preview"));
		setTooltip(Tooltip.create(Component.literal("Point at it to see the aim color, click to see the hit marker.")));
	}

	@Override
	protected void activate() {
		CrosshairHud.showHitMarker();
	}

	@Override
	protected boolean silent() {
		return true;
	}

	@Override
	protected void paint(Painter p, int mouseX, int mouseY) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		p.fill(x, y, x + w, y + h, Theme.INK);
		p.fill(x + 1, y + h - 1, x + w, y + h, Theme.WELL_HI);
		p.fill(x + w - 1, y + 1, x + w, y + h, Theme.WELL_HI);
		p.clip(x + 1, y + 1, x + w - 1, y + h - 1);
		CrosshairScreen.backdrop.draw(p, x + 1, y + 1, w - 2, h - 2, 2);
		CmConfig c = CmConfig.get();
		int cx = x + w / 2, cy = y + h / 2;
		if (!c.enabled) {
			vanilla(p, cx, cy, 5);
		} else {
			long hitAge = CrosshairHud.hitAge();
			if (hitAge >= CrosshairHud.HIT_MARKER_MS || !c.hitMarker) hitAge = -1;
			boolean aim = c.targetColorEnabled && isHovered();
			// the gap opens and closes to show what "dynamic" means
			int extra = c.dynamicGap ? (int) Math.round(1.5 - 1.5 * Math.cos(System.currentTimeMillis() / 320.0)) : 0;
			CrosshairRaster still = CrosshairHud.raster(c, 0);
			CrosshairRaster r = extra == 0 ? still : CrosshairRaster.build(c, extra);
			int cell = Math.max(1, Math.min(7, (Math.min(w, h) - 10) / (still.size + (c.dynamicGap ? 6 : 0))));
			CrosshairHud.draw(p, r, cx - cell / 2, cy - cell / 2, cell, aim ? c.targetColor : c.color, !aim, c, hitAge);
		}
		p.unclip();
		Theme.focus(p, this);
	}

	/** A small box with the crosshair exactly as big as it will be on the screen. */
	static void paintRealSize(Painter p, int x, int y, int size) {
		p.fill(x, y, x + size, y + size, Theme.INK);
		p.clip(x + 1, y + 1, x + size - 1, y + size - 1);
		CrosshairScreen.backdrop.draw(p, x + 1, y + 1, size - 2, size - 2, 2);
		CmConfig c = CmConfig.get();
		if (!c.enabled) {
			vanilla(p, x + size / 2, y + size / 2, 1);
		} else {
			double guiScale = (double) Minecraft.getInstance().getWindow().getGuiScale();
			float scale = (float) (Math.max(1, Math.round(guiScale * c.size / 100.0)) / guiScale);
			p.pushScale(scale);
			CrosshairHud.draw(p, CrosshairHud.raster(c, 0), Math.round((x + size / 2f) / scale - 0.5f), Math.round((y + size / 2f) / scale - 0.5f), 1, c.color, c, -1);
			p.pop();
		}
		p.unclip();
	}

	/** A stand-in for the normal Minecraft crosshair. */
	static void vanilla(Painter p, int cx, int cy, int cell) {
		int o = cell / 2;
		p.fill(cx - 4 * cell - o, cy - o, cx + 5 * cell - o, cy + cell - o, 0xFFE4E4E4);
		p.fill(cx - o, cy - 4 * cell - o, cx + cell - o, cy + 5 * cell - o, 0xFFE4E4E4);
	}
}

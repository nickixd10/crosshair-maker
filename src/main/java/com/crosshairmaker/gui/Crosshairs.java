package com.crosshairmaker.gui;

import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.glass.Raster;
import com.crosshairmaker.render.CrosshairRaster;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Crosshairs on the cards of the library. */
final class Crosshairs {
	/** A stand-in for the normal Minecraft crosshair. */
	static final CmConfig VANILLA = new CmConfig();

	static {
		VANILLA.gap = 0;
		VANILLA.dot = true;
		VANILLA.outline = 0;
		VANILLA.color = 0xFFE4E4E4;
	}

	private Crosshairs() {}

	static CmConfig look(Presets.Preset p) {
		return p.isVanilla() ? VANILLA : p.look();
	}

	/** The glowing background of a card: in the color of the crosshair, or in the one of its group. */
	static String card(Presets.Preset p) {
		int c = look(p).color;
		float[] hsv = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
		boolean colored = hsv[1] > 0.35f && "shape".equals(look(p).mode);
		int card = colored ? new int[]{7, 4, 5, 6, 3, 2, 9, 0, 1}[Math.round(hsv[0] * 9) % 9] : new int[]{0, 2, 9, 1, 3, 4, 8}[p.group().ordinal()];
		return "card" + card;
	}

	/** Draws a crosshair with a soft shadow in the middle of a card. */
	static Supplier<Consumer<Raster>> on(CmConfig look) {
		return () -> {
			CrosshairRaster r = CrosshairRaster.build(look, 0);
			int main = look.color, edge = look.outlineColor;
			return out -> {
				int cell = Math.max(1, Math.min(Math.round(out.h / 21f), (int) (out.h * 0.66f / r.size)));
				int left = (out.w - cell) / 2 - r.half * cell, top = Math.round(out.h * 0.45f) - cell / 2 - r.half * cell;
				Raster shadow = new Raster(out.w, out.h);
				cells(r, main, edge, left, top + cell, cell, out.w, out.h, (i, c) -> shadow.px[i] = 0xFFFFFFFF);
				Raster soft = shadow.blurred(Math.max(1, cell));
				for (int i = 0; i < out.px.length; i++) {
					int dark = (soft.px[i] & 255) * 150 / 255;
					if (dark > 0) out.px[i] = Raster.over(out.px[i], dark << 24 | 0x080214);
				}
				cells(r, main, edge, left, top, cell, out.w, out.h, (i, c) -> out.px[i] = Raster.over(out.px[i], c));
			};
		};
	}

	private interface Pixel {
		void put(int index, int argb);
	}

	private static void cells(CrosshairRaster r, int main, int edge, int left, int top, int cell, int w, int h, Pixel pixel) {
		for (int y = Math.max(0, top); y < Math.min(h, top + r.size * cell); y++) {
			for (int x = Math.max(0, left); x < Math.min(w, left + r.size * cell); x++) {
				int c = r.colorAt((x - left) / cell, (y - top) / cell, main, edge, true);
				if (c >>> 24 != 0) pixel.put(y * w + x, c);
			}
		}
	}
}

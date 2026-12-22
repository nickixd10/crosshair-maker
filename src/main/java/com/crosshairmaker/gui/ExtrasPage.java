package com.crosshairmaker.gui;

import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.glass.Canvas;
import com.crosshairmaker.glass.Drawing;
import com.crosshairmaker.glass.GlassScreen;
import com.crosshairmaker.glass.Pill;
import com.crosshairmaker.glass.Style;
import com.crosshairmaker.glass.Toggle;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** Switches, share codes and the folder with own crosshairs. */
final class ExtrasPage {
	private ExtrasPage() {}

	static void build(CrosshairScreen s, float x, float y, float w, float h) {
		float gap = 10, cw = (w - gap) / 2, th = Math.min(110, (h - gap * 2) / 3), rx = x + cw + gap;
		toggle(s, x, y, cw, th, "maximize", "Dynamic gap", "The arms spread while you move", () -> CmConfig.get().dynamicGap, v -> CmConfig.get().dynamicGap = v);
		toggle(s, x, y + th + gap, cw, th, "zap", "Hit marker", "A small X when you hit something", () -> CmConfig.get().hitMarker, v -> CmConfig.get().hitMarker = v);
		toggle(s, x, y + (th + gap) * 2, cw, th, "target", "Aim color", "Another color while you aim at a mob or player", () -> CmConfig.get().targetColorEnabled, v -> CmConfig.get().targetColorEnabled = v);

		tile(s, rx, y, cw, th, "copy", "Share", "Send your crosshair as a code", 212);
		pill(s, rx + cw - 212, y, th, 96, "copy", "Copy code", () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(CmConfig.get().toCode());
			s.toast("Code copied, send it to a friend");
		}).tip("Copies this crosshair as a text code");
		pill(s, rx + cw - 110, y, th, 96, "clipboard-paste", "Paste code", () -> {
			CmConfig pasted = CmConfig.fromCode(Minecraft.getInstance().keyboardHandler.getClipboard());
			if (pasted == null) {
				s.toast("No crosshair code on the clipboard");
				return;
			}
			CmConfig c = CmConfig.get();
			c.copyLookFrom(pasted);
			c.enabled = true;
			CmConfig.changed();
			s.toast("Crosshair pasted");
		}).tip("Loads a crosshair code from the clipboard");

		float y2 = y + th + gap;
		tile(s, rx, y2, cw, th, "image", "Your own images", "Small .png files", 212);
		pill(s, rx + cw - 212, y2, th, 96, "folder-open", "Folder", () -> {
			CustomCrosshairs.reload();
			Compat.openFolder(CustomCrosshairs.folder());
		}).tip("Put .png files here, up to 64 x 64 pixels with a transparent background");
		pill(s, rx + cw - 110, y2, th, 96, "refresh-cw", "Reload", () -> {
			CustomCrosshairs.reload();
			CmConfig.changed();
			int n = CustomCrosshairs.list().size();
			s.toast(n == 1 ? "1 own crosshair found" : n + " own crosshairs found");
		}).tip("Looks for new files in the folder");

		float y3 = y2 + th + gap;
		tile(s, rx, y3, cw, th, "rotate-ccw", "Start over", "Undo brings everything back", 160);
		pill(s, rx + cw - 154, y3, th, 140, "rotate-ccw", "Reset everything", () -> {
			CmConfig.reset();
			s.toast("Back to the default. Undo brings it back");
			s.refresh();
		});
	}

	private static void toggle(CrosshairScreen s, float x, float y, float w, float h, String icon, String label, String note, BooleanSupplier value, Consumer<Boolean> setter) {
		s.add(new Toggle(s, x, y, w, h, icon, label, note, value, v -> {
			setter.accept(v);
			CmConfig.changed();
		}));
	}

	private static Pill pill(CrosshairScreen s, float x, float y, float tile, float w, String icon, String text, Runnable action) {
		return s.add(Pill.text(s, x, y + tile / 2 - 16, w, 32, Pill.Kind.SOFT, icon, text, action));
	}

	private static void tile(CrosshairScreen s, float x, float y, float w, float h, String icon, String label, String note, float buttons) {
		s.add(new Drawing(s, x, y, w, h, c -> {
			c.round(Style.TILE, x, y, w, h, 16);
			c.icon(icon, x + 28, y + h / 2, 19, GlassScreen.LILAC);
			float room = w - 52 - buttons - 10;
			c.text(Canvas.fit(label, 13.5f, true, room), x + 52, y + h / 2 - 8.5f, 13.5f, true, GlassScreen.TEXT);
			c.text(Canvas.fit(note, 11.5f, false, room), x + 52, y + h / 2 + 9, 11.5f, false, GlassScreen.MUTED);
		}));
	}
}

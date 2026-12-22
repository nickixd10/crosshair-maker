package com.crosshairmaker.gui;

import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import net.minecraft.client.Minecraft;

/** Switches, share codes and the folder with own crosshairs. */
final class ExtrasPage {
	private ExtrasPage() {}

	static void build(CrosshairScreen s, int x, int y, int w, int h) {
		int row = 22;
		s.add(new SwitchRow(x, y, w, row, "Dynamic gap", "Arms spread while you move", () -> CmConfig.get().dynamicGap, v -> {
			CmConfig.get().dynamicGap = v;
			CmConfig.changed();
		}));
		s.add(new SwitchRow(x, y + row + 2, w, row, "Hit marker", "An X when you hit something", () -> CmConfig.get().hitMarker, v -> {
			CmConfig.get().hitMarker = v;
			CmConfig.changed();
		}));
		s.add(new SwitchRow(x, y + (row + 2) * 2, w, row, "Aim color", "Changes when aiming at a mob", () -> CmConfig.get().targetColorEnabled, v -> {
			CmConfig.get().targetColorEnabled = v;
			CmConfig.changed();
		}));
		int cy = y + (row + 2) * 3 + 4, half = (w - 3) / 2, space = Math.max(3, Math.min(9, (h - 76 - 4 * 17 - 40) / 4));
		int shareY = cy;
		s.add(new Picture(x, shareY, w, 9, p -> Theme.heading(p, "Share", x, shareY, w)));
		cy += 12;
		s.add(new FlatButton(x, cy, half, 17, Icon.COPY, "Copy code", () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(CmConfig.get().toCode());
			s.say("Code copied, send it to a friend");
		}).tip("Copies this crosshair as a text code"));
		s.add(new FlatButton(x + half + 3, cy, w - half - 3, 17, Icon.PASTE, "Paste code", () -> {
			CmConfig pasted = CmConfig.fromCode(Minecraft.getInstance().keyboardHandler.getClipboard());
			if (pasted == null) {
				s.say("No crosshair code on the clipboard");
				return;
			}
			CmConfig c = CmConfig.get();
			c.copyLookFrom(pasted);
			c.enabled = true;
			CmConfig.changed();
			s.say("Crosshair pasted");
		}).tip("Loads a crosshair code from the clipboard"));
		cy += 17 + space;
		int ownY = cy;
		s.add(new Picture(x, ownY, w, 9, p -> Theme.heading(p, "Your own images", x, ownY, w)));
		cy += 12;
		s.add(new FlatButton(x, cy, half, 17, Icon.FOLDER, "Folder", () -> {
			CustomCrosshairs.reload();
			Compat.openFolder(CustomCrosshairs.folder());
		}).tip("Put .png files here, up to 64 x 64 pixels with a transparent background"));
		s.add(new FlatButton(x + half + 3, cy, w - half - 3, 17, Icon.RELOAD, "Reload", () -> {
			CustomCrosshairs.reload();
			CmConfig.changed();
			int n = CustomCrosshairs.list().size();
			s.say(n == 1 ? "1 own crosshair found" : n + " own crosshairs found");
		}).tip("Looks for new files in the folder"));
		s.add(FlatButton.text(x, y + h - 16, w, 16, "Reset everything", () -> {
			CmConfig.reset();
			s.say("Back to the default. Undo brings it back");
			s.refresh();
		}));
	}
}

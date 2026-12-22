package com.crosshairmaker;

import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.gui.CrosshairScreen;
import com.crosshairmaker.gui.GuiProbe;
import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.CrosshairRaster;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * Developer self-test, only active when the environment variable CM_SELFTEST=1 is set
 * (never during normal play). It creates a creative world, checks that the mod draws the
 * crosshair (and leaves vanilla alone when turned off), the aim color and the hit marker, then
 * shows every preset and every editor tab. A test script takes the screenshots and moves the
 * mouse (see REQUESTS). Closes the game at the end.
 */
public final class SelfTest {
	private static final String TAG = "[CM-SELFTEST " + System.getenv("CM_VERSION") + "] ";
	/** Requests for the test script (one per line); it answers with a line in selftest-done.txt. */
	private static final String REQUESTS = "selftest-requests.txt", DONE = "selftest-done.txt";
	private static final float VIEW_PITCH = 25;
	private static final String[] TAB_PRESETS = {"classic", "scope", "x_cross", "amethyst", "competitive"};
	private static final List<String> SHOTS = List.of("classic", "scope", "sparkle", "wide_ring", "watermelon", "rainbow_ring");

	private static final List<Runnable> steps = new ArrayList<>();
	private static java.util.function.BooleanSupplier until;
	private static int patience;
	private static int requests;
	private static int wait;
	private static int ticksInWorld = -1;
	private static int failures;
	private static boolean worldRequested;
	private static int titleTicks;

	private SelfTest() {}

	public static boolean enabled() {
		return "1".equals(System.getenv("CM_SELFTEST"));
	}

	public static void tick(Minecraft mc) {
		if (!worldRequested) {
			// wait for the title screen, with the startup loading overlay gone
			if (Compat.currentScreen() == null || Compat.hasOverlay()) {
				titleTicks = 0;
				return;
			}
			if (++titleTicks < 40) return;
			worldRequested = true;
			mc.options.pauseOnLostFocus = false;
			String name = "crosshairmaker-selftest";
			deleteWorld(mc.gameDirectory.toPath().resolve("saves").resolve(name));
			Compat.createTestWorld(name, 8_675_309L);
			return;
		}
		if (ticksInWorld < 0) {
			if (mc.player == null || mc.level == null || Compat.currentScreen() != null) return;
			ticksInWorld = 0;
			plan(mc);
		}
		ticksInWorld++;
		if (wait > 0) {
			wait--;
			return;
		}
		if (until != null) {
			if (!until.getAsBoolean() && patience-- > 0) return;
			until = null;
		}
		if (!steps.isEmpty()) steps.remove(0).run();
	}

	private static void plan(Minecraft mc) {
		CmConfig c = CmConfig.get();
		step(100, () -> {
			cmd(mc, "time set 6000");
			cmd(mc, "weather clear");
			fly(mc);
			cmd(mc, "execute at @s run tp @s ~ ~24 ~");
			look(mc, VIEW_PITCH);
			Presets.apply(Presets.byId("classic"));
			CrosshairHud.drawCount = 0;
		});
		step(30, () -> {
			report("the mod draws the crosshair", CrosshairHud.drawCount > 0);
			c.enabled = false;
			CmConfig.changed();
			CrosshairHud.drawCount = 0;
		});
		step(10, () -> report("vanilla crosshair when turned off", CrosshairHud.drawCount == 0));
		shot("vanilla");

		step(1, () -> {
			java.util.Set<String> ids = new java.util.HashSet<>();
			for (Presets.Preset p : Presets.all()) {
				if (!ids.add(p.id())) report("preset id " + p.id() + " is used twice", false);
				if (!p.isVanilla() && CrosshairRaster.build(p.look(), 0).isEmpty()) report("preset " + p.id() + " is empty", false);
			}
			report("library has " + ids.size() + " crosshairs", ids.size() > 150);
			for (String picture : new String[]{"plains", "cave", "snow", "nether", "end", "card0", "card9"}) {
				if (!com.crosshairmaker.glass.Gallery.exists(picture)) report("picture " + picture, false);
			}
		});
		for (Presets.Preset p : Presets.all()) {
			if (p.isVanilla()) continue;
			step(0, () -> {
				CrosshairHud.drawCount = 0;
				Presets.apply(p);
				until(() -> CrosshairHud.drawCount > 0);
			});
			step(0, () -> {
				if (CrosshairHud.drawCount == 0) report("preset " + p.id() + " is drawn", false);
			});
			if (SHOTS.contains(p.id())) shot("preset_" + p.id());
		}

		step(1, () -> {
			CmConfig other = CmConfig.fromCode(c.toCode());
			report("share code round trip", other != null && other.toCode().equals(c.toCode()));
			report("bad share code rejected", CmConfig.fromCode("hello") == null && CmConfig.fromCode("CM1:%%%") == null);
			Presets.apply(Presets.byId("classic"));
			c.size = 200;
			CmConfig.changed();
			CrosshairHud.drawCount = 0;
		});
		step(10, () -> report("size 200%", CrosshairHud.drawCount > 0));
		shot("size_200");
		step(1, () -> {
			c.size = 50;
			CmConfig.changed();
			CrosshairHud.drawCount = 0;
		});
		step(10, () -> report("size 50%", CrosshairHud.drawCount > 0));
		shot("size_50");
		step(1, () -> {
			c.size = 100;
			CmConfig.changed();
			ownCrosshairs(c);
		});
		shot("own_image");
		step(1, () -> {
			try {
				String id = CustomCrosshairs.save(c);
				report("save own design", CustomCrosshairs.byId(id) != null && CustomCrosshairs.isDeletable(id));
				report("delete own design", CustomCrosshairs.delete(id) && CustomCrosshairs.byId(id) == null);
				Files.deleteIfExists(CustomCrosshairs.folder().resolve(TEST_IMAGE));
				CustomCrosshairs.reload();
			} catch (IOException e) {
				report("save/delete own design: " + e, false);
			}
			Presets.apply(Presets.byId("competitive"));
			c.targetColorEnabled = true;
			c.hitMarker = true;
			CmConfig.changed();
			// land first, so the armor stand ends up next to the player
			mc.player.getAbilities().flying = false;
			mc.player.onUpdateAbilities();
		});
		step(60, () -> {
			// a small clear platform, so the armor stand is never hidden in a hill or a tree
			int x = mc.player.getBlockX(), y = mc.player.getBlockY() + 1, z = mc.player.getBlockZ();
			cmd(mc, "fill %d %d %d %d %d %d minecraft:air", x - 2, y, z - 2, x + 2, y + 3, z + 5);
			cmd(mc, "fill %d %d %d %d %d %d minecraft:stone", x - 2, y - 1, z - 2, x + 2, y - 1, z + 5);
			cmd(mc, "tp @s %d.5 %d %d.5 0 0", x, y, z);
			cmd(mc, "summon minecraft:armor_stand %d.5 %d %d.5", x, y, z + 3);
		});
		step(40, () -> lookAtArmorStand(mc));
		step(10, () -> {
			lookAtArmorStand(mc);
		});
		step(3, () -> {
			report("aim color on a target", CrosshairHud.lastTargeting && mc.crosshairPickEntity != null);
			CrosshairHud.HIT_MARKER_MS = 4000;
			Entity target = mc.crosshairPickEntity;
			if (target != null) mc.gameMode.attack(mc.player, target);
			CrosshairHud.drawCount = 0;
			until(() -> CrosshairHud.drawCount > 1); // the next frames have been drawn
		});
		step(0, () -> report("hit marker after an attack", CrosshairHud.lastHitMarker));
		shot("aim_and_hit");
		step(1, () -> {
			CrosshairHud.HIT_MARKER_MS = 300;
			Presets.apply(Presets.byId("classic"));
			c.targetColorEnabled = false;
			c.hitMarker = false;
			CmConfig.changed();
			look(mc, VIEW_PITCH);
		});

		step(1, () -> {
			Compat.setScreen(CrosshairScreen.onTab(null, 0));
			request(mc, "MOUSE park");
		});
		for (int i = 0; i < 5; i++) {
			final int tab = i;
			step(2, () -> {
				Presets.apply(Presets.byId(TAB_PRESETS[tab]));
				Compat.setScreen(CrosshairScreen.onTab(null, tab));
			});
			step(30, () -> report("editor tab " + tab + " open", Compat.currentScreen() instanceof CrosshairScreen));
			shot("editor_" + tab);
		}
		step(1, () -> Compat.setScreen(CrosshairScreen.onTab(null, 0)));
		mouse(mc, 0, "Groups/Mine", "click", 0.5, 0.5, 0, 0);
		shot("editor_mine");
		mouse(mc, 0, "Groups/All", "click", 0.5, 0.5, 0, 0);
		mouseTests(mc, c);
		step(1, () -> {
			Compat.setScreen(null);
			CmConfig.load();
			System.out.println(failures == 0 ? TAG + "ALL CHECKS PASSED" : TAG + failures + " CHECK(S) FAILED");
		});
		step(20, mc::stop);
	}

	/**
	 * Uses the editor with a real mouse. The requests to the test script are
	 * click x y, drag x1 y1 x2 y2, or wheel x y clicks (window pixels).
	 */
	private static void mouseTests(Minecraft mc, CmConfig unused) {
		mouse(mc, 0, "Crosshairs", "wheel", 0.4, 0.5, 6, 0);
		step(20, () -> report("mouse wheel scrolls the library", GuiProbe.scroll(Compat.currentScreen(), "Crosshairs") > 50));
		mouse(mc, 0, "Crosshairs", "drag", 0.996, 0.03, 0.996, 0.95);
		step(20, () -> report("scroll bar can be dragged", GuiProbe.scroll(Compat.currentScreen(), "Crosshairs") > 300));
		mouse(mc, 0, "Crosshairs/2", "click", 0.5, 0.5, 0, 0);
		step(12, () -> report("clicking a card picks it (" + CmConfig.get().preset + ")", !CmConfig.get().preset.equals("classic")));
		mouse(mc, 1, "Length", "drag", 0.3, 0.76, 0.95, 0.76);
		step(12, () -> report("slider can be dragged (length " + CmConfig.get().armLength + ")", CmConfig.get().armLength >= 18));
		mouse(mc, 1, "Gap", "drag", 0.2, 0.76, 0.6, 0.76);
		step(12, () -> report("another slider (gap " + CmConfig.get().gap + ")", CmConfig.get().gap >= 8));
		mouse(mc, 1, "Ring", "click", 0.9, 0.5, 0, 0);
		step(12, () -> report("switch can be clicked", CmConfig.get().circle));
		mouse(mc, 1, "Undo", "click", 0.5, 0.5, 0, 0);
		step(12, () -> report("undo", !CmConfig.get().circle && CmConfig.get().gap == 2));
		mouse(mc, 2, "Shade", "drag", 0.5, 0.5, 0.97, 0.05);
		step(12, () -> report("color square can be dragged (" + Integer.toHexString(CmConfig.get().color) + ")", CmConfig.get().color != 0xFFFFFFFF));
		mouse(mc, 3, "Drawing", "drag", 0.1, 0.1, 0.4, 0.4);
		step(12, () -> {
			int n = 0;
			for (int i = 0; i < CmConfig.GRID; i++) if (CmConfig.get().pixel(i, i)) n++;
			report("drawing with the mouse (" + n + " pixels on the diagonal)", "pixels".equals(CmConfig.get().mode) && n >= 5);
		});
		shot("after_drawing");
		mouse(mc, 0, "Search", "click", 0.5, 0.5, 0, 0);
		step(1, () -> until(() -> GuiProbe.typing(Compat.currentScreen(), "Search")));
		step(4, () -> request(mc, "KEYS heart"));
		step(12, () -> {
			List<String> shown = GuiProbe.shown(Compat.currentScreen());
			report("search finds " + shown, "heart".equals(GuiProbe.text(Compat.currentScreen(), "Search")) && !shown.isEmpty() && shown.stream().allMatch(n -> n.toLowerCase(java.util.Locale.ROOT).contains("heart")));
		});
		shot("editor_search");
		mouse(mc, 0, "Search", "click", 0.92, 0.5, 0, 0);
		step(8, () -> report("search can be emptied", GuiProbe.shown(Compat.currentScreen()).size() > 150));
		mouse(mc, 0, "Save", "click", 0.5, 0.5, 0, 0);
		step(12, () -> {
			String id = CmConfig.get().preset;
			report("save button (" + id + ")", CustomCrosshairs.isDeletable(id));
			try {
				report("saved crosshair can be deleted", CustomCrosshairs.delete(id));
			} catch (IOException e) {
				report("saved crosshair can be deleted: " + e, false);
			}
		});
		for (String place : new String[]{"Cave", "Snow", "Nether", "The End", "Plains"}) {
			mouse(mc, 0, "Background: " + place, "click", 0.5, 0.5, 0, 0);
			step(20, () -> {
			});
			shot("place_" + place.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'));
		}
	}

	private static void mouse(Minecraft mc, int tab, String widget, String action, double x1, double y1, double x2, double y2) {
		step(2, () -> {
			if (!widget.equals("Undo") && !(widget.equals("Crosshairs") && action.equals("drag"))) {
				Presets.apply(Presets.byId("classic"));
				Compat.setScreen(CrosshairScreen.onTab(null, tab));
			}
		});
		step(12, () -> {
			double[] box = GuiProbe.find(Compat.currentScreen(), widget);
			if (box == null) {
				report("found " + widget, false);
				return;
			}
			double scale = mc.getWindow().getGuiScale();
			String from = Math.round((box[0] + box[2] * x1) * scale) + " " + Math.round((box[1] + box[3] * y1) * scale);
			String to = action.equals("wheel") ? String.valueOf((int) x2) : Math.round((box[0] + box[2] * x2) * scale) + " " + Math.round((box[1] + box[3] * y2) * scale);
			request(mc, "MOUSE " + action + " " + from + (action.equals("click") ? "" : " " + to));
		});
	}

	private static final String TEST_IMAGE = "selftest_ring.png";

	/** Writes a small colored PNG into the crosshairs folder and checks it loads and draws. */
	private static void ownCrosshairs(CmConfig c) {
		try {
			java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(15, 15, java.awt.image.BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < 15; y++) {
				for (int x = 0; x < 15; x++) {
					double d = Math.sqrt((x - 7) * (x - 7) + (y - 7) * (y - 7));
					if (Math.abs(d - 5) < 0.6) img.setRGB(x, y, x < 7 ? 0xFFFF4040 : 0xFF40A0FF);
					if (x == 7 && y == 7) img.setRGB(x, y, 0xFFFFFFFF);
				}
			}
			Files.createDirectories(CustomCrosshairs.folder());
			javax.imageio.ImageIO.write(img, "png", CustomCrosshairs.folder().resolve(TEST_IMAGE).toFile());
		} catch (IOException e) {
			report("write test image: " + e, false);
			return;
		}
		CustomCrosshairs.reload();
		Presets.Preset p = Presets.byId(CustomCrosshairs.ID_PREFIX + TEST_IMAGE);
		report("own .png crosshair found", p != null);
		if (p == null) return;
		Presets.apply(p);
		CrosshairRaster r = CrosshairHud.raster(c, 0);
		report("own .png crosshair drawn", !r.isEmpty() && "image".equals(c.mode));
	}

	private static void cmd(Minecraft mc, String format, Object... args) {
		// run on the integrated server directly (works the same on every version)
		String command = String.format(java.util.Locale.ROOT, format, args).replace("@s", mc.player.getName().getString());
		var server = mc.getSingleplayerServer();
		server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}

	private static void fly(Minecraft mc) {
		mc.player.getAbilities().flying = true;
		mc.player.onUpdateAbilities();
	}

	private static void lookAtArmorStand(Minecraft mc) {
		List<ArmorStand> stands = mc.level.getEntitiesOfClass(ArmorStand.class, mc.player.getBoundingBox().inflate(48));
		if (stands.isEmpty()) return;
		Vec3 eye = mc.player.getEyePosition();
		Vec3 to = stands.get(0).position().add(0, 1.2, 0).subtract(eye);
		mc.player.setYRot((float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90));
		mc.player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
	}

	private static void look(Minecraft mc, float pitch) {
		mc.player.setYRot(0);
		mc.player.setXRot(pitch);
	}

	private static void step(int waitBefore, Runnable r) {
		steps.add(() -> {
			wait = 0;
			r.run();
		});
		if (waitBefore > 0) {
			// the wait happens before this step runs
			Runnable delay = () -> wait = waitBefore;
			steps.add(steps.size() - 1, delay);
		}
	}

	/** Waits (at most 15 seconds) until something is true. */
	private static void until(java.util.function.BooleanSupplier condition) {
		until = condition;
		patience = 300;
	}

	/** Asks the test script to do something and waits for its answer. */
	private static void request(Minecraft mc, String text) {
		try {
			Path dir = mc.gameDirectory.toPath();
			Files.writeString(dir.resolve(REQUESTS), text + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
			int number = ++requests;
			Path done = dir.resolve(DONE);
			until(() -> {
				try {
					return Files.exists(done) && Files.readAllLines(done).size() >= number;
				} catch (IOException e) {
					return false;
				}
			});
		} catch (IOException e) {
			report("request " + text + ": " + e, false);
		}
	}

	private static void shot(String name) {
		step(12, () -> request(Minecraft.getInstance(), "SHOT " + name));
	}

	private static void report(String name, boolean ok) {
		if (!ok) failures++;
		System.out.println(TAG + (ok ? "PASS " : "FAIL ") + name);
	}

	private static void deleteWorld(Path dir) {
		if (!Files.exists(dir)) return;
		try (Stream<Path> files = Files.walk(dir)) {
			files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}
}

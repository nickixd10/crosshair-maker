package com.crosshairmaker.compat;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.Util;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.GameRules;

/** The few Minecraft / Fabric API calls that differ between versions. One copy per versions/<mc> folder. */
public final class Compat {
	private Compat() {}

	public static void setScreen(Screen screen) {
		Minecraft.getInstance().setScreen(screen);
	}

	public static Screen currentScreen() {
		return Minecraft.getInstance().screen;
	}

	public static LiteralArgumentBuilder<FabricClientCommandSource> literal(String name) {
		return ClientCommandManager.literal(name);
	}

	public static <T> RequiredArgumentBuilder<FabricClientCommandSource, T> argument(String name, ArgumentType<T> type) {
		return ClientCommandManager.argument(name, type);
	}

	/** Opens a folder in the file manager. */
	public static void openFolder(Path path) {
		Util.getPlatform().openPath(path);
	}

	/** True while a loading overlay (resource reload) covers the screen. */
	public static boolean hasOverlay() {
		return Minecraft.getInstance().getOverlay() != null;
	}

	/** Self test only: creates and joins a new creative world (queued, not from inside a tick). */
	public static void createTestWorld(String name, long seed) {
		Minecraft mc = Minecraft.getInstance();
		mc.schedule(() -> mc.createWorldOpenFlows().createFreshLevel(name,
			new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(FeatureFlags.DEFAULT_FLAGS), WorldDataConfiguration.DEFAULT),
			new WorldOptions(seed, false, false), WorldPresets::createNormalWorldDimensions, currentScreen()));
	}

	/** namespace:path id. */
	public static ResourceLocation id(String namespace, String path) {
		return ResourceLocation.fromNamespaceAndPath(namespace, path);
	}

	/** The mouse in GUI coordinates, more exact than the whole numbers that screens get. */
	public static double mouseX() {
		Minecraft mc = Minecraft.getInstance();
		return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth());
	}

	public static double mouseY() {
		Minecraft mc = Minecraft.getInstance();
		return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight());
	}
}

package com.crosshairmaker;

import com.crosshairmaker.command.CmCommands;
import com.crosshairmaker.compat.Compat;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.CustomCrosshairs;
import com.crosshairmaker.render.CrosshairHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CrosshairMaker implements ClientModInitializer {
	public static final String MOD_ID = "crosshairmaker";
	public static final Logger LOGGER = LoggerFactory.getLogger("Crosshair Maker");

	private static Screen screenToOpen;

	@Override
	public void onInitializeClient() {
		CmConfig.load();
		CustomCrosshairs.reload();

		boolean selfTest = SelfTest.enabled();
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			CrosshairHud.tick(client);
			com.crosshairmaker.glass.Trash.tick();
			if (selfTest) SelfTest.tick(client);
			if (screenToOpen != null) {
				Compat.setScreen(screenToOpen);
				screenToOpen = null;
			}
		});
		// Hit marker: the event also runs on the integrated server, only react on the client side.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (level.isClientSide()) CrosshairHud.onHit(entity);
			return InteractionResult.PASS;
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> CmCommands.register(dispatcher));
	}

	/** Opens a screen on the next tick (needed when called from a chat command, which closes the chat afterwards). */
	public static void openLater(Screen screen) {
		screenToOpen = screen;
	}
}

package com.crosshairmaker.command;

import static com.crosshairmaker.compat.Compat.argument;
import static com.crosshairmaker.compat.Compat.literal;

import com.crosshairmaker.CrosshairMaker;
import com.crosshairmaker.config.CmConfig;
import com.crosshairmaker.config.Presets;
import com.crosshairmaker.gui.CrosshairScreen;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** /crosshair (alias /cm) */
public final class CmCommands {
	private CmCommands() {}

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		for (String name : new String[]{"crosshair", "cm"}) {
			dispatcher.register(literal(name)
				.executes(ctx -> {
					CrosshairMaker.openLater(new CrosshairScreen(null));
					return 1;
				})
				.then(literal("help").executes(CmCommands::help))
				.then(literal("toggle").executes(ctx -> {
					CmConfig c = CmConfig.get();
					c.enabled = !c.enabled;
					CmConfig.save();
					ok(ctx, c.enabled ? "Custom crosshair on." : "Custom crosshair off (vanilla crosshair).");
					return 1;
				}))
				.then(literal("presets").executes(ctx -> {
					StringBuilder sb = new StringBuilder();
					for (Presets.Preset p : Presets.all()) sb.append(sb.isEmpty() ? "" : ", ").append(p.id());
					ok(ctx, "Presets: " + sb);
					return 1;
				}))
				.then(literal("preset").then(argument("name", StringArgumentType.word())
					.suggests((ctx, b) -> {
						for (Presets.Preset p : Presets.all()) if (p.id().startsWith(b.getRemainingLowerCase())) b.suggest(p.id());
						return b.buildFuture();
					})
					.executes(ctx -> {
						Presets.Preset p = Presets.byId(StringArgumentType.getString(ctx, "name"));
						if (p == null) {
							warn(ctx, "Unknown preset. Use /crosshair presets to see them all.");
							return 0;
						}
						Presets.apply(p);
						CmConfig.save();
						ok(ctx, "Crosshair set to " + p.name() + ".");
						return 1;
					})))
				.then(literal("export").executes(ctx -> {
					String code = CmConfig.get().toCode();
					Minecraft.getInstance().keyboardHandler.setClipboard(code);
					ok(ctx, "Crosshair code copied to the clipboard (" + code.length() + " characters).");
					return 1;
				}))
				.then(literal("import").executes(ctx -> importCode(ctx, Minecraft.getInstance().keyboardHandler.getClipboard()))
					.then(argument("code", StringArgumentType.greedyString())
						.executes(ctx -> importCode(ctx, StringArgumentType.getString(ctx, "code")))))
				.then(literal("reset").executes(ctx -> {
					CmConfig.reset();
					ok(ctx, "Crosshair reset to the default.");
					return 1;
				}))
				.then(literal("reload").executes(ctx -> {
					CmConfig.load();
					ok(ctx, "Reloaded " + CmConfig.file().getFileName() + ".");
					return 1;
				}))
			);
		}
	}

	private static int importCode(CommandContext<FabricClientCommandSource> ctx, String code) {
		CmConfig c = CmConfig.fromCode(code);
		if (c == null) {
			warn(ctx, "That is not a crosshair code (they start with CM1:).");
			return 0;
		}
		CmConfig.get().copyLookFrom(c);
		CmConfig.get().enabled = true;
		CmConfig.save();
		ok(ctx, "Crosshair imported.");
		return 1;
	}

	private static int help(CommandContext<FabricClientCommandSource> ctx) {
		String[] lines = {
			"/crosshair - open the crosshair editor",
			"/crosshair preset <name>  /crosshair presets",
			"/crosshair toggle - switch between your crosshair and vanilla",
			"/crosshair export - copy a share code to the clipboard",
			"/crosshair import [code] - load a share code (or the clipboard)",
			"/crosshair reset  /crosshair reload"
		};
		for (String l : lines) ctx.getSource().sendFeedback(Component.literal(l).withStyle(ChatFormatting.GRAY));
		return 1;
	}

	private static void ok(CommandContext<FabricClientCommandSource> ctx, String msg) {
		ctx.getSource().sendFeedback(Component.literal("[Crosshair Maker] ").withStyle(ChatFormatting.AQUA)
			.append(Component.literal(msg).withStyle(ChatFormatting.WHITE)));
	}

	private static void warn(CommandContext<FabricClientCommandSource> ctx, String msg) {
		ctx.getSource().sendFeedback(Component.literal("[Crosshair Maker] ").withStyle(ChatFormatting.AQUA)
			.append(Component.literal(msg).withStyle(ChatFormatting.RED)));
	}
}

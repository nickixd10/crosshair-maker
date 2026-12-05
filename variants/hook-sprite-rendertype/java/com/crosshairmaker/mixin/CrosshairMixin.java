package com.crosshairmaker.mixin;

import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.GfxPainter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Function;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft 1.21.4 - 1.21.5: the crosshair sprite is drawn with its own render type.
 *
 * Wraps only the call that draws the vanilla crosshair sprite, so Minecraft still decides when the
 * crosshair is shown (first person, not spectating, F3 crosshair...) and still draws the attack
 * indicator.
 */
@Mixin(Gui.class)
public abstract class CrosshairMixin {
	@WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void crosshairmaker$drawCrosshair(GuiGraphics graphics, Function<Identifier, RenderType> renderType, Identifier sprite, int x, int y, int width, int height, Operation<Void> original) {
		if (!CrosshairHud.render(new GfxPainter(graphics), graphics.guiWidth(), graphics.guiHeight())) {
			original.call(graphics, renderType, sprite, x, y, width, height);
		}
	}
}

package com.crosshairmaker.mixin;

import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.GfxPainter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft 26.4+: sprites are drawn with a GuiPipeline.
 *
 * Wraps only the call that draws the vanilla crosshair sprite, so Minecraft still decides when the
 * crosshair is shown (first person, not spectating, F3 crosshair...) and still draws the attack
 * indicator.
 */
@Mixin(Hud.class)
public abstract class CrosshairMixin {
	@WrapOperation(method = "extractCrosshair", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void crosshairmaker$drawCrosshair(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original) {
		if (!CrosshairHud.render(new GfxPainter(graphics), graphics.guiWidth(), graphics.guiHeight())) {
			original.call(graphics, pipeline, sprite, x, y, width, height);
		}
	}
}

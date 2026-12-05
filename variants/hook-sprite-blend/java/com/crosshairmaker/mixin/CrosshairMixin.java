package com.crosshairmaker.mixin;

import com.crosshairmaker.render.CrosshairHud;
import com.crosshairmaker.render.GfxPainter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft 1.20.3 - 1.21.1: Gui.renderCrosshair draws the hud/crosshair sprite.
 *
 * Wraps only the call that draws the vanilla crosshair sprite, so Minecraft still decides when the
 * crosshair is shown (first person, not spectating, F3 crosshair...) and still draws the attack
 * indicator.
 */
@Mixin(Gui.class)
public abstract class CrosshairMixin {
	@WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/Identifier;IIII)V"))
	private void crosshairmaker$drawCrosshair(GuiGraphics graphics, Identifier sprite, int x, int y, int width, int height, Operation<Void> original) {
		if (!CrosshairHud.enabled()) {
			original.call(graphics, sprite, x, y, width, height);
			return;
		}
		// vanilla draws its crosshair with an "invert colors" blend; ours uses normal blending
		RenderSystem.defaultBlendFunc();
		CrosshairHud.render(new GfxPainter(graphics), graphics.guiWidth(), graphics.guiHeight());
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
			GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
	}
}

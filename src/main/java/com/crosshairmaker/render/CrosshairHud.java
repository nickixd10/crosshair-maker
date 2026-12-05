package com.crosshairmaker.render;

import com.crosshairmaker.config.CmConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Draws the custom crosshair on the HUD. Called by CrosshairMixin instead of the vanilla sprite. */
public final class CrosshairHud {
	/** How long the hit marker stays, in milliseconds. */
	public static long HIT_MARKER_MS = 300;

	private static CrosshairRaster cached;
	private static int cachedRevision = -1;
	private static int cachedGap = -1;

	private static float spread;
	private static float spreadTarget;
	private static long lastHit = -100_000;

	// for the self test
	public static int drawCount;
	public static boolean lastTargeting;
	public static boolean lastHitMarker;

	private CrosshairHud() {}

	public static boolean enabled() {
		return CmConfig.get().enabled;
	}

	/**
	 * Draws the crosshair in the middle of the HUD.
	 * @return false to let Minecraft draw its own crosshair (mod turned off)
	 */
	public static boolean render(Painter p, int guiWidth, int guiHeight) {
		CmConfig c = CmConfig.get();
		if (!c.enabled) return false;
		Minecraft mc = Minecraft.getInstance();
		boolean targeting = c.targetColorEnabled && isTarget(mc.crosshairPickEntity);
		CrosshairRaster r = raster(c, c.dynamicGap ? Math.round(spread) : 0);

		long hitAge = System.currentTimeMillis() - lastHit;
		boolean hit = c.hitMarker && hitAge >= 0 && hitAge < HIT_MARKER_MS;
		int main = applyOpacity(targeting ? c.targetColor : c.color, 1f);

		double guiScale = (double) mc.getWindow().getGuiScale();
		// one crosshair pixel = this many screen pixels (a whole number, so lines stay sharp)
		int cellPixels = Math.max(1, (int) Math.round(guiScale * c.size / 100.0));
		if (cellPixels == Math.round(guiScale)) {
			draw(p, r, (guiWidth - 1) / 2, (guiHeight - 1) / 2, 1, main, !targeting, c, hit ? hitAge : -1);
		} else {
			p.pushScale((float) (cellPixels / guiScale));
			int w = mc.getWindow().getWidth() / cellPixels;
			int h = mc.getWindow().getHeight() / cellPixels;
			draw(p, r, (w - 1) / 2, (h - 1) / 2, 1, main, !targeting, c, hit ? hitAge : -1);
			p.pop();
		}
		drawCount++;
		lastTargeting = targeting;
		lastHitMarker = hit;
		return true;
	}

	/** Draws a crosshair (and hit marker if hitAge >= 0) centered on cx, cy. */
	public static void draw(Painter p, CrosshairRaster r, int cx, int cy, int cell, int mainColor, CmConfig c, long hitAge) {
		draw(p, r, cx, cy, cell, mainColor, true, c, hitAge);
	}

	/** @param ownColors false to draw an image crosshair in mainColor (aim color) */
	public static void draw(Painter p, CrosshairRaster r, int cx, int cy, int cell, int mainColor, boolean ownColors, CmConfig c, long hitAge) {
		r.draw(p, cx, cy, cell, mainColor, c.outlineColor, ownColors);
		if (hitAge >= 0) drawHitMarker(p, cx, cy, cell, r.half, c, hitAge);
	}

	public static void drawHitMarker(Painter p, int cx, int cy, int cell, int crosshairHalf, CmConfig c, long hitAge) {
		float fade = 1f - Math.min(1f, hitAge / (float) HIT_MARKER_MS);
		int color = applyOpacity(c.hitMarkerColor, fade);
		int start = Math.max(4, Math.min(crosshairHalf, 9));
		for (int i = start; i < start + 4; i++) {
			for (int sx = -1; sx <= 1; sx += 2) {
				for (int sy = -1; sy <= 1; sy += 2) {
					int x = cx + sx * i * cell, y = cy + sy * i * cell;
					p.fill(x, y, x + cell, y + cell, color);
				}
			}
		}
	}

	public static CrosshairRaster raster(CmConfig c, int extraGap) {
		if (c != CmConfig.get()) return CrosshairRaster.build(c, extraGap);
		if (cached == null || cachedRevision != CmConfig.revision() || cachedGap != extraGap) {
			cached = CrosshairRaster.build(c, extraGap);
			cachedRevision = CmConfig.revision();
			cachedGap = extraGap;
		}
		return cached;
	}

	public static int applyOpacity(int argb, float factor) {
		int a = Math.round(((argb >>> 24) & 0xFF) * factor);
		return (a << 24) | (argb & 0xFFFFFF);
	}

	private static boolean isTarget(Entity e) {
		return e instanceof LivingEntity living && living.isAlive() && !e.isInvisible();
	}

	/** Called by the attack event when the player hits something. */
	public static void onHit(Entity target) {
		if (isTarget(target)) lastHit = System.currentTimeMillis();
	}

	/** Shows the hit marker now (used by the settings preview). */
	public static void showHitMarker() {
		lastHit = System.currentTimeMillis();
	}

	public static long hitAge() {
		return System.currentTimeMillis() - lastHit;
	}

	/** Every client tick: how far the arms of the dynamic gap move apart. */
	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) {
			spread = spreadTarget = 0;
			return;
		}
		Vec3 v = player.getDeltaMovement();
		double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
		float target = (float) Math.min(5.0, horizontal * 18.0);
		if (!player.onGround() && !player.getAbilities().flying) target += 2f;
		if (player.isCrouching()) target = Math.max(0, target - 1);
		spreadTarget = Math.min(6f, target);
		spread += (spreadTarget - spread) * 0.5f;
	}
}

package com.crosshairmaker.glass;

import com.crosshairmaker.compat.Compat;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** A picture on the graphics card. Minecraft 26.4+: textures come from a provider. */
public final class Texture {
	private static int count;
	public final int w, h;
	private final Identifier id = Compat.id("crosshairmaker", "glass/" + count++);
	private NativeImage image;
	private TextureResources texture;

	/** May be called on any thread as long as only one uses this texture. */
	public Texture(int w, int h) {
		this.w = w;
		this.h = h;
		this.image = new NativeImage(w, h, true);
	}

	public Identifier id() {
		return id;
	}

	/** Copies a picture into this one. Call {@link #upload} afterwards. */
	public void put(Raster r, int x, int y) {
		for (int j = 0; j < r.h; j++) {
			for (int i = 0; i < r.w; i++) image.setPixel(x + i, y + j, r.px[j * r.w + i]);
		}
	}

	/** Sends the picture to the graphics card (only on the render thread). */
	public void upload() {
		if (image == null) return;
		if (texture == null) {
			texture = TextureResources.from2dImage(id::toString, image);
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
		} else {
			image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
		}
	}

	/** Frees the memory. Use {@link Trash} for textures that may have been drawn in this frame. */
	void free() {
		if (texture != null) {
			Minecraft.getInstance().getTextureManager().release(id);
			texture.close();
		}
		if (image != null) image.close();
		image = null;
		texture = null;
	}

	public void close() {
		Trash.add(this);
	}
}

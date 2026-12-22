package com.crosshairmaker.glass;

import com.crosshairmaker.compat.Compat;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** A picture on the graphics card. Minecraft 1.20 - 1.21.1: red and blue are swapped. */
public final class Texture {
	private static int count;
	public final int w, h;
	private final Identifier id = Compat.id("crosshairmaker", "glass/" + count++);
	private NativeImage image;
	private DynamicTexture texture;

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
			for (int i = 0; i < r.w; i++) {
				int c = r.px[j * r.w + i];
				image.setPixelRGBA(x + i, y + j, c & 0xFF00FF00 | c << 16 & 0xFF0000 | c >> 16 & 0xFF);
			}
		}
	}

	/** Sends the picture to the graphics card (only on the render thread). */
	public void upload() {
		if (image == null) return;
		if (texture == null) {
			texture = new DynamicTexture(image);
			Minecraft.getInstance().getTextureManager().register(id, texture);
		}
		texture.upload();
	}

	/** Frees the memory. Use {@link Trash} for textures that may have been drawn in this frame. */
	void free() {
		// a texture that was registered closes its picture itself
		if (texture != null) Minecraft.getInstance().getTextureManager().release(id);
		else if (image != null) image.close();
		image = null;
		texture = null;
	}

	public void close() {
		Trash.add(this);
	}
}

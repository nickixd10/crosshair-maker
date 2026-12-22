package com.crosshairmaker.glass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Collects small pictures (words, icons, buttons) in a few big textures. */
final class Sheet {
	/** A part of a texture. */
	record Region(Page page, int u, int v, int w, int h) {
		boolean ready() {
			return !page.dirty;
		}
	}

	private static final class Page {
		final Texture texture;
		final int size, height;
		int x = 1, y = 1, row;
		boolean dirty;

		Page(int size, int height) {
			this.size = size;
			this.height = height;
			this.texture = new Texture(size, height);
		}

		/** A free place, or null. */
		int[] place(int w, int h) {
			if (x + w + 1 > size) {
				x = 1;
				y += row + 1;
				row = 0;
			}
			if (x + w + 1 > size || y + h + 1 > height) return null;
			int[] at = {x, y};
			x += w + 1;
			row = Math.max(row, h);
			return at;
		}
	}

	private static final int SIZE = 512, MAX_PAGES = 40;
	/** So many textures may be sent again within one frame; the rest shows up one frame later. */
	private static final int BUDGET = 48;

	private final Map<Object, Region> regions = new HashMap<>();
	private final List<Page> pages = new ArrayList<>();
	private Page open;
	private int budget;

	void frame() {
		if (pages.size() > MAX_PAGES) clear();
		for (Page p : pages) send(p);
		budget = BUDGET;
	}

	void clear() {
		pages.forEach(p -> p.texture.close());
		pages.clear();
		regions.clear();
		open = null;
	}

	private static void send(Page p) {
		if (!p.dirty) return;
		p.dirty = false;
		p.texture.upload();
	}

	/** The picture with this key, or null if it is not ready in this frame. */
	Region get(Object key, Supplier<Raster> painter) {
		Region r = regions.get(key);
		if (r == null) {
			r = add(painter.get());
			regions.put(key, r);
		}
		if (!r.ready()) {
			if (budget <= 0) return null;
			budget--;
			send(r.page());
		}
		return r;
	}

	private Region add(Raster r) {
		Page page;
		int[] at;
		if (r.w > SIZE - 2 || r.h > SIZE / 2) {
			// big ones get their own texture
			page = new Page(r.w + 2, r.h + 2);
			pages.add(page);
			at = page.place(r.w, r.h);
		} else {
			at = open == null ? null : open.place(r.w, r.h);
			if (at == null) {
				open = new Page(SIZE, SIZE);
				pages.add(open);
				at = open.place(r.w, r.h);
			}
			page = open;
		}
		page.texture.put(r, at[0], at[1]);
		page.dirty = true;
		return new Region(page, at[0], at[1], r.w, r.h);
	}

	static Texture texture(Region r) {
		return r.page().texture;
	}
}

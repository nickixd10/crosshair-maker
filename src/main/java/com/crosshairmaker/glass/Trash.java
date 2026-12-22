package com.crosshairmaker.glass;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Textures that are not needed any more. They are freed a moment later: newer versions draw after the screen is done. */
public final class Trash {
	private record Item(Texture texture, int tick) {}

	private static final List<Item> ITEMS = new ArrayList<>();
	private static int tick;

	private Trash() {}

	static void add(Texture t) {
		synchronized (ITEMS) {
			ITEMS.add(new Item(t, tick));
		}
	}

	/** Called every client tick. */
	public static void tick() {
		tick++;
		synchronized (ITEMS) {
			for (Iterator<Item> i = ITEMS.iterator(); i.hasNext(); ) {
				Item item = i.next();
				if (tick - item.tick() < 3) continue;
				item.texture().free();
				i.remove();
			}
		}
	}
}

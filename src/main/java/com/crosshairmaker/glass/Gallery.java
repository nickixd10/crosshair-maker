package com.crosshairmaker.glass;

import com.crosshairmaker.CrosshairMaker;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Loads the pictures and prepares them for the screen on other threads: cards with round corners
 * and the backdrop. A picture is named by its file (assets/.../pictures/name.jpg), optionally with
 * "#degrees" to turn its colors.
 */
public final class Gallery {
	private static final String FOLDER = "/assets/crosshairmaker/pictures/";
	private static final ExecutorService WORKERS = workers(2, "Glass pictures");
	/** On its own, so the backdrop does not wait for all the cards. */
	private static final ExecutorService BACKDROP = workers(1, "Glass backdrop");
	/** The pictures that were read last. */
	private static final Map<String, Raster> PHOTOS = new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Raster> eldest) {
			return size() > 12;
		}
	};

	private static ExecutorService workers(int count, String name) {
		return Executors.newFixedThreadPool(count, r -> {
			Thread t = new Thread(r, name);
			t.setDaemon(true);
			t.setPriority(Thread.MIN_PRIORITY);
			return t;
		});
	}

	public static boolean exists(String name) {
		return Gallery.class.getResource(FOLDER + name + ".jpg") != null;
	}

	/** Reads a picture (slow, not for the render thread). Pictures that cannot be read are dark purple. */
	static Raster photo(String name) {
		synchronized (PHOTOS) {
			Raster r = PHOTOS.get(name);
			if (r != null) return r;
		}
		int hash = name.indexOf('#');
		String file = hash < 0 ? name : name.substring(0, hash);
		Raster r;
		// "@name" is a .png next to the folder with the pictures: the logo
		String path = file.startsWith("@") ? FOLDER.replace("pictures/", file.substring(1)) + ".png" : FOLDER + file + ".jpg";
		try (InputStream in = Gallery.class.getResourceAsStream(path)) {
			if (in == null) throw new IOException("missing");
			r = Raster.read(in);
			if (hash >= 0) r = r.hue(Float.parseFloat(name.substring(hash + 1)));
		} catch (IOException e) {
			CrosshairMaker.LOGGER.warn("Could not read the picture {}: {}", file, e.toString());
			r = new Raster(64, 36);
			java.util.Arrays.fill(r.px, 0xFF2A1650);
		}
		synchronized (PHOTOS) {
			PHOTOS.put(name, r);
		}
		return r;
	}

	// ------------------------------------------------------------------ cards

	private record Key(String name, int w, int h, int r, boolean caption, String extra) {}

	/** A finished card and when it appeared. */
	static final class Card {
		Texture texture;
		long since, used;
	}

	private record Done(Key key, Texture texture, int round) {}

	/** Textures of so many pixels may stay loaded. */
	private static final long MAX_PIXELS = 26_000_000;
	private static final int UPLOADS_PER_FRAME = 4, QUEUE = 40;

	private final Map<Key, Card> cards = new LinkedHashMap<>(64, 0.75f, true);
	private final ConcurrentLinkedQueue<Done> done = new ConcurrentLinkedQueue<>();
	private final java.util.concurrent.atomic.AtomicInteger waiting = new java.util.concurrent.atomic.AtomicInteger();
	private long frame, pixels;
	private volatile int round;

	void frame() {
		frame++;
		for (int i = 0; i < UPLOADS_PER_FRAME; i++) {
			Done d = done.poll();
			if (d == null) break;
			Card c = cards.get(d.key());
			if (c == null || d.round() != round) {
				d.texture().close();
				continue;
			}
			d.texture().upload();
			c.texture = d.texture();
			c.since = System.nanoTime();
			pixels += (long) d.texture().w * d.texture().h;
		}
		Iterator<Card> old = cards.values().iterator();
		while (pixels > MAX_PIXELS && old.hasNext()) {
			Card c = old.next();
			if (c.texture == null || c.used > frame - 30) continue;
			pixels -= (long) c.texture.w * c.texture.h;
			c.texture.close();
			old.remove();
		}
	}

	/**
	 * The card, or null as long as it is not ready. Call it every frame while the card is visible.
	 *
	 * @param extra names what else is on the card, or is empty
	 * @param drawer makes the function that draws it; that function runs on another thread
	 */
	Card card(String name, int w, int h, int r, boolean caption, String extra, Supplier<Consumer<Raster>> drawer) {
		Key key = new Key(name, w, h, r, caption, extra);
		Card c = cards.get(key);
		if (c == null) {
			// do not fill the queue while somebody scrolls past
			if (waiting.get() > QUEUE) return null;
			Card fresh = new Card();
			cards.put(key, fresh);
			c = fresh;
			int now = round;
			waiting.incrementAndGet();
			Consumer<Raster> more = drawer == null ? null : drawer.get();
			WORKERS.execute(() -> {
				try {
					if (now != round) return;
					Raster card = card(photo(name), w, h, r, caption, more);
					Texture t = new Texture(w, h);
					t.put(card, 0, 0);
					done.add(new Done(key, t, now));
				} catch (RuntimeException e) {
					CrosshairMaker.LOGGER.error("Could not draw the picture {}", name, e);
				} finally {
					waiting.decrementAndGet();
				}
			});
		}
		c.used = frame;
		return c.texture == null ? null : c;
	}

	/** Rounds the corners, darkens the lower part for the name and adds the shine of a glass surface. */
	private static Raster card(Raster photo, int w, int h, int r, boolean caption, Consumer<Raster> more) {
		Raster out = photo.cover(w, h, 0.5f);
		if (more != null) more.accept(out);
		float hw = w / 2f, hh = h / 2f, rim = Math.max(1, h / 85f);
		for (int y = 0; y < h; y++) {
			float v = (y + 0.5f) / h, dark = caption ? Math.max(0, Math.min(1, (v - 0.52f) / 0.48f)) : 0;
			for (int x = 0; x < w; x++) {
				float d = Style.distance(x + 0.5f - hw, y + 0.5f - hh, hw, hh, r), in = Math.max(0, Math.min(1, 0.5f - d));
				int i = y * w + x, c = out.px[i];
				if (in <= 0) {
					out.px[i] = c & 0xFFFFFF;
					continue;
				}
				float cr = c >> 16 & 255, cg = c >> 8 & 255, cb = c & 255, q = 1 - 0.62f * dark * dark * (3 - 2 * dark);
				cr = cr * q + 10 * (1 - q);
				cg = cg * q + 4 * (1 - q);
				cb = cb * q + 26 * (1 - q);
				float edge = Math.max(0, Math.min(1, d + rim + 0.5f)), white = edge * (v < 0.5f ? 0.42f - v * 0.6f : 0.12f);
				// the reflection: brighter above a slanted line
				float line = v + (x / (float) w) * 0.16f;
				if (line < 0.42f) white += 0.075f * (1 - line / 0.42f) + 0.015f;
				cr += (255 - cr) * white;
				cg += (255 - cg) * white;
				cb += (255 - cb) * white;
				out.px[i] = Raster.clamp(in * 255 + 0.5f) << 24 | Raster.clamp(cr) << 16 | Raster.clamp(cg) << 8 | Raster.clamp(cb);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ the backdrop

	private final AtomicReference<Scene.Setup> wanted = new AtomicReference<>();
	private final AtomicReference<Texture> painted = new AtomicReference<>();
	private Scene.Setup last;
	private Texture current, previous;
	private long changed;

	/** Asks for this backdrop. The one before stays visible until the new one is ready. */
	void backdrop(Scene.Setup setup) {
		if (setup.equals(last)) return;
		last = setup;
		if (wanted.getAndSet(setup) != null) return; // a worker that has not started yet takes the newest one
		int now = round;
		BACKDROP.execute(() -> {
			Scene.Setup o = wanted.getAndSet(null);
			if (o == null || now != round) return;
			try {
				Texture t = new Texture(o.w(), o.h());
				t.put(Scene.paint(o, photo(o.photo())), 0, 0);
				Texture unused = painted.getAndSet(t);
				if (unused != null) unused.close();
			} catch (RuntimeException e) {
				CrosshairMaker.LOGGER.error("Could not draw the background", e);
			}
		});
	}

	private static final float FADE_MS = 260;

	/** Draws the backdrop. Returns how visible it is (0 - 1) after the screen was opened. */
	float paintBackdrop(Canvas c) {
		Texture fresh = painted.getAndSet(null);
		if (fresh != null) {
			if (fresh.w == last.w() && fresh.h == last.h()) {
				fresh.upload();
				if (previous != null) previous.close();
				previous = current;
				current = fresh;
				changed = System.nanoTime();
			} else fresh.close();
		}
		if (current == null) return 0;
		float t = Math.min(1, (System.nanoTime() - changed) / 1e6f / FADE_MS);
		t = t * t * (3 - 2 * t);
		if (previous != null && t < 1) {
			c.alpha(1);
			c.texture(previous, 0, 0);
		}
		c.alpha(t);
		c.texture(current, 0, 0);
		c.alpha(1);
		if (t < 1 && previous == null) return t;
		if (t >= 1 && previous != null) {
			previous.close();
			previous = null;
		}
		return 1;
	}

	/** The backdrop that is visible now, to fade things out in front of it. */
	Texture backdrop() {
		return current;
	}

	void clear() {
		round++;
		List<Texture> all = new ArrayList<>();
		cards.values().forEach(c -> all.add(c.texture));
		all.add(current);
		all.add(previous);
		all.add(painted.getAndSet(null));
		for (Done d = done.poll(); d != null; d = done.poll()) all.add(d.texture());
		for (Texture t : all) if (t != null) t.close();
		cards.clear();
		pixels = 0;
		current = previous = null;
		last = null;
		wanted.set(null);
	}
}

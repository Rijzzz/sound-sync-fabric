package com.rijz.soundsync.enrich;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.platform.ProxyHttpClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.platform.NativeImage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

public final class AlbumArt {
	private static final int MAX_TEXTURES = 48;
	private static final long MAX_IMAGE_BYTES = 4L * 1024L * 1024L;

	private final ConfigStore configManager;
	private final ProxyHttpClient http;
	private final Map<String, ArtEntry> cache = new LinkedHashMap<>();
	private final Set<String> inflight = ConcurrentHashMap.newKeySet();

	public AlbumArt(ConfigStore configManager, ProxyHttpClient http) {
		this.configManager = configManager;
		this.http = http;
	}

	public ArtEntry get(String url) {
		if (url == null || url.isBlank()) {
			return null;
		}
		ArtEntry cached;
		synchronized (cache) {
			cached = cache.get(url);
		}
		if (cached != null) {
			return cached;
		}
		if (!configManager.get().enableRemoteArt || configManager.get().offlineMode) {
			return null;
		}
		if (inflight.add(url)) {
			Thread.ofVirtual().name("sound-sync-art").start(() -> fetchAsync(url));
		}
		return null;
	}

	public synchronized void clear() {
		Minecraft mc = Minecraft.getInstance();
		synchronized (cache) {
			for (ArtEntry entry : cache.values()) {
				releaseEntry(mc, entry);
			}
			cache.clear();
		}
		inflight.clear();
	}

	private void fetchAsync(String url) {
		try {
			byte[] bytes = http.getBytes(url, Map.of("Accept", "image/*"), 10, MAX_IMAGE_BYTES);
			BufferedImage src = ImageIO.read(new ByteArrayInputStream(bytes));
			if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) {
				return;
			}
			int size = 128;
			BufferedImage scaled = scaleCenterCrop(src, size);
			int accent = AccentExtractor.extract(scaled);
			NativeImage img = new NativeImage(NativeImage.Format.RGBA, size, size, false);
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					int argb = scaled.getRGB(x, y);
					img.setPixel(x, y, argb);
				}
			}
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> registerOnRenderThread(mc, url, img, accent));
		} catch (IOException | IllegalArgumentException ignored) {
		} finally {
			inflight.remove(url);
		}
	}

	private void registerOnRenderThread(Minecraft mc, String url, NativeImage img, int accent) {
		DynamicTexture tex = new DynamicTexture(() -> "soundsync_art_" + Math.abs(url.hashCode()), img);
		Identifier id = Identifier.fromNamespaceAndPath("soundsync", "art/" + Integer.toHexString(url.hashCode()));
		mc.getTextureManager().register(id, tex);
		ArtEntry entry = new ArtEntry(id, accent);
		synchronized (cache) {
			cache.put(url, entry);
			while (cache.size() > MAX_TEXTURES) {
				Iterator<Map.Entry<String, ArtEntry>> it = cache.entrySet().iterator();
				Map.Entry<String, ArtEntry> oldest = it.next();
				releaseEntry(mc, oldest.getValue());
				it.remove();
			}
		}
	}

	private static void releaseEntry(Minecraft mc, ArtEntry entry) {
		if (mc != null && entry != null && entry.textureId() != null) {
			mc.getTextureManager().release(entry.textureId());
		}
	}

	private static BufferedImage scaleCenterCrop(BufferedImage src, int outSize) {
		BufferedImage clean = trimLetterbox(src);
		int w = clean.getWidth();
		int h = clean.getHeight();
		int side = Math.min(w, h);
		int sx = (w - side) / 2;
		int sy = (h - side) / 2;
		BufferedImage out = new BufferedImage(outSize, outSize, BufferedImage.TYPE_INT_ARGB);
		var g = out.createGraphics();
		g.drawImage(clean, 0, 0, outSize, outSize, sx, sy, sx + side, sy + side, null);
		g.dispose();
		return out;
	}

	// trims top/bottom black bars from YouTube 4:3 hqdefault thumbnails
	private static BufferedImage trimLetterbox(BufferedImage src) {
		int w = src.getWidth();
		int h = src.getHeight();
		if (h < 40 || w < 40) {
			return src;
		}
		int maxTrim = h / 4;
		int top = 0;
		while (top < maxTrim && isDarkRow(src, top, w)) {
			top++;
		}
		int bot = h - 1;
		while (bot > h - 1 - maxTrim && isDarkRow(src, bot, w)) {
			bot--;
		}
		int newH = bot - top + 1;
		if (top == 0 && bot == h - 1 || newH < h / 2) {
			return src;
		}
		return src.getSubimage(0, top, w, newH);
	}

	private static boolean isDarkRow(BufferedImage img, int y, int w) {
		int step = Math.max(1, w / 24);
		for (int x = 0; x < w; x += step) {
			int rgb = img.getRGB(x, y);
			int r = (rgb >> 16) & 0xFF;
			int g = (rgb >> 8) & 0xFF;
			int b = rgb & 0xFF;
			if (r > 18 || g > 18 || b > 18) {
				return false;
			}
		}
		return true;
	}

	public record ArtEntry(Identifier textureId, int accentColor) {
	}
}

package com.rijz.soundsync.enrich;

import java.awt.image.BufferedImage;

public final class AccentExtractor {
	private AccentExtractor() {
	}

	public static int extract(BufferedImage img) {
		if (img == null) {
			return 0;
		}
		int w = img.getWidth();
		int h = img.getHeight();
		int stepX = Math.max(1, w / 24);
		int stepY = Math.max(1, h / 24);

		long sumR = 0L;
		long sumG = 0L;
		long sumB = 0L;
		long count = 0L;

		for (int y = 0; y < h; y += stepY) {
			for (int x = 0; x < w; x += stepX) {
				int rgb = img.getRGB(x, y);
				int r = (rgb >> 16) & 0xFF;
				int g = (rgb >> 8) & 0xFF;
				int b = rgb & 0xFF;
				int max = Math.max(r, Math.max(g, b));
				int min = Math.min(r, Math.min(g, b));
				// skip near black, near white, and gray pixels
				if (max < 45 || min > 220 || (max - min) < 28) {
					continue;
				}
				sumR += r;
				sumG += g;
				sumB += b;
				count++;
			}
		}
		if (count == 0L) {
			return 0;
		}
		int r = (int) (sumR / count);
		int g = (int) (sumG / count);
		int b = (int) (sumB / count);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}
}

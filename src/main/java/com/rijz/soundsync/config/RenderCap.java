package com.rijz.soundsync.config;

import java.util.Locale;

public enum RenderCap {
	WINDOW("window", 0, "soundsync.video.cap.window"), P720("720", 720, "soundsync.video.cap.720"), P1080("1080", 1080,
			"soundsync.video.cap.1080"), P1440("1440", 1440, "soundsync.video.cap.1440"), P2160("2160", 2160,
					"soundsync.video.cap.2160"), NATIVE("native", -1, "soundsync.video.cap.native");

	private final String id;
	private final int maxHeight;
	private final String langKey;

	RenderCap(String id, int maxHeight, String langKey) {
		this.id = id;
		this.maxHeight = maxHeight;
		this.langKey = langKey;
	}

	public String id() {
		return id;
	}

	public int maxHeight() {
		return maxHeight;
	}

	public String langKey() {
		return langKey;
	}

	public int[] resolveSize(int srcW, int srcH, int boxPxW, int boxPxH) {
		int safeSrcW = Math.max(2, srcW);
		int safeSrcH = Math.max(2, srcH);
		int targetW;
		int targetH;
		if (this == NATIVE) {
			targetW = safeSrcW;
			targetH = safeSrcH;
		} else if (this == WINDOW) {
			int bw = Math.max(64, boxPxW);
			int bh = Math.max(36, boxPxH);
			double s = Math.min(1.0, Math.min(bw / (double) safeSrcW, bh / (double) safeSrcH));
			targetW = (int) Math.round(safeSrcW * s);
			targetH = (int) Math.round(safeSrcH * s);
		} else {
			double s = Math.min(1.0, maxHeight / (double) safeSrcH);
			targetW = (int) Math.round(safeSrcW * s);
			targetH = (int) Math.round(safeSrcH * s);
		}
		// keep even dims for video scalers
		targetW = Math.max(2, (targetW + 1) & ~1);
		targetH = Math.max(2, (targetH + 1) & ~1);
		return new int[]{targetW, targetH};
	}

	public static RenderCap fromId(String raw) {
		if (raw == null) {
			return WINDOW;
		}
		String low = raw.trim().toLowerCase(Locale.ROOT);
		if ("4k".equals(low)) {
			return P2160;
		}
		if (low.endsWith("p")) {
			low = low.substring(0, low.length() - 1);
		}
		for (RenderCap c : values()) {
			if (c.id.equals(low)) {
				return c;
			}
		}
		return WINDOW;
	}
}

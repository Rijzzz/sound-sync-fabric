package com.rijz.soundsync.config;

import java.util.Locale;

public enum VideoFps {
	SOURCE("source", 0, "soundsync.video.fps.source"), FPS60("60", 60, "soundsync.video.fps.60"), FPS50("50", 50,
			"soundsync.video.fps.50"), FPS30("30", 30, "soundsync.video.fps.30"), FPS24("24", 24,
					"soundsync.video.fps.24"), FPS15("15", 15, "soundsync.video.fps.15");

	private final String id;
	private final int maxFps;
	private final String langKey;

	VideoFps(String id, int maxFps, String langKey) {
		this.id = id;
		this.maxFps = maxFps;
		this.langKey = langKey;
	}

	public String id() {
		return id;
	}

	public int maxFps() {
		return maxFps;
	}

	public String langKey() {
		return langKey;
	}

	public static VideoFps fromId(String raw) {
		if (raw == null) {
			return SOURCE;
		}
		String low = raw.trim().toLowerCase(Locale.ROOT);
		if ("max".equals(low)) {
			return SOURCE;
		}
		if (low.endsWith("fps")) {
			low = low.substring(0, low.length() - 3).trim();
		}
		for (VideoFps f : values()) {
			if (f.id.equals(low)) {
				return f;
			}
		}
		return SOURCE;
	}
}

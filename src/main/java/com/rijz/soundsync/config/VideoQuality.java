package com.rijz.soundsync.config;

import java.util.Locale;

public enum VideoQuality {
	AUTO("auto", 0, "soundsync.video.quality.auto"), P4320("4320", 4320, "soundsync.video.quality.4320"), P2160("2160",
			2160, "soundsync.video.quality.2160"), P1440("1440", 1440, "soundsync.video.quality.1440"), P1080("1080",
					1080, "soundsync.video.quality.1080"), P720("720", 720, "soundsync.video.quality.720"), P480("480",
							480, "soundsync.video.quality.480"), P360("360", 360, "soundsync.video.quality.360"), P240(
									"240", 240,
									"soundsync.video.quality.240"), P144("144", 144, "soundsync.video.quality.144");

	private final String id;
	private final int maxHeight;
	private final String langKey;

	VideoQuality(String id, int maxHeight, String langKey) {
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

	public String shortLabel() {
		return switch (this) {
			case AUTO -> "Auto";
			case P4320 -> "8K";
			case P2160 -> "4K";
			default -> maxHeight + "p";
		};
	}

	public static VideoQuality fromId(String raw) {
		if (raw == null) {
			return AUTO;
		}
		String low = raw.trim().toLowerCase(Locale.ROOT);
		if ("8k".equals(low)) {
			return P4320;
		}
		if ("max".equals(low)) {
			return AUTO;
		}
		if ("4k".equals(low)) {
			return P2160;
		}
		if (low.endsWith("p")) {
			low = low.substring(0, low.length() - 1);
		}
		for (VideoQuality q : values()) {
			if (q.id.equals(low)) {
				return q;
			}
		}
		return AUTO;
	}
}

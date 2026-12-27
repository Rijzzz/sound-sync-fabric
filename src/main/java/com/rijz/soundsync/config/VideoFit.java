package com.rijz.soundsync.config;

import java.util.Locale;

public enum VideoFit {
	FIT("fit", "soundsync.video.fit.fit"), FILL("fill", "soundsync.video.fit.fill"), STRETCH("stretch",
			"soundsync.video.fit.stretch");

	private final String id;
	private final String langKey;

	VideoFit(String id, String langKey) {
		this.id = id;
		this.langKey = langKey;
	}

	public String id() {
		return id;
	}

	public String langKey() {
		return langKey;
	}

	public static VideoFit fromId(String raw) {
		if (raw == null) {
			return FIT;
		}
		String low = raw.trim().toLowerCase(Locale.ROOT);
		for (VideoFit f : values()) {
			if (f.id.equals(low)) {
				return f;
			}
		}
		return FIT;
	}
}

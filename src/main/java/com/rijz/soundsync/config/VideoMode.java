package com.rijz.soundsync.config;

import java.util.Locale;

public enum VideoMode {
	OFF("off", "soundsync.video.mode.off"), HUD("hud", "soundsync.video.mode.hud"), GUI("gui",
			"soundsync.video.mode.gui"), BOTH("both", "soundsync.video.mode.both");

	private final String id;
	private final String langKey;

	VideoMode(String id, String langKey) {
		this.id = id;
		this.langKey = langKey;
	}

	public String id() {
		return id;
	}

	public String langKey() {
		return langKey;
	}

	public boolean wantsHud() {
		return this == HUD || this == BOTH;
	}

	public boolean wantsGui() {
		return this == GUI || this == BOTH;
	}

	public static VideoMode fromId(String raw) {
		if (raw == null) {
			return OFF;
		}
		String low = raw.trim().toLowerCase(Locale.ROOT);
		for (VideoMode m : values()) {
			if (m.id.equals(low)) {
				return m;
			}
		}
		return OFF;
	}
}

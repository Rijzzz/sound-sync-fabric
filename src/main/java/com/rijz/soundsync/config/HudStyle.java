package com.rijz.soundsync.config;

public enum HudStyle {
	COMPACT_PILL("compact_pill"), FULL_CARD("full_card"), VINYL_DISC("vinyl_disc"), MINI_VISUALIZER(
			"mini_visualizer"), LYRICS_STRIP("lyrics_strip"), MINIMAL_TEXT("minimal_text");

	private final String id;

	HudStyle(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String langKey() {
		return "soundsync.hud.style." + id;
	}

	public HudStyle next() {
		HudStyle[] all = values();
		return all[(ordinal() + 1) % all.length];
	}

	public static HudStyle fromId(String id) {
		if (id == null) {
			return COMPACT_PILL;
		}
		for (HudStyle style : values()) {
			if (style.id.equalsIgnoreCase(id.trim())) {
				return style;
			}
		}
		return COMPACT_PILL;
	}
}

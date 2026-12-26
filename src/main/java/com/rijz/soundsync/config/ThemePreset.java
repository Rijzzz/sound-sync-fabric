package com.rijz.soundsync.config;

public enum ThemePreset {
	GRAPHITE("graphite"), OBSIDIAN("obsidian"), HIGH_CONTRAST("high_contrast"), VANILLA("vanilla");

	private final String id;

	ThemePreset(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String langKey() {
		return "soundsync.theme." + id;
	}

	public ThemePreset next() {
		ThemePreset[] all = values();
		return all[(ordinal() + 1) % all.length];
	}

	public static ThemePreset fromId(String id) {
		if (id == null) {
			return GRAPHITE;
		}
		for (ThemePreset p : values()) {
			if (p.id.equalsIgnoreCase(id.trim())) {
				return p;
			}
		}
		return GRAPHITE;
	}
}

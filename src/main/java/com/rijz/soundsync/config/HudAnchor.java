package com.rijz.soundsync.config;

public enum HudAnchor {
	TOP_LEFT("top_left"), TOP_RIGHT("top_right"), BOTTOM_LEFT("bottom_left"), BOTTOM_RIGHT("bottom_right"), TOP_CENTER(
			"top_center"), CUSTOM("custom");

	private final String id;

	HudAnchor(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public String langKey() {
		return "soundsync.hud.anchor." + id;
	}

	public HudAnchor next() {
		HudAnchor[] all = values();
		return all[(ordinal() + 1) % all.length];
	}

	public static HudAnchor fromId(String id) {
		if (id == null) {
			return TOP_LEFT;
		}
		for (HudAnchor anchor : values()) {
			if (anchor.id.equalsIgnoreCase(id.trim())) {
				return anchor;
			}
		}
		return TOP_LEFT;
	}
}

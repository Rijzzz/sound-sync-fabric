package com.rijz.soundsync.core;

public enum TrackSource {
	YOUTUBE("youtube"), SPOTIFY("spotify"), SOUNDCLOUD("soundcloud"), DIRECT("direct"), GENERIC("generic"), LOCAL(
			"local"), RADIO("radio");

	private final String id;

	TrackSource(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public static TrackSource fromId(String id) {
		if (id == null) {
			return GENERIC;
		}
		String norm = id.trim().toLowerCase();
		for (TrackSource src : values()) {
			if (src.id.equals(norm)) {
				return src;
			}
		}
		return GENERIC;
	}
}

package com.rijz.soundsync.core;

public enum RepeatMode {
	OFF("off"), TRACK("track"), QUEUE("queue");

	private final String id;

	RepeatMode(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public RepeatMode next() {
		return switch (this) {
			case OFF -> TRACK;
			case TRACK -> QUEUE;
			case QUEUE -> OFF;
		};
	}

	public static RepeatMode fromId(String id) {
		if (id == null) {
			return OFF;
		}
		return switch (id.trim().toLowerCase()) {
			case "track", "song", "one" -> TRACK;
			case "queue", "all" -> QUEUE;
			default -> OFF;
		};
	}
}

package com.rijz.soundsync.core;

public record Track(String id, String title, String artist, String artistUrl, String url, TrackSource source,
		long durationSec, boolean live, String thumbnailUrl, boolean ageRestricted, TrackSource fallbackFrom,
		String localPath) {

	public Track withFallbackFrom(TrackSource origin) {
		return new Track(id, title, artist, artistUrl, url, source, durationSec, live, thumbnailUrl, ageRestricted,
				origin, localPath);
	}

	public boolean isLocal() {
		return source == TrackSource.LOCAL && localPath != null && !localPath.isBlank();
	}

	public String displayArtist() {
		return artist == null ? "" : artist;
	}

	public String uniqueKey() {
		if (isLocal()) {
			return "local:" + localPath;
		}
		return source.id() + ":" + (id != null && !id.isBlank() ? id : url);
	}

	public boolean isSeekable() {
		return !live && durationSec > 0;
	}
}

package com.rijz.soundsync.core;

import java.util.List;

public record Lyrics(String title, String artist, String plainLyrics, List<LyricLine> syncedLines, String source) {
	public boolean hasSynced() {
		return syncedLines != null && !syncedLines.isEmpty();
	}

	public int activeIndex(long positionMs) {
		if (!hasSynced()) {
			return -1;
		}
		int idx = -1;
		for (int i = 0; i < syncedLines.size(); i++) {
			if (syncedLines.get(i).timeMs() <= positionMs) {
				idx = i;
			} else {
				break;
			}
		}
		return idx;
	}
}

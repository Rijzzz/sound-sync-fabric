package com.rijz.soundsync.playback;

import com.rijz.soundsync.core.JsonStore;
import com.rijz.soundsync.core.RepeatMode;
import com.rijz.soundsync.core.Track;

import java.nio.file.Path;
import java.util.List;

public final class SessionStore {
	private static final String KEY = "session";
	public static final long MAX_AGE_MS = 30L * 60_000L;

	private final JsonStore store;

	public SessionStore(Path configDir) {
		this.store = new JsonStore(configDir);
	}

	public void save(Track current, List<Track> upcoming, double positionSec, RepeatMode repeatMode, boolean paused) {
		if (current == null) {
			store.delete(KEY);
			return;
		}
		SavedSession snap = new SavedSession(current, upcoming, positionSec, repeatMode.id(), paused,
				System.currentTimeMillis());
		store.write(KEY, snap);
	}

	public SavedSession loadFresh() {
		SavedSession snap = store.read(KEY, SavedSession.class);
		if (snap == null || snap.current() == null) {
			return null;
		}
		if (System.currentTimeMillis() - snap.savedAt() > MAX_AGE_MS) {
			store.delete(KEY);
			return null;
		}
		return snap;
	}

	public void clear() {
		store.delete(KEY);
	}

	public record SavedSession(Track current, List<Track> upcoming, double positionSec, String repeatMode,
			boolean paused, long savedAt) {
	}
}

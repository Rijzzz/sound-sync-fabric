package com.rijz.soundsync.playback;

import com.rijz.soundsync.core.JsonStore;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class LibraryStore {
	private static final String KEY = "library";
	private static final int MAX_HISTORY = 200;

	private final JsonStore store;
	private LibraryData data;

	public LibraryStore(Path configDir) {
		this.store = new JsonStore(configDir);
		LibraryData loaded = store.read(KEY, LibraryData.class);
		this.data = loaded == null ? new LibraryData() : loaded;
		ensureDefaults();
	}

	public synchronized List<Track> favorites() {
		return List.copyOf(data.favorites);
	}

	public synchronized boolean isFavorite(Track track) {
		if (track == null) {
			return false;
		}
		return indexOf(data.favorites, track.uniqueKey()) >= 0;
	}

	public synchronized boolean toggleFavorite(Track track) {
		if (track == null) {
			return false;
		}
		String key = track.uniqueKey();
		int idx = indexOf(data.favorites, key);
		boolean added;
		if (idx >= 0) {
			data.favorites.remove(idx);
			added = false;
		} else {
			data.favorites.add(0, track);
			added = true;
		}
		save();
		return added;
	}

	public synchronized List<Track> history() {
		return List.copyOf(data.history);
	}

	public synchronized void recordHistory(Track track) {
		if (track == null) {
			return;
		}
		String key = track.uniqueKey();
		int idx = indexOf(data.history, key);
		if (idx >= 0) {
			data.history.remove(idx);
		}
		data.history.add(0, track);
		while (data.history.size() > MAX_HISTORY) {
			data.history.remove(data.history.size() - 1);
		}
		save();
	}

	public synchronized List<Playlist> playlists() {
		return List.copyOf(data.playlists);
	}

	public synchronized Playlist createPlaylist(String name, List<Track> initial) {
		String id = UUID.randomUUID().toString().substring(0, 8);
		String safeName = (name == null || name.isBlank()) ? "Playlist" : name.trim();
		Playlist pl = new Playlist(id, safeName, initial == null ? new ArrayList<>() : new ArrayList<>(initial));
		data.playlists.add(pl);
		save();
		return pl;
	}

	public synchronized void addToPlaylist(String playlistId, Track track) {
		if (track == null) {
			return;
		}
		for (int i = 0; i < data.playlists.size(); i++) {
			Playlist pl = data.playlists.get(i);
			if (pl.id().equals(playlistId)) {
				List<Track> next = new ArrayList<>(pl.tracks());
				next.add(track);
				data.playlists.set(i, new Playlist(pl.id(), pl.name(), next));
				save();
				return;
			}
		}
	}

	public synchronized void removePlaylist(String playlistId) {
		data.playlists.removeIf(pl -> pl.id().equals(playlistId));
		save();
	}

	public synchronized List<Track> radios() {
		return List.copyOf(data.radios);
	}

	public synchronized void addRadio(String name, String url) {
		if (url == null || url.isBlank()) {
			return;
		}
		String label = (name == null || name.isBlank()) ? url : name.trim();
		data.radios.add(new Track(url, label, "Radio", "", url, TrackSource.RADIO, 0L, true, null, false, null, null));
		save();
	}

	public synchronized void removeRadio(int idx) {
		if (idx >= 0 && idx < data.radios.size()) {
			data.radios.remove(idx);
			save();
		}
	}

	private void ensureDefaults() {
		if (data.favorites == null) {
			data.favorites = new ArrayList<>();
		}
		if (data.history == null) {
			data.history = new ArrayList<>();
		}
		if (data.playlists == null) {
			data.playlists = new ArrayList<>();
		}
		if (data.radios == null) {
			data.radios = new ArrayList<>();
		}
	}

	private void save() {
		store.write(KEY, data);
	}

	private static int indexOf(List<Track> list, String key) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).uniqueKey().equals(key)) {
				return i;
			}
		}
		return -1;
	}

	private static final class LibraryData {
		List<Track> favorites = new ArrayList<>();
		List<Track> history = new ArrayList<>();
		List<Playlist> playlists = new ArrayList<>();
		List<Track> radios = new ArrayList<>();
	}
}

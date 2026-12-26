package com.rijz.soundsync.playback;

import com.rijz.soundsync.core.RepeatMode;
import com.rijz.soundsync.core.Track;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TrackQueue {
	private static final int MAX_PREVIOUS = 100;

	private final List<Track> upcoming = new ArrayList<>();
	private final List<Track> previous = new ArrayList<>();
	private Track current;
	private RepeatMode repeatMode = RepeatMode.OFF;

	public synchronized Track current() {
		return current;
	}

	public synchronized List<Track> upcoming() {
		return List.copyOf(upcoming);
	}

	public synchronized List<Track> previous() {
		return List.copyOf(previous);
	}

	public synchronized RepeatMode repeatMode() {
		return repeatMode;
	}

	public synchronized void setRepeatMode(RepeatMode mode) {
		this.repeatMode = mode == null ? RepeatMode.OFF : mode;
	}

	public synchronized RepeatMode cycleRepeatMode() {
		this.repeatMode = this.repeatMode.next();
		return this.repeatMode;
	}

	public synchronized int totalSize() {
		return (current != null ? 1 : 0) + upcoming.size();
	}

	public synchronized long upcomingDurationSec() {
		long sum = 0L;
		for (Track t : upcoming) {
			sum += Math.max(0L, t.durationSec());
		}
		return sum;
	}

	public synchronized boolean enqueue(List<Track> tracks, boolean next, int maxSize) {
		if (tracks == null || tracks.isEmpty()) {
			return false;
		}
		int space = Math.max(0, maxSize - totalSize());
		if (space <= 0) {
			return false;
		}
		List<Track> clipped = tracks.size() > space ? tracks.subList(0, space) : tracks;
		boolean startNow = current == null;
		if (startNow) {
			current = clipped.get(0);
			if (clipped.size() > 1) {
				upcoming.addAll(0, clipped.subList(1, clipped.size()));
			}
		} else if (next) {
			upcoming.addAll(0, clipped);
		} else {
			upcoming.addAll(clipped);
		}
		return startNow;
	}

	public synchronized void playNow(Track track) {
		if (current != null) {
			pushPrevious(current);
		}
		current = track;
	}

	public synchronized Track advance(boolean manualSkip) {
		if (current != null && !manualSkip && repeatMode == RepeatMode.TRACK) {
			return current;
		}
		if (current != null) {
			pushPrevious(current);
			if (repeatMode == RepeatMode.QUEUE) {
				upcoming.add(current);
			}
		}
		if (upcoming.isEmpty()) {
			current = null;
			return null;
		}
		current = upcoming.remove(0);
		return current;
	}

	public synchronized Track stepPrevious() {
		if (previous.isEmpty()) {
			return null;
		}
		if (current != null) {
			upcoming.add(0, current);
		}
		current = previous.remove(previous.size() - 1);
		return current;
	}

	public synchronized boolean removeAt(int idx) {
		if (idx < 0 || idx >= upcoming.size()) {
			return false;
		}
		upcoming.remove(idx);
		return true;
	}

	public synchronized boolean move(int from, int to) {
		if (from < 0 || from >= upcoming.size() || to < 0 || to >= upcoming.size()) {
			return false;
		}
		if (from == to) {
			return true;
		}
		Track moved = upcoming.remove(from);
		upcoming.add(to, moved);
		return true;
	}

	public synchronized Track jumpTo(int idx) {
		if (idx < 0 || idx >= upcoming.size()) {
			return null;
		}
		if (current != null) {
			pushPrevious(current);
		}
		for (int i = 0; i < idx; i++) {
			pushPrevious(upcoming.remove(0));
		}
		current = upcoming.remove(0);
		return current;
	}

	public synchronized int shuffle() {
		if (upcoming.size() < 2) {
			return 0;
		}
		Collections.shuffle(upcoming);
		return upcoming.size();
	}

	public synchronized int clearUpcoming() {
		int count = upcoming.size();
		upcoming.clear();
		return count;
	}

	public synchronized void clearAll() {
		current = null;
		upcoming.clear();
	}

	public synchronized void restore(Track cur, List<Track> next, RepeatMode mode) {
		this.current = cur;
		this.upcoming.clear();
		if (next != null) {
			this.upcoming.addAll(next);
		}
		this.repeatMode = mode == null ? RepeatMode.OFF : mode;
	}

	private void pushPrevious(Track track) {
		previous.add(track);
		while (previous.size() > MAX_PREVIOUS) {
			previous.remove(0);
		}
	}
}

package com.rijz.soundsync.playback;

public final class SleepTimer {
	private long deadlineMs;
	private boolean stopAfterTrack;

	public void setMinutes(int minutes) {
		stopAfterTrack = false;
		deadlineMs = minutes <= 0 ? 0L : System.currentTimeMillis() + minutes * 60_000L;
	}

	public void setEndOfTrack() {
		deadlineMs = 0L;
		stopAfterTrack = true;
	}

	public void cancel() {
		deadlineMs = 0L;
		stopAfterTrack = false;
	}

	public boolean isActive() {
		return stopAfterTrack || deadlineMs > 0L;
	}

	public boolean isEndOfTrack() {
		return stopAfterTrack;
	}

	public long remainingSec() {
		if (deadlineMs <= 0L) {
			return 0L;
		}
		return Math.max(0L, (deadlineMs - System.currentTimeMillis()) / 1000L);
	}

	public boolean pollExpired(long nowMs) {
		if (deadlineMs > 0L && nowMs >= deadlineMs) {
			deadlineMs = 0L;
			return true;
		}
		return false;
	}

	public boolean consumeEndOfTrack() {
		if (stopAfterTrack) {
			stopAfterTrack = false;
			return true;
		}
		return false;
	}
}

package com.rijz.soundsync.core;

public record SponsorSegment(double startSec, double endSec, String category, String uuid) {
	public boolean contains(double sec) {
		return sec >= startSec && sec < endSec;
	}
}

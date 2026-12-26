package com.rijz.soundsync.core;

import java.util.regex.Pattern;

public final class Formatters {
	private static final Pattern TIME_PATTERN = Pattern.compile("^\\d+(:\\d{1,2}){0,2}$");

	private Formatters() {
	}

	public static String formatDuration(long totalSeconds) {
		long sec = Math.max(0L, totalSeconds);
		long h = sec / 3600L;
		long m = (sec % 3600L) / 60L;
		long s = sec % 60L;
		if (h > 0L) {
			return String.format("%d:%02d:%02d", h, m, s);
		}
		return String.format("%d:%02d", m, s);
	}

	public static Long parseTime(String raw) {
		if (raw == null) {
			return null;
		}
		String val = raw.trim();
		if (!TIME_PATTERN.matcher(val).matches()) {
			return null;
		}
		String[] parts = val.split(":");
		long total = 0L;
		for (int i = 0; i < parts.length; i++) {
			long num = Long.parseLong(parts[i]);
			if (i > 0 && num >= 60L) {
				return null;
			}
			total = total * 60L + num;
		}
		return total;
	}

	public static String formatBandFreq(int hz) {
		if (hz >= 1000) {
			return (hz / 1000) + "k";
		}
		return String.valueOf(hz);
	}
}

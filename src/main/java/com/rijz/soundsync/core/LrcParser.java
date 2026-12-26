package com.rijz.soundsync.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LrcParser {
	private static final Pattern TIMESTAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");

	private LrcParser() {
	}

	public static List<LyricLine> parse(String lrc) {
		if (lrc == null || lrc.isBlank()) {
			return List.of();
		}
		List<LyricLine> out = new ArrayList<>();
		for (String rawLine : lrc.split("\\r?\\n")) {
			Matcher m = TIMESTAMP.matcher(rawLine);
			List<Long> times = new ArrayList<>();
			int lastEnd = 0;
			while (m.find()) {
				long min = Long.parseLong(m.group(1));
				long sec = Long.parseLong(m.group(2));
				long fracMs = parseFracMs(m.group(3));
				times.add(min * 60_000L + sec * 1000L + fracMs);
				lastEnd = m.end();
			}
			if (times.isEmpty()) {
				continue;
			}
			String text = rawLine.substring(lastEnd).trim();
			for (long t : times) {
				out.add(new LyricLine(t, text));
			}
		}
		out.sort(Comparator.comparingLong(LyricLine::timeMs));
		return out;
	}

	private static long parseFracMs(String frac) {
		if (frac == null || frac.isEmpty()) {
			return 0L;
		}
		if (frac.length() == 1) {
			return Long.parseLong(frac) * 100L;
		}
		if (frac.length() == 2) {
			return Long.parseLong(frac) * 10L;
		}
		return Long.parseLong(frac.substring(0, 3));
	}
}

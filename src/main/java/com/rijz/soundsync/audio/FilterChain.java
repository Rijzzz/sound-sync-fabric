package com.rijz.soundsync.audio;

import com.rijz.soundsync.core.EqSettings;
import com.rijz.soundsync.core.FilterSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class FilterChain {
	private static final int SAMPLE_RATE = 48_000;

	private FilterChain() {
	}

	public static String build(List<String> filterIds, EqSettings eq, double speed, double pitch,
			boolean loudnessNorm) {
		List<String> chain = new ArrayList<>();

		if (filterIds != null) {
			for (String id : filterIds) {
				FilterSpec spec = FilterSpec.fromId(id);
				if (spec != null) {
					chain.add(spec.ffmpegExpr());
				}
			}
		}

		if (eq != null && !eq.isFlat()) {
			for (int i = 0; i < EqSettings.BAND_COUNT; i++) {
				double g = eq.gain(i);
				if (Math.abs(g) < 0.05) {
					continue;
				}
				chain.add(String.format(Locale.ROOT, "equalizer=f=%d:t=q:w=1.4:g=%.2f", EqSettings.FREQS[i], g));
			}
		}

		double safePitch = Double.isFinite(pitch) ? Math.clamp(pitch, 0.5, 2.0) : 1.0;
		double safeSpeed = Double.isFinite(speed) ? Math.clamp(speed, 0.5, 2.0) : 1.0;
		if (Math.abs(safePitch - 1.0) >= 0.01) {
			chain.add(String.format(Locale.ROOT, "asetrate=%d*%.3f,aresample=%d", SAMPLE_RATE, safePitch, SAMPLE_RATE));
		}
		double tempo = safeSpeed / safePitch;
		if (Math.abs(tempo - 1.0) >= 0.01) {
			appendAtempo(chain, tempo);
		}

		if (loudnessNorm) {
			chain.add("loudnorm=I=-16:TP=-1.5:LRA=11");
		}

		return String.join(",", chain);
	}

	private static void appendAtempo(List<String> chain, double target) {
		double rem = Math.clamp(target, 0.25, 4.0);
		while (rem < 0.5) {
			chain.add("atempo=0.5");
			rem /= 0.5;
		}
		while (rem > 2.0) {
			chain.add("atempo=2.0");
			rem /= 2.0;
		}
		if (Math.abs(rem - 1.0) >= 0.005) {
			chain.add(String.format(Locale.ROOT, "atempo=%.4f", rem));
		}
	}
}

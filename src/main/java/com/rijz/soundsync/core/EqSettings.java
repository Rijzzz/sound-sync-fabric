package com.rijz.soundsync.core;

import java.util.Arrays;

public final class EqSettings {
	public static final int BAND_COUNT = 10;
	public static final int[] FREQS = {32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
	public static final double MIN_DB = -12.0;
	public static final double MAX_DB = 12.0;

	private final double[] gains;

	public EqSettings() {
		this(new double[BAND_COUNT]);
	}

	public EqSettings(double[] gains) {
		this.gains = new double[BAND_COUNT];
		if (gains != null) {
			int len = Math.min(gains.length, BAND_COUNT);
			for (int i = 0; i < len; i++) {
				this.gains[i] = clamp(gains[i]);
			}
		}
	}

	public double gain(int idx) {
		return gains[idx];
	}

	public double[] gainsCopy() {
		return Arrays.copyOf(gains, gains.length);
	}

	public boolean isFlat() {
		for (double g : gains) {
			if (Math.abs(g) >= 0.05) {
				return false;
			}
		}
		return true;
	}

	public static EqSettings preset(String name) {
		if (name == null) {
			return new EqSettings();
		}
		return switch (name.trim().toLowerCase()) {
			case "bass" -> new EqSettings(new double[]{6, 5, 4, 2, 0, 0, 0, 0, 0, 0});
			case "treble" -> new EqSettings(new double[]{0, 0, 0, 0, 0, 1, 2, 4, 5, 6});
			case "vocal" -> new EqSettings(new double[]{-2, -1, 0, 2, 4, 4, 3, 1, 0, -1});
			case "electronic" -> new EqSettings(new double[]{5, 4, 2, 0, -1, 1, 2, 4, 5, 4});
			case "rock" -> new EqSettings(new double[]{4, 3, 1, -1, -2, 0, 2, 3, 4, 4});
			case "acoustic" -> new EqSettings(new double[]{3, 2, 1, 0, 1, 1, 2, 2, 3, 2});
			default -> new EqSettings();
		};
	}

	private static double clamp(double db) {
		if (!Double.isFinite(db)) {
			return 0.0;
		}
		return Math.clamp(db, MIN_DB, MAX_DB);
	}
}

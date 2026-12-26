package com.rijz.soundsync.audio;

public final class SpectrumAnalyzer {
	public static final int BAR_COUNT = 24;
	private static final int FFT_SIZE = 256;

	private final double[] real = new double[FFT_SIZE];
	private final double[] imag = new double[FFT_SIZE];
	private final double[] window = new double[FFT_SIZE];
	private final float[] smooth = new float[BAR_COUNT];
	private final float[] sampleRing = new float[FFT_SIZE];
	private int ringPos;

	public SpectrumAnalyzer() {
		for (int i = 0; i < FFT_SIZE; i++) {
			window[i] = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / (FFT_SIZE - 1));
		}
	}

	public synchronized void pushPcm(byte[] buf, int len) {
		int frames = len / 4;
		if (frames <= 0) {
			return;
		}
		for (int i = 0; i < frames; i++) {
			int off = i * 4;
			short l = (short) ((buf[off] & 0xFF) | (buf[off + 1] << 8));
			short r = (short) ((buf[off + 2] & 0xFF) | (buf[off + 3] << 8));
			float mono = ((l + r) * 0.5f) / 32768.0f;
			sampleRing[ringPos] = mono;
			ringPos = (ringPos + 1) & (FFT_SIZE - 1);
		}
		computeFft();
	}

	public synchronized void decay() {
		for (int i = 0; i < BAR_COUNT; i++) {
			smooth[i] *= 0.82f;
			if (smooth[i] < 0.01f) {
				smooth[i] = 0.0f;
			}
		}
	}

	public synchronized void snapshot(float[] dst) {
		int n = Math.min(dst.length, BAR_COUNT);
		System.arraycopy(smooth, 0, dst, 0, n);
	}

	public synchronized void reset() {
		for (int i = 0; i < BAR_COUNT; i++) {
			smooth[i] = 0.0f;
		}
	}

	private void computeFft() {
		for (int i = 0; i < FFT_SIZE; i++) {
			int idx = (ringPos + i) & (FFT_SIZE - 1);
			real[i] = sampleRing[idx] * window[i];
			imag[i] = 0.0;
		}

		// bit reversal permutation
		int j = 0;
		for (int i = 1; i < FFT_SIZE; i++) {
			int bit = FFT_SIZE >> 1;
			while ((j & bit) != 0) {
				j ^= bit;
				bit >>= 1;
			}
			j ^= bit;
			if (i < j) {
				double tr = real[i];
				real[i] = real[j];
				real[j] = tr;
				double ti = imag[i];
				imag[i] = imag[j];
				imag[j] = ti;
			}
		}

		for (int size = 2; size <= FFT_SIZE; size <<= 1) {
			double ang = -2.0 * Math.PI / size;
			double wrStep = Math.cos(ang);
			double wiStep = Math.sin(ang);
			for (int start = 0; start < FFT_SIZE; start += size) {
				double wr = 1.0;
				double wi = 0.0;
				int half = size >> 1;
				for (int k = 0; k < half; k++) {
					int a = start + k;
					int b = a + half;
					double tr = wr * real[b] - wi * imag[b];
					double ti = wr * imag[b] + wi * real[b];
					real[b] = real[a] - tr;
					imag[b] = imag[a] - ti;
					real[a] += tr;
					imag[a] += ti;
					double nextWr = wr * wrStep - wi * wiStep;
					wi = wr * wiStep + wi * wrStep;
					wr = nextWr;
				}
			}
		}

		int bins = FFT_SIZE / 2;
		for (int i = 0; i < BAR_COUNT; i++) {
			int start = Math.max(1, (int) Math.pow(bins, i / (double) BAR_COUNT));
			int end = Math.max(start + 1, (int) Math.pow(bins, (i + 1) / (double) BAR_COUNT));
			end = Math.min(end, bins);
			double mag = 0.0;
			for (int k = start; k < end; k++) {
				mag += Math.hypot(real[k], imag[k]);
			}
			mag /= Math.max(1, end - start);
			float norm = (float) Math.clamp(Math.log10(1.0 + mag * 1.6) * 0.9, 0.0, 1.0);
			if (norm > smooth[i]) {
				smooth[i] = smooth[i] * 0.35f + norm * 0.65f;
			} else {
				smooth[i] = smooth[i] * 0.80f + norm * 0.20f;
			}
		}
	}
}

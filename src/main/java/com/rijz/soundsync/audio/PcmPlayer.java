package com.rijz.soundsync.audio;

import java.util.ArrayList;
import java.util.List;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;

public final class PcmPlayer {
	public static final int SAMPLE_RATE = 48_000;
	public static final AudioFormat FORMAT = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, SAMPLE_RATE, 16, 2, 4,
			SAMPLE_RATE, false);

	private SourceDataLine line;
	private String openedDevice = "";
	private double gainRamp = 1.0;

	public static List<String> listOutputDevices() {
		List<String> out = new ArrayList<>();
		DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
		for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
			try {
				Mixer mixer = AudioSystem.getMixer(mi);
				if (mixer.isLineSupported(info)) {
					out.add(mi.getName());
				}
			} catch (IllegalArgumentException | SecurityException ignored) {
			}
		}
		return out;
	}

	public synchronized void open(String deviceName) throws LineUnavailableException {
		String target = deviceName == null ? "" : deviceName;
		if (line != null && line.isOpen() && openedDevice.equals(target)) {
			line.start();
			return;
		}
		close();
		DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
		Mixer mixer = null;
		if (!target.isEmpty()) {
			for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
				if (mi.getName().equals(target)) {
					mixer = AudioSystem.getMixer(mi);
					break;
				}
			}
		}
		if (mixer != null && mixer.isLineSupported(info)) {
			line = (SourceDataLine) mixer.getLine(info);
		} else {
			line = (SourceDataLine) AudioSystem.getLine(info);
		}
		line.open(FORMAT, SAMPLE_RATE * 4 / 5); // ~200ms hardware buffer
		line.start();
		openedDevice = target;
		gainRamp = 0.0;
	}

	public void write(byte[] src, int len, double volumePct, double fadeScale, SpectrumAnalyzer analyzer) {
		SourceDataLine active;
		synchronized (this) {
			active = line;
		}
		if (active == null || !active.isOpen() || len <= 0) {
			return;
		}
		int aligned = len & ~3;
		if (aligned <= 0) {
			return;
		}
		double targetGain = Math.max(0.0, volumePct / 100.0) * Math.clamp(fadeScale, 0.0, 1.0);
		applyGainWithLimiter(src, aligned, targetGain);
		if (analyzer != null) {
			analyzer.pushPcm(src, aligned);
		}
		active.write(src, 0, aligned);
	}

	public synchronized void flush() {
		if (line != null && line.isOpen()) {
			line.flush();
		}
	}

	public synchronized void setPaused(boolean paused) {
		if (line == null || !line.isOpen()) {
			return;
		}
		if (paused) {
			line.stop();
		} else {
			gainRamp = 0.0;
			line.start();
		}
	}

	public synchronized void close() {
		if (line != null) {
			try {
				line.stop();
				line.flush();
				line.close();
			} catch (IllegalStateException ignored) {
			}
			line = null;
			openedDevice = "";
		}
	}

	// soft limiter above 1.0 prevents harsh clipping when boosted past 100%
	private void applyGainWithLimiter(byte[] buf, int len, double targetGain) {
		int frames = len / 4;
		double step = (targetGain - gainRamp) / Math.max(1, frames);
		double g = gainRamp;
		for (int i = 0; i < len; i += 4) {
			g += step;
			short l = (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8));
			short r = (short) ((buf[i + 2] & 0xFF) | (buf[i + 3] << 8));
			int sl = scaleSample(l, g);
			int sr = scaleSample(r, g);
			buf[i] = (byte) (sl & 0xFF);
			buf[i + 1] = (byte) ((sl >> 8) & 0xFF);
			buf[i + 2] = (byte) (sr & 0xFF);
			buf[i + 3] = (byte) ((sr >> 8) & 0xFF);
		}
		gainRamp = targetGain;
	}

	private static int scaleSample(short sample, double gain) {
		double scaled = (sample / 32768.0) * gain;
		if (Math.abs(scaled) > 0.92) {
			scaled = Math.tanh(scaled);
		}
		return Math.clamp((int) Math.round(scaled * 32767.0), -32768, 32767);
	}
}

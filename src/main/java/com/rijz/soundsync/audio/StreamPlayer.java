package com.rijz.soundsync.audio;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.platform.Binaries;
import com.rijz.soundsync.platform.YtDlpRunner;

import com.google.gson.JsonObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import javax.sound.sampled.LineUnavailableException;

public final class StreamPlayer implements Closeable {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-audio");

	private final Path configDir;
	private final ConfigStore config;
	private final Binaries binaries;
	private final YtDlpRunner ytDlp;
	private final PcmPlayer player = new PcmPlayer();
	private final SpectrumAnalyzer analyzer = new SpectrumAnalyzer();
	private final AtomicLong sessionSeq = new AtomicLong();

	private volatile LoopbackRelay relay;
	private volatile Process ffmpegProc;
	private volatile Thread readerThread;
	private volatile boolean paused;
	private volatile boolean active;
	private volatile double basePositionSec;
	private volatile long bytesPlayed;
	private volatile String currentInput;
	private volatile double fadeScale = 1.0;

	public StreamPlayer(Path configDir, ConfigStore config, Binaries binaries, YtDlpRunner ytDlp) {
		this.configDir = configDir;
		this.config = config;
		this.binaries = binaries;
		this.ytDlp = ytDlp;
	}

	public SpectrumAnalyzer analyzer() {
		return analyzer;
	}

	public boolean isActive() {
		return active;
	}

	public boolean isPaused() {
		return paused;
	}

	public double positionSec() {
		double delta = bytesPlayed / (double) (PcmPlayer.SAMPLE_RATE * 4);
		double speed = Math.max(0.5, config.get().speed);
		return basePositionSec + delta * speed;
	}

	public String prepareRelay(JsonObject info, String fallbackUrl) throws IOException {
		openRelay();
		String url = relay.register(info, fallbackUrl);
		relay.warm(url, 25);
		return url;
	}

	public String prepareVideoRelay(JsonObject info, String fallbackUrl, String formatSelector) throws IOException {
		openRelay();
		String url = relay.register(info, fallbackUrl, formatSelector);
		relay.warm(url, 25);
		return url;
	}

	public String relayErrorFor(String url) {
		LoopbackRelay r = relay;
		return r == null ? null : r.errorFor(url);
	}

	public synchronized void startStream(String input, double startSec, Runnable onEnded, Consumer<Throwable> onError)
			throws IOException {
		String ffmpeg = binaries.ffmpegBinary();
		if (ffmpeg == null) {
			throw new IOException("ffmpeg_missing");
		}
		stopProcessOnly();

		long seq = sessionSeq.incrementAndGet();
		this.currentInput = input;
		this.basePositionSec = Math.max(0.0, startSec);
		this.bytesPlayed = 0L;
		this.paused = false;
		this.active = true;
		this.fadeScale = config.get().crossfadeSeconds > 0 ? 0.0 : 1.0;

		try {
			player.open(config.get().audioDevice);
		} catch (LineUnavailableException ex) {
			active = false;
			throw new IOException("no_audio_device: " + ex.getMessage(), ex);
		}

		Settings cfg = config.get();
		List<String> cmd = new ArrayList<>();
		cmd.add(ffmpeg);
		cmd.add("-hide_banner");
		cmd.add("-loglevel");
		cmd.add("error");
		if (startSec >= 0.5) {
			cmd.add("-ss");
			cmd.add(String.format(Locale.ROOT, "%.2f", startSec));
		}
		cmd.add("-i");
		cmd.add(input);
		String filterExpr = FilterChain.build(cfg.activeFilters, cfg.eq(), cfg.speed, cfg.pitch, cfg.loudnessNorm);
		if (!filterExpr.isEmpty()) {
			cmd.add("-af");
			cmd.add(filterExpr);
		}
		cmd.add("-f");
		cmd.add("s16le");
		cmd.add("-ar");
		cmd.add(String.valueOf(PcmPlayer.SAMPLE_RATE));
		cmd.add("-ac");
		cmd.add("2");
		cmd.add("-");

		Process proc = new ProcessBuilder(cmd).start();
		this.ffmpegProc = proc;

		readerThread = Thread.ofPlatform().daemon(true).name("sound-sync-audio").start(() -> {
			byte[] buf = new byte[4096];
			boolean finishedNormally = false;
			int crossfadeMs = Math.max(0, cfg.crossfadeSeconds) * 1000;
			long startedAt = System.currentTimeMillis();
			try (InputStream in = proc.getInputStream()) {
				int n;
				while (seq == sessionSeq.get() && (n = in.read(buf)) != -1) {
					while (paused && seq == sessionSeq.get()) {
						analyzer.decay();
						Thread.sleep(25L);
					}
					if (seq != sessionSeq.get()) {
						break;
					}
					if (crossfadeMs > 0) {
						long elapsed = System.currentTimeMillis() - startedAt;
						fadeScale = Math.clamp(elapsed / (double) Math.min(2500, crossfadeMs), 0.0, 1.0);
					} else {
						fadeScale = 1.0;
					}
					player.write(buf, n, config.get().volume, fadeScale, analyzer);
					bytesPlayed += n;
				}
				if (seq == sessionSeq.get()) {
					finishedNormally = true;
				}
			} catch (InterruptedException ignored) {
				Thread.currentThread().interrupt();
			} catch (Exception ex) {
				if (seq == sessionSeq.get()) {
					LOGGER.warn("Audio stream interrupted: {}", ex.getMessage());
					if (onError != null) {
						onError.accept(ex);
					}
				}
			} finally {
				if (seq == sessionSeq.get()) {
					active = false;
					analyzer.reset();
					if (finishedNormally && onEnded != null) {
						onEnded.run();
					}
				}
			}
		});
	}

	public synchronized void setPaused(boolean value) {
		this.paused = value;
		player.setPaused(value);
	}

	public synchronized void reloadFiltersAtCurrentPos(Runnable onEnded, Consumer<Throwable> onError) {
		if (currentInput == null || !active) {
			return;
		}
		boolean wasPaused = paused;
		double pos = positionSec();
		try {
			startStream(currentInput, pos, onEnded, onError);
			if (wasPaused) {
				setPaused(true);
			}
		} catch (IOException ex) {
			if (onError != null) {
				onError.accept(ex);
			}
		}
	}

	public synchronized void stop() {
		sessionSeq.incrementAndGet();
		active = false;
		paused = false;
		currentInput = null;
		basePositionSec = 0.0;
		bytesPlayed = 0L;
		stopProcessOnly();
		player.flush();
		analyzer.reset();
	}

	@Override
	public synchronized void close() {
		stop();
		player.close();
		if (relay != null) {
			relay.close();
			relay = null;
		}
	}

	private void openRelay() throws IOException {
		String bin = binaries.ytDlpBinary();
		if (bin == null) {
			throw new IOException("ytdlp_missing");
		}
		if (relay == null) {
			relay = new LoopbackRelay(configDir, ytDlp, bin);
		}
		relay.start();
	}

	private void stopProcessOnly() {
		Process p = ffmpegProc;
		ffmpegProc = null;
		if (p != null && p.isAlive()) {
			p.destroyForcibly();
		}
		Thread t = readerThread;
		readerThread = null;
		if (t != null && t != Thread.currentThread()) {
			t.interrupt();
		}
	}
}

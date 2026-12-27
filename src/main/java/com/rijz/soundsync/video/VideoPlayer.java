package com.rijz.soundsync.video;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.platform.Binaries;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.platform.NativeImage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.lwjgl.system.MemoryUtil;

public final class VideoPlayer implements Closeable {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-video");
	private static final Identifier TEX_ID = Identifier.fromNamespaceAndPath("soundsync", "video/frame");
	private static final Pattern RES_PAT = Pattern.compile(",\\s*(\\d{2,5})x(\\d{2,5})(?:[\\s,\\[])");
	private static final Pattern FPS_PAT = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*fps");

	private final ConfigStore config;
	private final Binaries binaries;
	private final AtomicLong seq = new AtomicLong();
	private final AtomicBoolean uploadQueued = new AtomicBoolean();
	private final Object frameLock = new Object();

	private volatile Process proc;
	private volatile Thread reader;
	private volatile boolean active;
	private volatile boolean paused;
	private volatile double baseStartSec;
	private volatile VideoFrame frameInfo;
	private volatile int texW;
	private volatile int texH;
	private volatile boolean lagWarned;
	private volatile Runnable onLag;
	private volatile String lastInput;
	private volatile int lastSrcW;
	private volatile int lastSrcH;
	private volatile double lastSrcFps;
	private volatile int lastBoxPxW;
	private volatile int lastBoxPxH;

	private byte[] stagingBuf;
	private int stagingW;
	private int stagingH;
	private DynamicTexture texture;

	public VideoPlayer(ConfigStore config, Binaries binaries) {
		this.config = config;
		this.binaries = binaries;
	}

	public void setOnLag(Runnable callback) {
		this.onLag = callback;
	}

	public boolean isActive() {
		return active;
	}

	public boolean hasFrame() {
		return frameInfo != null && texW > 0 && texH > 0;
	}

	public VideoFrame currentFrame() {
		return frameInfo;
	}

	public double sourceAspect() {
		VideoFrame info = frameInfo;
		if (info != null) {
			return info.aspect();
		}
		if (lastSrcW > 0 && lastSrcH > 0) {
			return lastSrcW / (double) lastSrcH;
		}
		return 16.0 / 9.0;
	}

	public void start(String input, double startSec, int srcW, int srcH, double srcFps, int boxPxW, int boxPxH,
			DoubleSupplier clockSec, Supplier<Double> speedSupplier) throws IOException {
		String ffmpeg = binaries.ffmpegBinary();
		if (ffmpeg == null) {
			throw new IOException("ffmpeg_missing");
		}
		stopProcessOnly();

		int safeSrcW = srcW > 0 ? srcW : 1280;
		int safeSrcH = srcH > 0 ? srcH : 720;
		double safeFps = srcFps > 0.0 ? Math.clamp(srcFps, 1.0, 120.0) : 30.0;
		int[] target = config.get().video.renderCapEnum().resolveSize(safeSrcW, safeSrcH, boxPxW, boxPxH);
		int outW = target[0];
		int outH = target[1];
		int fpsCap = config.get().video.fpsEnum().maxFps();
		double targetFps = fpsCap > 0 ? Math.min(safeFps, fpsCap) : safeFps;

		long id = seq.incrementAndGet();
		this.lastInput = input;
		this.lastSrcW = safeSrcW;
		this.lastSrcH = safeSrcH;
		this.lastSrcFps = safeFps;
		this.lastBoxPxW = boxPxW;
		this.lastBoxPxH = boxPxH;
		this.baseStartSec = Math.max(0.0, startSec);
		this.active = true;
		this.paused = false;
		this.lagWarned = false;

		int frameBytes;
		try {
			frameBytes = Math.multiplyExact(Math.multiplyExact(outW, outH), 4);
		} catch (ArithmeticException ex) {
			active = false;
			throw new IOException("video_frame_too_large", ex);
		}

		double speed = Math.clamp(speedSupplier.get(), 0.5, 2.0);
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
		cmd.add("-an");
		StringBuilder vf = new StringBuilder();
		if (Math.abs(speed - 1.0) >= 0.02) {
			vf.append(String.format(Locale.ROOT, "setpts=PTS/%.3f,", speed));
		}
		if (fpsCap > 0 && fpsCap < safeFps - 0.5) {
			vf.append("fps=").append(fpsCap).append(',');
		}
		// convert 10-bit/HDR to 8-bit SDR
		vf.append("scale=").append(outW).append(':').append(outH).append(":flags=bilinear,format=rgba");
		cmd.add("-vf");
		cmd.add(vf.toString());
		cmd.add("-f");
		cmd.add("rawvideo");
		cmd.add("-pix_fmt");
		cmd.add("rgba");
		cmd.add("-");

		Process p = new ProcessBuilder(cmd).start();
		this.proc = p;

		reader = Thread.ofPlatform().daemon(true).name("sound-sync-video").start(() -> {
			byte[] readBuf;
			try {
				readBuf = new byte[frameBytes];
			} catch (OutOfMemoryError oom) {
				LOGGER.warn("Not enough memory for {}x{} video buffer", outW, outH);
				active = false;
				triggerLag();
				killProc(p);
				return;
			}
			double framePeriod = 1.0 / Math.max(1.0, targetFps);
			long frameIdx = 0L;
			long lagWindowStart = System.currentTimeMillis();
			int renderedInWindow = 0;
			int droppedInWindow = 0;
			try (InputStream in = p.getInputStream()) {
				while (id == seq.get()) {
					while (paused && id == seq.get()) {
						Thread.sleep(25L);
					}
					if (id != seq.get() || !readExact(in, readBuf, frameBytes)) {
						break;
					}
					double pts = baseStartSec + frameIdx * framePeriod * speed;
					frameIdx++;

					double clock = clockSec.getAsDouble();
					double delta = syncDelta(pts, clock);
					if (shouldDrop(delta, framePeriod)) {
						droppedInWindow++;
						checkLag(lagWindowStart, renderedInWindow, droppedInWindow);
						if (System.currentTimeMillis() - lagWindowStart >= 5000L) {
							lagWindowStart = System.currentTimeMillis();
							renderedInWindow = 0;
							droppedInWindow = 0;
						}
						continue;
					}
					if (delta > 0.004) {
						long sleepMs = Math.min(200L, (long) (delta * 1000.0));
						if (sleepMs > 0) {
							Thread.sleep(sleepMs);
						}
					}
					if (id != seq.get()) {
						break;
					}
					publishFrame(readBuf, outW, outH, safeSrcW, safeSrcH, (int) Math.round(targetFps));
					renderedInWindow++;
					if (System.currentTimeMillis() - lagWindowStart >= 5000L) {
						checkLag(lagWindowStart, renderedInWindow, droppedInWindow);
						lagWindowStart = System.currentTimeMillis();
						renderedInWindow = 0;
						droppedInWindow = 0;
					}
				}
			} catch (InterruptedException ignored) {
				Thread.currentThread().interrupt();
			} catch (IOException ex) {
				if (id == seq.get()) {
					LOGGER.debug("Video stream ended: {}", ex.getMessage());
				}
			} finally {
				if (id == seq.get()) {
					active = false;
				}
				killProc(p);
			}
		});
	}

	public static double syncDelta(double framePts, double audioClock) {
		return framePts - audioClock;
	}

	public static boolean shouldDrop(double delta, double framePeriod) {
		return delta < -Math.max(0.04, framePeriod * 1.5);
	}

	public void setPaused(boolean value) {
		this.paused = value;
	}

	public void restartAt(double posSec, int boxPxW, int boxPxH, DoubleSupplier clockSec,
			Supplier<Double> speedSupplier) {
		String input = lastInput;
		if (input == null) {
			return;
		}
		boolean wasPaused = paused;
		try {
			start(input, posSec, lastSrcW, lastSrcH, lastSrcFps, boxPxW > 0 ? boxPxW : lastBoxPxW,
					boxPxH > 0 ? boxPxH : lastBoxPxH, clockSec, speedSupplier);
			if (wasPaused) {
				setPaused(true);
			}
		} catch (IOException ex) {
			LOGGER.warn("Could not restart video: {}", ex.getMessage());
			stop();
		}
	}

	public void stop() {
		seq.incrementAndGet();
		active = false;
		paused = false;
		lastInput = null;
		stopProcessOnly();
		releaseTextureAsync();
	}

	@Override
	public void close() {
		stop();
	}

	private void checkLag(long windowStart, int rendered, int dropped) {
		if (lagWarned || System.currentTimeMillis() - windowStart < 4500L) {
			return;
		}
		int total = rendered + dropped;
		if (total >= 15 && dropped / (double) total > 0.6) {
			lagWarned = true;
			triggerLag();
		}
	}

	private void triggerLag() {
		Runnable cb = onLag;
		if (cb != null) {
			cb.run();
		}
	}

	private void publishFrame(byte[] rgba, int w, int h, int srcW, int srcH, int srcFps) {
		synchronized (frameLock) {
			if (stagingBuf == null || stagingBuf.length != rgba.length) {
				stagingBuf = new byte[rgba.length];
			}
			System.arraycopy(rgba, 0, stagingBuf, 0, rgba.length);
			stagingW = w;
			stagingH = h;
		}
		if (uploadQueued.compareAndSet(false, true)) {
			Minecraft mc = Minecraft.getInstance();
			if (mc == null) {
				uploadQueued.set(false);
				return;
			}
			mc.execute(() -> {
				uploadQueued.set(false);
				if (!active) {
					return;
				}
				uploadOnRenderThread(mc, srcW, srcH, srcFps);
			});
		}
	}

	private void uploadOnRenderThread(Minecraft mc, int srcW, int srcH, int srcFps) {
		int w;
		int h;
		byte[] bytes;
		synchronized (frameLock) {
			if (stagingBuf == null || stagingW <= 0 || stagingH <= 0) {
				return;
			}
			w = stagingW;
			h = stagingH;
			bytes = stagingBuf;
		}
		try {
			if (texture == null || texW != w || texH != h) {
				releaseTextureNow(mc);
				texture = new DynamicTexture(() -> "soundsync_video", w, h, false);
				mc.getTextureManager().register(TEX_ID, texture);
				texW = w;
				texH = h;
			}
			NativeImage img = texture.getPixels();
			if (img == null) {
				return;
			}
			long ptr = img.getPointer();
			if (ptr != 0L) {
				ByteBuffer dst = MemoryUtil.memByteBuffer(ptr, bytes.length);
				synchronized (frameLock) {
					dst.put(0, bytes);
				}
			}
			texture.upload();
			frameInfo = new VideoFrame(TEX_ID, w, h, srcW, srcH, srcFps);
		} catch (OutOfMemoryError oom) {
			LOGGER.warn("Out of memory uploading {}x{} video texture", w, h);
			releaseTextureNow(mc);
			triggerLag();
			stop();
		}
	}

	private void releaseTextureAsync() {
		frameInfo = null;
		texW = 0;
		texH = 0;
		synchronized (frameLock) {
			stagingBuf = null;
			stagingW = 0;
			stagingH = 0;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			mc.execute(() -> releaseTextureNow(mc));
		}
	}

	private void releaseTextureNow(Minecraft mc) {
		if (texture != null) {
			texture = null;
			mc.getTextureManager().release(TEX_ID);
		}
	}

	private void stopProcessOnly() {
		Process p = proc;
		proc = null;
		killProc(p);
		Thread t = reader;
		reader = null;
		if (t != null && t != Thread.currentThread()) {
			t.interrupt();
		}
	}

	private static void killProc(Process p) {
		if (p != null && p.isAlive()) {
			p.descendants().forEach(ProcessHandle::destroyForcibly);
			p.destroyForcibly();
		}
	}

	public static VideoFormat probeLocal(String ffmpegBin, String path) {
		if (ffmpegBin == null || path == null || path.isBlank()) {
			return null;
		}
		Process p = null;
		try {
			p = new ProcessBuilder(ffmpegBin, "-hide_banner", "-i", path).start();
			p.getOutputStream().close();
			byte[] errBytes = p.getErrorStream().readAllBytes();
			p.waitFor(5, TimeUnit.SECONDS);
			String err = new String(errBytes, StandardCharsets.UTF_8);
			for (String line : err.split("\\r?\\n")) {
				if (!line.contains("Video:")) {
					continue;
				}
				Matcher rm = RES_PAT.matcher(line);
				if (!rm.find()) {
					continue;
				}
				int w = Integer.parseInt(rm.group(1));
				int h = Integer.parseInt(rm.group(2));
				Matcher fm = FPS_PAT.matcher(line);
				double fps = fm.find() ? Double.parseDouble(fm.group(1)) : 30.0;
				return new VideoFormat("local", w, h, fps, "local", true, 0.0);
			}
		} catch (IOException | InterruptedException | NumberFormatException ignored) {
			if (Thread.currentThread().isInterrupted()) {
				Thread.currentThread().interrupt();
			}
		} finally {
			killProc(p);
		}
		return null;
	}

	private static boolean readExact(InputStream in, byte[] dst, int len) throws IOException {
		int off = 0;
		while (off < len) {
			int n = in.read(dst, off, len - off);
			if (n < 0) {
				return false;
			}
			off += n;
		}
		return true;
	}
}

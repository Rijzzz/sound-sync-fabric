package com.rijz.soundsync.platform;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.core.ZipExtractor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

public final class Binaries {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-bin");
	private static final String YTDLP_RELEASES = "https://github.com/yt-dlp/yt-dlp/releases";
	private static final String FFMPEG_WIN_ZIP = "https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-win64-gpl.zip";
	private static final long UPDATE_INTERVAL_MS = 24L * 3600_000L;
	private static final long MAX_DOWNLOAD_BYTES = 350L * 1024L * 1024L;
	private static final long MAX_FFMPEG_EXE_BYTES = 450L * 1024L * 1024L;

	private final Path binDir;
	private final Path dataDir;
	private final ConfigStore configManager;
	private final ProxyHttpClient http;

	private volatile String ytDlpBinary;
	private volatile String ytDlpVersion;
	private volatile String ffmpegBinary;
	private volatile String ffmpegVersion;
	private volatile JsRuntimes.RuntimeSpec jsRuntime;
	private volatile String statusKey = "soundsync.diag.checking";

	public Binaries(Path configDir, ConfigStore configManager, ProxyHttpClient http) {
		this.binDir = configDir.resolve("bin");
		this.dataDir = configDir;
		this.configManager = configManager;
		this.http = http;
	}

	public String ytDlpBinary() {
		return ytDlpBinary;
	}

	public String ytDlpVersion() {
		return ytDlpVersion;
	}

	public String ffmpegBinary() {
		return ffmpegBinary;
	}

	public String ffmpegVersion() {
		return ffmpegVersion;
	}

	public JsRuntimes.RuntimeSpec jsRuntime() {
		return jsRuntime;
	}

	public String statusKey() {
		return statusKey;
	}

	public synchronized void refresh(boolean allowDownload, boolean forceUpdate) {
		cleanupStaleStaging();
		jsRuntime = JsRuntimes.detect();
		resolveYtDlp(allowDownload, forceUpdate);
		resolveFfmpeg(allowDownload);
		if (ytDlpBinary != null && ffmpegBinary != null) {
			statusKey = "soundsync.diag.ready";
		} else if (ytDlpBinary == null) {
			statusKey = "soundsync.error.ytdlp_missing";
		} else {
			statusKey = "soundsync.error.ffmpeg_missing";
		}
	}

	public static String ytDlpAssetName() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
		boolean arm64 = arch.contains("aarch64") || arch.contains("arm64");
		boolean x86 = arch.equals("x86") || arch.equals("i386") || arch.equals("i686");
		if (os.contains("win")) {
			if (arm64) {
				return "yt-dlp_win_arm64.zip";
			}
			return x86 ? "yt-dlp_win_x86.zip" : "yt-dlp_win.zip";
		}
		if (os.contains("mac")) {
			return "yt-dlp_macos.zip";
		}
		if (os.contains("linux")) {
			return arm64 ? "yt-dlp_linux_aarch64.zip" : "yt-dlp_linux.zip";
		}
		return null;
	}

	private void resolveYtDlp(boolean allowDownload, boolean forceUpdate) {
		String custom = configManager.get().ytDlpPath;
		if (!custom.isEmpty()) {
			String ver = JsRuntimes.probeVersion(custom, List.of("--version"), 30);
			ytDlpBinary = ver != null ? custom : null;
			ytDlpVersion = ver;
			return;
		}

		Path localExe = localYtDlpExe();
		if (Files.isRegularFile(localExe)) {
			String ver = JsRuntimes.probeVersion(localExe.toString(), List.of("--version"), 30);
			if (ver != null) {
				ytDlpBinary = localExe.toString();
				ytDlpVersion = ver;
				if (allowDownload && (forceUpdate || shouldCheckUpdate())) {
					tryUpdateYtDlp(ver);
				}
				return;
			}
		}

		String sys = JsRuntimes.findOnPath("yt-dlp");
		if (sys != null) {
			String ver = JsRuntimes.probeVersion(sys, List.of("--version"), 30);
			if (ver != null) {
				ytDlpBinary = sys;
				ytDlpVersion = ver;
				return;
			}
		}

		if (allowDownload && !configManager.get().offlineMode) {
			if (installYtDlp()) {
				String ver = JsRuntimes.probeVersion(localExe.toString(), List.of("--version"), 45);
				ytDlpBinary = ver != null ? localExe.toString() : null;
				ytDlpVersion = ver;
				return;
			}
		}
		ytDlpBinary = null;
		ytDlpVersion = null;
	}

	private void tryUpdateYtDlp(String currentVer) {
		if (!configManager.get().autoUpdateYtDlp || configManager.get().offlineMode) {
			return;
		}
		try {
			String loc = http.resolveHeadLocation(YTDLP_RELEASES + "/latest", 15);
			if (loc == null) {
				return;
			}
			int idx = loc.lastIndexOf("/tag/");
			if (idx < 0) {
				return;
			}
			String latest = loc.substring(idx + 5);
			if (latest.equals(currentVer)) {
				markChecked();
				return;
			}
			LOGGER.info("Updating yt-dlp {} -> {}", currentVer, latest);
			if (installYtDlp()) {
				ytDlpVersion = JsRuntimes.probeVersion(localYtDlpExe().toString(), List.of("--version"), 45);
			}
		} catch (Exception ex) {
			LOGGER.warn("yt-dlp update check failed: {}", ex.getMessage());
		}
	}

	private boolean installYtDlp() {
		String asset = ytDlpAssetName();
		if (asset == null) {
			return false;
		}
		Path installDir = binDir.resolve("yt-dlp-dist");
		Path staging = binDir.resolve(".yt-dlp-" + ProcessHandle.current().pid() + "-" + System.currentTimeMillis());
		try {
			statusKey = "soundsync.diag.downloading_ytdlp";
			byte[] zip = http.getBytes(YTDLP_RELEASES + "/latest/download/" + asset, Map.of(), 120, MAX_DOWNLOAD_BYTES);
			if (zip.length < 1024 * 1024) {
				throw new IOException("Downloaded yt-dlp zip is too small");
			}
			deleteRecursive(staging);
			ZipExtractor.extract(zip, staging);
			Path found = findFileStartingWith(staging, "yt-dlp");
			if (found == null) {
				throw new IOException("No yt-dlp executable in archive");
			}
			Path targetExe = staging.resolve(localYtDlpExe().getFileName().toString());
			if (!found.equals(targetExe)) {
				Files.move(found, targetExe, StandardCopyOption.REPLACE_EXISTING);
			}
			if (!isWindows()) {
				targetExe.toFile().setExecutable(true, false);
			}
			// longer timeout because Defender scans freshly unpacked Python binaries on
			// Windows
			String ver = JsRuntimes.probeVersion(targetExe.toString(), List.of("--version"), 45);
			if (ver == null) {
				throw new IOException("Downloaded yt-dlp failed to start");
			}
			Path backup = binDir.resolve("yt-dlp-dist.old");
			deleteRecursive(backup);
			if (Files.exists(installDir)) {
				Files.move(installDir, backup, StandardCopyOption.REPLACE_EXISTING);
			}
			Files.move(staging, installDir, StandardCopyOption.REPLACE_EXISTING);
			deleteRecursive(backup);
			markChecked();
			return true;
		} catch (Exception ex) {
			LOGGER.warn("Could not install yt-dlp: {}", ex.getMessage());
			deleteRecursive(staging);
			return false;
		}
	}

	private void resolveFfmpeg(boolean allowDownload) {
		String custom = configManager.get().ffmpegPath;
		if (!custom.isEmpty()) {
			String ver = JsRuntimes.probeVersion(custom, List.of("-version"), 10);
			ffmpegBinary = ver != null ? custom : null;
			ffmpegVersion = ver;
			return;
		}

		Path localExe = localFfmpegExe();
		if (Files.isRegularFile(localExe)) {
			String ver = JsRuntimes.probeVersion(localExe.toString(), List.of("-version"), 10);
			if (ver != null) {
				ffmpegBinary = localExe.toString();
				ffmpegVersion = ver;
				return;
			}
		}

		String sys = JsRuntimes.findOnPath("ffmpeg");
		if (sys != null) {
			String ver = JsRuntimes.probeVersion(sys, List.of("-version"), 10);
			if (ver != null) {
				ffmpegBinary = sys;
				ffmpegVersion = ver;
				return;
			}
		}

		if (allowDownload && isWindows() && !configManager.get().offlineMode) {
			if (installWindowsFfmpeg()) {
				String ver = JsRuntimes.probeVersion(localExe.toString(), List.of("-version"), 15);
				ffmpegBinary = ver != null ? localExe.toString() : null;
				ffmpegVersion = ver;
				return;
			}
		}
		ffmpegBinary = null;
		ffmpegVersion = null;
	}

	private boolean installWindowsFfmpeg() {
		Path staging = binDir.resolve(".ffmpeg-" + ProcessHandle.current().pid() + ".exe");
		try {
			statusKey = "soundsync.diag.downloading_ffmpeg";
			byte[] zip = http.getBytes(FFMPEG_WIN_ZIP, Map.of(), 240, MAX_DOWNLOAD_BYTES);
			if (zip.length < 10 * 1024 * 1024) {
				throw new IOException("Downloaded ffmpeg zip is too small");
			}
			Files.deleteIfExists(staging);
			// only unpack ffmpeg.exe to stay under the zip size cap
			ZipExtractor.extractSingleFile(zip, "ffmpeg.exe", staging, MAX_FFMPEG_EXE_BYTES);
			String ver = JsRuntimes.probeVersion(staging.toString(), List.of("-version"), 15);
			if (ver == null) {
				throw new IOException("Downloaded ffmpeg failed to start");
			}
			Files.createDirectories(binDir.resolve("ffmpeg"));
			Files.move(staging, localFfmpegExe(), StandardCopyOption.REPLACE_EXISTING);
			return true;
		} catch (Exception ex) {
			LOGGER.warn("Could not install ffmpeg: {}", ex.getMessage());
			try {
				Files.deleteIfExists(staging);
			} catch (IOException ignored) {
			}
			return false;
		}
	}

	private Path localYtDlpExe() {
		return binDir.resolve("yt-dlp-dist").resolve(isWindows() ? "yt-dlp.exe" : "yt-dlp");
	}

	private Path localFfmpegExe() {
		return binDir.resolve("ffmpeg").resolve(isWindows() ? "ffmpeg.exe" : "ffmpeg");
	}

	private boolean shouldCheckUpdate() {
		Path marker = dataDir.resolve("yt-dlp.checked");
		if (!Files.exists(marker)) {
			return true;
		}
		try {
			return System.currentTimeMillis() - Files.getLastModifiedTime(marker).toMillis() >= UPDATE_INTERVAL_MS;
		} catch (IOException ex) {
			return true;
		}
	}

	private void markChecked() {
		try {
			Files.createDirectories(dataDir);
			Files.writeString(dataDir.resolve("yt-dlp.checked"), String.valueOf(System.currentTimeMillis()),
					StandardCharsets.UTF_8);
		} catch (IOException ignored) {
		}
	}

	private static boolean isWindows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	}

	private static Path findFileStartingWith(Path dir, String prefix) throws IOException {
		try (Stream<Path> s = Files.list(dir)) {
			return s.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().startsWith(prefix)).findFirst()
					.orElse(null);
		}
	}

	private void cleanupStaleStaging() {
		if (!Files.isDirectory(binDir)) {
			return;
		}
		try (Stream<Path> s = Files.list(binDir)) {
			s.forEach(p -> {
				String name = p.getFileName().toString();
				if (name.startsWith(".yt-dlp-") || name.startsWith(".ffmpeg-")) {
					deleteRecursive(p);
				}
			});
		} catch (IOException ignored) {
		}
	}

	private static void deleteRecursive(Path dir) {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> s = Files.walk(dir)) {
			s.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
				try {
					Files.deleteIfExists(p);
				} catch (IOException ignored) {
				}
			});
		} catch (IOException ignored) {
		}
	}
}

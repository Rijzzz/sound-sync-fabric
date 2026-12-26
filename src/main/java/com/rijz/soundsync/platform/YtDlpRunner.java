package com.rijz.soundsync.platform;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.core.PrioritySemaphore;
import com.rijz.soundsync.core.UrlSafety;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class YtDlpRunner {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-ytdlp");
	private static final int MAX_CONCURRENT = 4;
	private static final int TIMEOUT_SEC = 45;

	private final ConfigStore configManager;
	private final Binaries binaries;
	private final PrioritySemaphore limiter;

	public YtDlpRunner(ConfigStore configManager, Binaries binaries) {
		this.configManager = configManager;
		this.binaries = binaries;
		this.limiter = new PrioritySemaphore(MAX_CONCURRENT);
	}

	public List<String> baseArgs() {
		Settings cfg = configManager.get();
		List<String> args = new ArrayList<>();
		args.add("--ignore-config");
		args.add("--no-warnings");
		args.add("--no-progress");
		args.add("--socket-timeout");
		args.add("10");
		args.add("--retries");
		args.add("2");

		JsRuntimes.RuntimeSpec js = binaries.jsRuntime();
		if (js != null) {
			args.add("--js-runtimes");
			args.add(js.ytDlpArg());
		}

		if (!cfg.cookiesFile.isEmpty()) {
			args.add("--cookies");
			args.add(cfg.cookiesFile);
		}

		if (!cfg.youtubePoToken.isEmpty()) {
			args.add("--extractor-args");
			args.add("youtube:po_token=web.gvs+" + cfg.youtubePoToken + ";player_client=web,default");
		}

		List<String> proxies = cfg.proxyList();
		if (!proxies.isEmpty()) {
			args.add("--proxy");
			args.add(proxies.get(0));
		}
		return args;
	}

	public JsonObject runJson(String target, List<String> extraArgs, boolean highPriority) throws IOException {
		Settings cfg = configManager.get();
		if (cfg.offlineMode) {
			throw new IOException("offline_mode");
		}
		if (cfg.strictProxy && cfg.proxyList().isEmpty()) {
			throw new IOException("proxy_required");
		}
		String bin = binaries.ytDlpBinary();
		if (bin == null) {
			throw new IOException("ytdlp_missing");
		}

		List<String> cmd = new ArrayList<>();
		cmd.add(bin);
		cmd.addAll(baseArgs());
		cmd.addAll(extraArgs);
		cmd.add("--dump-single-json");
		cmd.add("--");
		cmd.add(target);

		try {
			limiter.acquire(highPriority);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted waiting for yt-dlp", ex);
		}

		Process proc = null;
		try {
			proc = new ProcessBuilder(cmd).start();
			proc.getOutputStream().close();
			Process ref = proc;
			ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
			ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
			Thread outReader = Thread.ofVirtual().start(() -> pump(ref.getInputStream(), outBuf, 32 * 1024 * 1024));
			Thread errReader = Thread.ofVirtual().start(() -> pump(ref.getErrorStream(), errBuf, 512 * 1024));

			boolean finished = proc.waitFor(TIMEOUT_SEC, TimeUnit.SECONDS);
			if (!finished) {
				killTree(proc);
				outReader.join(1000L);
				errReader.join(1000L);
				LOGGER.warn("yt-dlp timed out target={} outBytes={} err={} args={}", UrlSafety.redactSecrets(target),
						outBuf.size(), cleanError(errBuf.toString(StandardCharsets.UTF_8)),
						UrlSafety.redactSecrets(String.join(" ", cmd)));
				throw new IOException("yt-dlp timed out after " + TIMEOUT_SEC + "s");
			}
			outReader.join(2000L);
			errReader.join(2000L);

			String stderr = errBuf.toString(StandardCharsets.UTF_8);
			if (proc.exitValue() != 0) {
				String clean = cleanError(stderr);
				LOGGER.warn("yt-dlp failed for {}: {}", UrlSafety.redactSecrets(target),
						UrlSafety.redactSecrets(clean));
				throw new IOException(clean);
			}
			String stdout = outBuf.toString(StandardCharsets.UTF_8);
			return JsonParser.parseString(stdout).getAsJsonObject();
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			if (proc != null) {
				killTree(proc);
			}
			throw new IOException("yt-dlp interrupted", ex);
		} catch (RuntimeException ex) {
			throw new IOException("yt-dlp returned invalid JSON", ex);
		} finally {
			limiter.release();
		}
	}

	public static String cleanError(String stderr) {
		if (stderr == null || stderr.isBlank()) {
			return "yt-dlp failed";
		}
		String chosen = null;
		String last = null;
		for (String line : stderr.split("\\r?\\n")) {
			String trimmed = line.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			last = trimmed;
			if (trimmed.startsWith("ERROR:")) {
				chosen = trimmed;
			}
		}
		String out = chosen != null ? chosen : (last != null ? last : "yt-dlp failed");
		out = out.replaceFirst("^ERROR:\\s*", "").replaceFirst("^\\[[^]]+]\\s*[\\w-]+:\\s*", "");
		return UrlSafety.redactSecrets(out.length() > 260 ? out.substring(0, 260) : out);
	}

	private static void killTree(Process proc) {
		proc.descendants().forEach(ProcessHandle::destroyForcibly);
		proc.destroyForcibly();
	}

	private static void pump(InputStream in, ByteArrayOutputStream dst, int maxBytes) {
		byte[] buf = new byte[8192];
		try {
			int n;
			while ((n = in.read(buf)) != -1) {
				if (dst.size() < maxBytes) {
					dst.write(buf, 0, Math.min(n, maxBytes - dst.size()));
				}
			}
		} catch (IOException ignored) {
		}
	}
}

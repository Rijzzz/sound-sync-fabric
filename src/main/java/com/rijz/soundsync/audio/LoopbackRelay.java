package com.rijz.soundsync.audio;

import com.rijz.soundsync.platform.YtDlpRunner;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

public final class LoopbackRelay implements Closeable {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-relay");
	private static final int MAX_ENTRIES = 200;
	private static final int WARM_BUFFER_CAP = 8 * 1024 * 1024;
	private static final List<String> UNUSED_KEYS = List.of("automatic_captions", "subtitles", "thumbnails", "heatmap",
			"chapters", "description", "requested_subtitles");

	private final Path dir;
	private final YtDlpRunner ytDlp;
	private final String ytDlpBin;
	private final SecureRandom random = new SecureRandom();
	private final Map<String, RelayEntry> entries = new LinkedHashMap<>();
	private final Map<String, String> errors = new ConcurrentHashMap<>();

	private HttpServer server;
	private int port;

	public LoopbackRelay(Path configDir, YtDlpRunner ytDlp, String ytDlpBin) {
		this.dir = configDir.resolve("relay").resolve(String.valueOf(ProcessHandle.current().pid()));
		this.ytDlp = ytDlp;
		this.ytDlpBin = ytDlpBin;
		cleanDir(this.dir);
		try {
			Files.createDirectories(this.dir);
		} catch (IOException ex) {
			LOGGER.warn("Could not create relay dir: {}", ex.getMessage());
		}
	}

	public synchronized void start() throws IOException {
		if (server != null) {
			return;
		}
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		port = server.getAddress().getPort();
		server.createContext("/", this::handle);
		server.setExecutor(command -> Thread.ofVirtual().name("sound-sync-relay").start(command));
		server.start();
	}

	public synchronized String register(JsonObject info, String fallbackUrl) throws IOException {
		return register(info, fallbackUrl, "bestaudio/best");
	}

	public synchronized String register(JsonObject info, String fallbackUrl, String defaultFormat) throws IOException {
		start();
		byte[] idBytes = new byte[12];
		random.nextBytes(idBytes);
		String id = HexFormat.of().formatHex(idBytes);

		Path infoFile = null;
		String format = defaultFormat == null || defaultFormat.isBlank() ? "bestaudio/best" : defaultFormat;
		if (info != null) {
			JsonObject trimmed = trimInfo(info);
			infoFile = dir.resolve(id + ".json");
			Files.writeString(infoFile, trimmed.toString(), StandardCharsets.UTF_8);
			if (trimmed.has("format_id")) {
				format = trimmed.get("format_id").getAsString();
			}
		}

		RelayEntry entry = new RelayEntry(infoFile, format, fallbackUrl);
		entries.put(id, entry);
		while (entries.size() > MAX_ENTRIES) {
			String oldest = entries.keySet().iterator().next();
			forget(oldest);
		}
		return "http://127.0.0.1:" + port + "/" + id;
	}

	public void warm(String relayUrl, int timeoutSec) throws IOException {
		String id = idOf(relayUrl);
		RelayEntry entry;
		synchronized (this) {
			entry = id == null ? null : entries.get(id);
		}
		if (entry == null) {
			throw new IOException("Unknown relay stream");
		}
		dropPending(entry);

		Download dl = spawnDownload(id, entry);
		PendingWarm pending = new PendingWarm(dl);
		entry.pending = pending;

		Thread reader = Thread.ofVirtual().start(() -> {
			byte[] buf = new byte[16 * 1024];
			try (InputStream in = dl.proc.getInputStream()) {
				int n;
				while ((n = in.read(buf)) != -1) {
					synchronized (pending) {
						if (pending.handedOff) {
							if (pending.passthrough != null) {
								pending.passthrough.write(buf, 0, n);
								pending.passthrough.flush();
							} else {
								break;
							}
						} else {
							pending.chunks.write(buf, 0, n);
							pending.gotBytes = true;
							pending.notifyAll();
							while (!pending.handedOff && pending.chunks.size() >= WARM_BUFFER_CAP && !pending.aborted) {
								pending.wait(100L);
							}
							if (pending.aborted) {
								break;
							}
						}
					}
				}
			} catch (Exception ignored) {
			} finally {
				synchronized (pending) {
					pending.eof = true;
					pending.notifyAll();
				}
			}
		});

		long deadline = System.currentTimeMillis() + Math.max(5, timeoutSec) * 1000L;
		synchronized (pending) {
			while (!pending.gotBytes && !pending.eof) {
				long left = deadline - System.currentTimeMillis();
				if (left <= 0) {
					dropPending(entry);
					throw new IOException("No audio received within " + timeoutSec + "s");
				}
				try {
					pending.wait(Math.min(left, 250L));
				} catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
					dropPending(entry);
					throw new IOException("Interrupted warming stream", ex);
				}
			}
		}

		if (!pending.gotBytes) {
			try {
				reader.join(500L);
				dl.proc.waitFor(1, TimeUnit.SECONDS);
				if (dl.stderrThread != null) {
					dl.stderrThread.join(400L);
				}
			} catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			dropPending(entry);
			String err = errors.get(id);
			throw new IOException(err != null ? err : "Source returned no audio");
		}
	}

	public String errorFor(String relayUrl) {
		String id = idOf(relayUrl);
		return id == null ? null : errors.get(id);
	}

	public static JsonObject trimInfo(JsonObject info) {
		JsonObject copy = info.deepCopy();
		for (String key : UNUSED_KEYS) {
			copy.remove(key);
		}
		if (copy.has("formats") && copy.get("formats").isJsonArray() && copy.has("format_id")) {
			String chosen = copy.get("format_id").getAsString();
			JsonArray filtered = new JsonArray();
			for (JsonElement el : copy.getAsJsonArray("formats")) {
				if (el.isJsonObject() && chosen.equals(getString(el.getAsJsonObject(), "format_id"))) {
					filtered.add(el);
				}
			}
			if (!filtered.isEmpty()) {
				copy.add("formats", filtered);
			}
		}
		return copy;
	}

	@Override
	public synchronized void close() {
		for (String id : new ArrayList<>(entries.keySet())) {
			forget(id);
		}
		if (server != null) {
			server.stop(0);
			server = null;
		}
		cleanDir(dir);
	}

	private void handle(HttpExchange exchange) throws IOException {
		String path = exchange.getRequestURI().getPath();
		String id = path.startsWith("/") ? path.substring(1) : path;
		RelayEntry entry;
		synchronized (this) {
			entry = entries.get(id);
		}
		if (entry == null || !"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
			exchange.sendResponseHeaders(404, -1);
			exchange.close();
			return;
		}

		exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
		exchange.getResponseHeaders().set("Cache-Control", "no-store");
		exchange.sendResponseHeaders(200, 0);

		PendingWarm pending;
		synchronized (this) {
			pending = entry.pending;
			entry.pending = null;
		}

		try (OutputStream out = exchange.getResponseBody()) {
			if (pending != null) {
				synchronized (pending) {
					out.write(pending.chunks.toByteArray());
					out.flush();
					pending.chunks.reset();
					pending.passthrough = out;
					pending.handedOff = true;
					pending.notifyAll();
					while (!pending.eof) {
						pending.wait(250L);
					}
				}
				pending.download.kill();
			} else {
				Download dl = spawnDownload(id, entry);
				try (InputStream in = dl.proc.getInputStream()) {
					byte[] buf = new byte[16 * 1024];
					int n;
					while ((n = in.read(buf)) != -1) {
						out.write(buf, 0, n);
					}
					out.flush();
				} finally {
					dl.kill();
				}
			}
		} catch (Exception ignored) {
			if (pending != null) {
				pending.abort();
			}
		} finally {
			exchange.close();
		}
	}

	private Download spawnDownload(String id, RelayEntry entry) throws IOException {
		List<String> cmd = new ArrayList<>();
		cmd.add(ytDlpBin);
		cmd.addAll(ytDlp.baseArgs());
		cmd.add("--quiet");
		cmd.add("--no-part");
		cmd.add("--no-playlist");
		cmd.add("-o");
		cmd.add("-");
		if (entry.infoFile != null) {
			cmd.add("--load-info-json");
			cmd.add(entry.infoFile.toString());
			cmd.add("-f");
			cmd.add(entry.format);
		} else {
			cmd.add("--");
			cmd.add(entry.url);
		}
		Process proc = new ProcessBuilder(cmd).start();
		Thread stderrThread = Thread.ofVirtual().start(() -> {
			try {
				String stderr = new String(proc.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
				int code = proc.waitFor();
				if (code != 0 && !stderr.isBlank()) {
					errors.put(id, YtDlpRunner.cleanError(stderr));
				}
			} catch (Exception ignored) {
			}
		});
		return new Download(proc, stderrThread);
	}

	private String idOf(String url) {
		if (url == null || port == 0) {
			return null;
		}
		String prefix = "http://127.0.0.1:" + port + "/";
		return url.startsWith(prefix) ? url.substring(prefix.length()) : null;
	}

	private void forget(String id) {
		RelayEntry entry = entries.remove(id);
		errors.remove(id);
		if (entry == null) {
			return;
		}
		dropPending(entry);
		if (entry.infoFile != null) {
			try {
				Files.deleteIfExists(entry.infoFile);
			} catch (IOException ignored) {
			}
		}
	}

	private static void dropPending(RelayEntry entry) {
		PendingWarm p = entry.pending;
		if (p != null) {
			entry.pending = null;
			p.abort();
		}
	}

	private static String getString(JsonObject obj, String key) {
		return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsString() : null;
	}

	private static void cleanDir(Path dir) {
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

	private static final class RelayEntry {
		final Path infoFile;
		final String format;
		final String url;
		volatile PendingWarm pending;

		RelayEntry(Path infoFile, String format, String url) {
			this.infoFile = infoFile;
			this.format = format;
			this.url = url;
		}
	}

	private static final class Download {
		final Process proc;
		final Thread stderrThread;

		Download(Process proc, Thread stderrThread) {
			this.proc = proc;
			this.stderrThread = stderrThread;
		}

		void kill() {
			if (proc.isAlive()) {
				proc.destroyForcibly();
			}
		}
	}

	private static final class PendingWarm {
		final Download download;
		final ByteArrayOutputStream chunks = new ByteArrayOutputStream();
		OutputStream passthrough;
		boolean gotBytes;
		boolean handedOff;
		boolean aborted;
		boolean eof;

		PendingWarm(Download download) {
			this.download = download;
		}

		void abort() {
			synchronized (this) {
				aborted = true;
				eof = true;
				passthrough = null;
				notifyAll();
			}
			download.kill();
		}
	}
}

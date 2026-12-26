package com.rijz.soundsync.platform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class JsRuntimes {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-bin");
	private static final List<RuntimeCandidate> CANDIDATES = List.of(new RuntimeCandidate("deno", "deno"),
			new RuntimeCandidate("node", "node"), new RuntimeCandidate("quickjs", "qjs"));

	private JsRuntimes() {
	}

	public static RuntimeSpec detect() {
		for (RuntimeCandidate c : CANDIDATES) {
			String found = findOnPath(c.exe());
			if (found != null) {
				return new RuntimeSpec(c.name(), found);
			}
		}
		return null;
	}

	static String findOnPath(String base) {
		boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
		String name = win && !base.endsWith(".exe") ? base + ".exe" : base;
		String pathEnv = System.getenv("PATH");
		if (pathEnv == null) {
			return null;
		}
		for (String dir : pathEnv.split(File.pathSeparator)) {
			if (dir.isBlank()) {
				continue;
			}
			Path candidate = Path.of(dir.trim()).resolve(name);
			if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
				return candidate.toAbsolutePath().toString();
			}
		}
		if (win && base.equals("node")) {
			String local = System.getenv("LOCALAPPDATA");
			if (local != null) {
				Path nvm = Path.of(local, "nvm");
				if (Files.isDirectory(nvm)) {
					try (var stream = Files.list(nvm)) {
						var hit = stream.map(p -> p.resolve("node.exe")).filter(Files::isRegularFile).findFirst();
						if (hit.isPresent()) {
							return hit.get().toAbsolutePath().toString();
						}
					} catch (IOException ignored) {
					}
				}
			}
		}
		return null;
	}

	public static String probeVersion(String bin, List<String> args, int timeoutSec) {
		try {
			List<String> cmd = new ArrayList<>();
			cmd.add(bin);
			cmd.addAll(args);
			Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
			StringBuilder outBuf = new StringBuilder();
			Thread reader = Thread.ofVirtual().start(() -> {
				try {
					outBuf.append(new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
				} catch (IOException ignored) {
				}
			});
			boolean done = p.waitFor(timeoutSec, TimeUnit.SECONDS);
			if (!done) {
				p.destroyForcibly();
				// wait briefly so Windows releases handles on the binary before cleanup
				p.waitFor(3, TimeUnit.SECONDS);
				LOGGER.warn("Timed out probing {} after {}s", bin, timeoutSec);
				return null;
			}
			reader.join(2000L);
			String out = outBuf.toString().trim();
			if (p.exitValue() != 0) {
				LOGGER.warn("Probe failed for {} (exit={}): {}", bin, p.exitValue(),
						out.length() > 240 ? out.substring(0, 240) : out);
				return null;
			}
			return out.isEmpty() ? null : out.lines().findFirst().orElse("").trim();
		} catch (Exception ex) {
			LOGGER.warn("Probe error for {}: {}", bin, ex.getMessage());
			return null;
		}
	}

	public record RuntimeSpec(String name, String path) {
		public String ytDlpArg() {
			return name + ":" + path;
		}
	}

	private record RuntimeCandidate(String name, String exe) {
	}
}

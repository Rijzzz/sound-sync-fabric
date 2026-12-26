package com.rijz.soundsync.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class JsonStore {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-store");
	private static final Pattern SAFE_KEY = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path dir;
	private final Map<String, Object> locks = new ConcurrentHashMap<>();

	public JsonStore(Path dir) {
		this.dir = dir;
		try {
			Files.createDirectories(dir);
		} catch (IOException ex) {
			LOGGER.warn("Could not create store dir {}: {}", dir, ex.getMessage());
		}
	}

	public Path fileFor(String key) {
		if (key == null || !SAFE_KEY.matcher(key).matches()) {
			throw new IllegalArgumentException("Invalid store key: " + key);
		}
		return dir.resolve(key + ".json");
	}

	public <T> T read(String key, Class<T> type) {
		Path file = fileFor(key);
		synchronized (lockFor(key)) {
			if (!Files.exists(file)) {
				return null;
			}
			try {
				String raw = Files.readString(file, StandardCharsets.UTF_8).trim();
				if (raw.isEmpty()) {
					return null;
				}
				return GSON.fromJson(raw, type);
			} catch (IOException | JsonParseException ex) {
				LOGGER.warn("Could not read store entry {}: {}", key, ex.getMessage());
				return null;
			}
		}
	}

	public void write(String key, Object value) {
		Path file = fileFor(key);
		synchronized (lockFor(key)) {
			if (value == null) {
				deleteLocked(file);
				return;
			}
			Path tmp = dir.resolve(key + "." + ProcessHandle.current().pid() + ".tmp");
			try {
				Files.createDirectories(dir);
				Files.writeString(tmp, GSON.toJson(value), StandardCharsets.UTF_8);
				try {
					Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
				} catch (AtomicMoveNotSupportedException ignored) {
					Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
				}
			} catch (IOException ex) {
				LOGGER.warn("Could not write store entry {}: {}", key, ex.getMessage());
				deleteLocked(tmp);
			}
		}
	}

	public void delete(String key) {
		Path file = fileFor(key);
		synchronized (lockFor(key)) {
			deleteLocked(file);
		}
	}

	public List<String> keys() {
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> stream = Files.list(dir)) {
			return stream.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
					.map(n -> n.substring(0, n.length() - 5)).filter(k -> SAFE_KEY.matcher(k).matches()).sorted()
					.toList();
		} catch (IOException ex) {
			return List.of();
		}
	}

	public static Gson gson() {
		return GSON;
	}

	private Object lockFor(String key) {
		return locks.computeIfAbsent(key, ignored -> new Object());
	}

	private static void deleteLocked(Path file) {
		try {
			Files.deleteIfExists(file);
		} catch (IOException ignored) {
		}
	}
}

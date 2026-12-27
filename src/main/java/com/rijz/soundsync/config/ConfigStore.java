package com.rijz.soundsync.config;

import com.rijz.soundsync.core.JsonStore;

import java.nio.file.Path;

public final class ConfigStore {
	private static final String CONFIG_KEY = "settings";

	private final JsonStore store;
	private Settings config;

	public ConfigStore(Path baseDir) {
		this.store = new JsonStore(baseDir);
		this.config = load();
	}

	public synchronized Settings get() {
		return config;
	}

	public synchronized void save() {
		config.sanitize();
		store.write(CONFIG_KEY, config);
	}

	private Settings load() {
		Settings loaded = store.read(CONFIG_KEY, Settings.class);
		boolean missing = loaded == null;
		if (missing) {
			loaded = new Settings();
		}
		loaded.sanitize();
		if (missing) {
			store.write(CONFIG_KEY, loaded);
		}
		return loaded;
	}
}

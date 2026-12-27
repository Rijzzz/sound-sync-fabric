package com.rijz.soundsync.config;

import com.rijz.soundsync.core.EqSettings;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Settings {
	public int volume = 100;
	public int maxVolume = 200;
	public int maxQueueSize = 500;
	public int maxPlaylistSize = 200;
	public int crossfadeSeconds = 0;
	public boolean loudnessNorm = false;
	public boolean duckVanillaMusic = false;
	public boolean restoreSessionOnLaunch = true;
	public boolean autoplay = false;
	public boolean youtubeFallback = true;
	public String audioDevice = "";
	public double speed = 1.0;
	public double pitch = 1.0;
	public double[] eqGains = new double[EqSettings.BAND_COUNT];
	public List<String> activeFilters = new ArrayList<>();

	public String theme = ThemePreset.GRAPHITE.id();
	public boolean dynamicAccent = true;
	public double guiScale = 1.0;
	public boolean reducedMotion = false;
	public boolean enableMusicAlias = false;
	public HudLayout hud = new HudLayout();
	public VideoLayout video = new VideoLayout();

	public boolean offlineMode = false;
	public boolean strictProxy = false;
	public String proxyUrl = "";
	public boolean enableAutocomplete = true;
	public boolean enableLyrics = true;
	public boolean enableSponsorBlock = true;
	public boolean enableRemoteArt = true;
	public boolean autoUpdateYtDlp = true;

	public String ytDlpPath = "";
	public String ffmpegPath = "";
	public String cookiesFile = "";
	public String youtubePoToken = "";
	public String localMusicDir = "";

	public void sanitize() {
		maxVolume = Math.clamp(maxVolume, 100, 200);
		volume = Math.clamp(volume, 0, maxVolume);
		maxQueueSize = Math.clamp(maxQueueSize, 10, 2000);
		maxPlaylistSize = Math.clamp(maxPlaylistSize, 10, 1000);
		crossfadeSeconds = Math.clamp(crossfadeSeconds, 0, 10);
		speed = clampDouble(speed, 0.5, 2.0, 1.0);
		pitch = clampDouble(pitch, 0.5, 2.0, 1.0);
		guiScale = clampDouble(guiScale, 0.6, 1.8, 1.0);
		theme = ThemePreset.fromId(theme).id();
		if (eqGains == null || eqGains.length != EqSettings.BAND_COUNT) {
			eqGains = new double[EqSettings.BAND_COUNT];
		}
		for (int i = 0; i < eqGains.length; i++) {
			eqGains[i] = clampDouble(eqGains[i], EqSettings.MIN_DB, EqSettings.MAX_DB, 0.0);
		}
		if (activeFilters == null) {
			activeFilters = new ArrayList<>();
		} else {
			Set<String> dedup = new LinkedHashSet<>(activeFilters);
			activeFilters = new ArrayList<>(dedup);
		}
		if (hud == null) {
			hud = new HudLayout();
		}
		hud.clamp();
		if (video == null) {
			video = new VideoLayout();
		}
		video.clamp();
		proxyUrl = clean(proxyUrl);
		ytDlpPath = clean(ytDlpPath);
		ffmpegPath = clean(ffmpegPath);
		cookiesFile = clean(cookiesFile);
		youtubePoToken = clean(youtubePoToken);
		localMusicDir = clean(localMusicDir);
		audioDevice = clean(audioDevice);
	}

	public List<String> proxyList() {
		if (proxyUrl.isEmpty()) {
			return List.of();
		}
		List<String> out = new ArrayList<>();
		for (String part : proxyUrl.split(",")) {
			String trimmed = part.trim();
			if (!trimmed.isEmpty()) {
				out.add(trimmed);
			}
		}
		return out;
	}

	public ThemePreset themePreset() {
		return ThemePreset.fromId(theme);
	}

	public EqSettings eq() {
		return new EqSettings(eqGains);
	}

	private static String clean(String value) {
		return value == null ? "" : value.trim();
	}

	private static double clampDouble(double val, double min, double max, double fallback) {
		if (!Double.isFinite(val)) {
			return fallback;
		}
		return Math.clamp(val, min, max);
	}
}

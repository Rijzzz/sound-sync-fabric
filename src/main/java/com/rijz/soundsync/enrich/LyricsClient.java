package com.rijz.soundsync.enrich;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.core.LrcParser;
import com.rijz.soundsync.core.LyricLine;
import com.rijz.soundsync.core.Lyrics;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TtlCache;
import com.rijz.soundsync.core.YouTubeUrlParser;
import com.rijz.soundsync.platform.ProxyHttpClient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public final class LyricsClient {
	private static final String API = "https://lrclib.net/api/search";

	private final ConfigStore configManager;
	private final ProxyHttpClient http;
	private final TtlCache<String, Lyrics> cache = new TtlCache<>(6 * 3600_000L, 200);

	public LyricsClient(ConfigStore configManager, ProxyHttpClient http) {
		this.configManager = configManager;
		this.http = http;
	}

	public Lyrics find(Track track) {
		if (track == null || !configManager.get().enableLyrics || configManager.get().offlineMode) {
			return null;
		}
		return findByQuery(track.title(), track.displayArtist(), track.durationSec());
	}

	public Lyrics findByQuery(String rawTitle, String rawArtist, long durationSec) {
		if (!configManager.get().enableLyrics || configManager.get().offlineMode) {
			return null;
		}
		YouTubeUrlParser.CleanQuery q = YouTubeUrlParser.cleanTitle(rawTitle, rawArtist);
		if (q.title().isBlank()) {
			return null;
		}
		String key = (q.title() + "|" + q.artist()).toLowerCase();
		Lyrics cached = cache.get(key);
		if (cached != null) {
			return cached;
		}
		try {
			JsonArray arr = null;
			if (!q.artist().isEmpty()) {
				arr = search("track_name=" + enc(q.title()) + "&artist_name=" + enc(q.artist()));
			}
			if (arr == null || arr.isEmpty()) {
				String combined = (q.artist() + " " + q.title()).trim();
				arr = search("q=" + enc(combined));
			}
			Lyrics best = pickBest(arr, durationSec, q.title(), q.artist());
			if (best != null) {
				cache.put(key, best);
			}
			return best;
		} catch (IOException | JsonParseException ex) {
			return null;
		}
	}

	private JsonArray search(String query) throws IOException {
		String body = http.getString(API + "?" + query, Map.of("User-Agent", "SoundSyncMC/1.0"), 8, 2 * 1024 * 1024L);
		JsonElement el = JsonParser.parseString(body);
		return el.isJsonArray() ? el.getAsJsonArray() : null;
	}

	static Lyrics pickBest(JsonArray arr, long durationSec, String fallbackTitle, String fallbackArtist) {
		if (arr == null || arr.isEmpty()) {
			return null;
		}
		JsonObject best = null;
		long bestDiff = Long.MAX_VALUE;
		for (JsonElement el : arr) {
			if (!el.isJsonObject()) {
				continue;
			}
			JsonObject o = el.getAsJsonObject();
			if (o.has("instrumental") && o.get("instrumental").isJsonPrimitive()
					&& o.get("instrumental").getAsBoolean()) {
				continue;
			}
			String synced = str(o, "syncedLyrics");
			String plain = str(o, "plainLyrics");
			if ((synced == null || synced.isBlank()) && (plain == null || plain.isBlank())) {
				continue;
			}
			long dur = o.has("duration") && o.get("duration").isJsonPrimitive()
					? Math.round(o.get("duration").getAsDouble())
					: 0L;
			long diff = durationSec > 0 ? Math.abs(dur - durationSec) : 0L;
			// prefer synced lyrics when durations are close
			if (synced != null && !synced.isBlank()) {
				diff = Math.max(0L, diff - 3L);
			}
			if (best == null || diff < bestDiff) {
				best = o;
				bestDiff = diff;
			}
		}
		if (best == null) {
			return null;
		}
		String synced = str(best, "syncedLyrics");
		String plain = str(best, "plainLyrics");
		List<LyricLine> lines = LrcParser.parse(synced);
		String title = first(str(best, "trackName"), fallbackTitle);
		String artist = first(str(best, "artistName"), fallbackArtist);
		return new Lyrics(title, artist, plain == null ? "" : plain.trim(), lines, "LRCLIB");
	}

	private static String enc(String val) {
		return URLEncoder.encode(val, StandardCharsets.UTF_8);
	}

	private static String str(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
	}

	private static String first(String a, String b) {
		return a != null && !a.isBlank() ? a : (b == null ? "" : b);
	}
}

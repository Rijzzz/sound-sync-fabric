package com.rijz.soundsync.source;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.core.TtlCache;
import com.rijz.soundsync.platform.ProxyHttpClient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class SearchSuggestClient {
	private final ConfigStore configManager;
	private final ProxyHttpClient http;
	private final TtlCache<String, List<String>> cache = new TtlCache<>(10 * 60_000L, 500);

	public SearchSuggestClient(ConfigStore configManager, ProxyHttpClient http) {
		this.configManager = configManager;
		this.http = http;
	}

	public List<String> suggest(String query) {
		if (!configManager.get().enableAutocomplete || configManager.get().offlineMode) {
			return List.of();
		}
		if (query == null) {
			return List.of();
		}
		String trimmed = query.trim();
		if (trimmed.length() < 2 || trimmed.length() > 100 || trimmed.startsWith("http://")
				|| trimmed.startsWith("https://")) {
			return List.of();
		}
		String key = trimmed.toLowerCase();
		List<String> cached = cache.get(key);
		if (cached != null) {
			return cached;
		}
		try {
			String url = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q="
					+ URLEncoder.encode(trimmed, StandardCharsets.UTF_8);
			String body = http.getString(url, Map.of(), 3, 256 * 1024L);
			JsonArray root = JsonParser.parseString(body).getAsJsonArray();
			if (root.size() < 2 || !root.get(1).isJsonArray()) {
				return List.of();
			}
			List<String> out = new ArrayList<>();
			for (JsonElement el : root.get(1).getAsJsonArray()) {
				if (el.isJsonPrimitive()) {
					out.add(el.getAsString());
					if (out.size() >= 8) {
						break;
					}
				}
			}
			cache.put(key, out);
			return out;
		} catch (IOException | JsonParseException | IllegalStateException ex) {
			return List.of();
		}
	}
}

package com.rijz.soundsync.enrich;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.core.SponsorSegment;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class SponsorBlockClient {
	private static final String API = "https://sponsor.ajay.app/api/skipSegments";
	private static final List<String> CATEGORIES = List.of("sponsor", "music_offtopic", "selfpromo", "intro", "outro");

	private final ConfigStore configManager;
	private final ProxyHttpClient http;
	private final TtlCache<String, List<SponsorSegment>> cache = new TtlCache<>(6 * 3600_000L, 400);

	public SponsorBlockClient(ConfigStore configManager, ProxyHttpClient http) {
		this.configManager = configManager;
		this.http = http;
	}

	public List<SponsorSegment> fetch(Track track) {
		if (track == null || track.source() != TrackSource.YOUTUBE || !YouTubeUrlParser.isVideoId(track.id())) {
			return List.of();
		}
		if (!configManager.get().enableSponsorBlock || configManager.get().offlineMode) {
			return List.of();
		}
		String key = track.id();
		List<SponsorSegment> cached = cache.get(key);
		if (cached != null) {
			return cached;
		}
		try {
			StringBuilder jsonCats = new StringBuilder("[");
			for (int i = 0; i < CATEGORIES.size(); i++) {
				if (i > 0) {
					jsonCats.append(',');
				}
				jsonCats.append('"').append(CATEGORIES.get(i)).append('"');
			}
			jsonCats.append(']');
			String url = API + "?videoID=" + URLEncoder.encode(track.id(), StandardCharsets.UTF_8) + "&categories="
					+ URLEncoder.encode(jsonCats.toString(), StandardCharsets.UTF_8);
			String body = http.getString(url, Map.of(), 6, 512 * 1024L);
			List<SponsorSegment> out = parseResponse(body);
			cache.put(key, out);
			return out;
		} catch (IOException | JsonParseException ex) {
			return List.of();
		}
	}

	static List<SponsorSegment> parseResponse(String json) {
		JsonElement root = JsonParser.parseString(json);
		if (!root.isJsonArray()) {
			return List.of();
		}
		List<SponsorSegment> out = new ArrayList<>();
		for (JsonElement el : root.getAsJsonArray()) {
			if (!el.isJsonObject()) {
				continue;
			}
			JsonObject o = el.getAsJsonObject();
			if (!o.has("segment") || !o.get("segment").isJsonArray()) {
				continue;
			}
			JsonArray seg = o.getAsJsonArray("segment");
			if (seg.size() < 2) {
				continue;
			}
			double start = seg.get(0).getAsDouble();
			double end = seg.get(1).getAsDouble();
			if (end <= start) {
				continue;
			}
			String cat = o.has("category") ? o.get("category").getAsString() : "sponsor";
			String uuid = o.has("UUID") ? o.get("UUID").getAsString() : "";
			out.add(new SponsorSegment(start, end, cat, uuid));
		}
		out.sort(Comparator.comparingDouble(SponsorSegment::startSec));
		return out;
	}
}

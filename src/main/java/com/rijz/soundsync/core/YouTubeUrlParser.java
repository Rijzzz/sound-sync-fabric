package com.rijz.soundsync.core;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class YouTubeUrlParser {
	private static final Set<String> HOSTS = Set.of("youtube.com", "www.youtube.com", "m.youtube.com",
			"music.youtube.com", "youtu.be", "www.youtu.be", "youtube-nocookie.com", "www.youtube-nocookie.com");
	private static final Pattern VIDEO_ID = Pattern.compile("^[\\w-]{11}$");
	private static final Pattern LIST_ID = Pattern.compile("^[\\w-]+$");
	private static final Pattern PATH_VIDEO = Pattern.compile("^/(?:shorts|live|embed|v)/([\\w-]{11})");

	private static final Pattern BRACKETS = Pattern.compile("\\[[^\\]]*]|\\([^)]*\\)|\\u3010[^\\u3011]*\\u3011");
	private static final Pattern NOISE = Pattern.compile(
			"\\b(official|music|lyric|lyrics|audio|video|visualizer|hd|4k|mv|remastered)\\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern FEAT = Pattern.compile("\\s(ft|feat)\\.?\\s.*$", Pattern.CASE_INSENSITIVE);
	private static final Pattern ARTIST_DASH = Pattern.compile("^(.+?)\\s+[-\u2013\u2014]\\s+(.+)$");
	private static final Pattern TOPIC_SUFFIX = Pattern.compile("\\s*-\\s*Topic$", Pattern.CASE_INSENSITIVE);

	private YouTubeUrlParser() {
	}

	public static Parsed parse(String input) {
		if (input == null || input.isBlank()) {
			return null;
		}
		URI uri;
		try {
			uri = new URI(input.trim());
		} catch (URISyntaxException ex) {
			return null;
		}
		String host = uri.getHost();
		if (host == null || !HOSTS.contains(host.toLowerCase(Locale.ROOT))) {
			return null;
		}
		Map<String, String> query = parseQuery(uri.getRawQuery());
		String list = query.get("list");
		String videoId = query.get("v");
		String path = uri.getPath() == null ? "" : uri.getPath();
		if (host.toLowerCase(Locale.ROOT).endsWith("youtu.be") && path.length() > 1) {
			videoId = path.substring(1).split("/")[0];
		}
		Matcher pm = PATH_VIDEO.matcher(path);
		if (pm.find()) {
			videoId = pm.group(1);
		}
		boolean hasVideo = videoId != null && VIDEO_ID.matcher(videoId).matches();
		boolean isMix = list != null && list.startsWith("RD");
		// skip endless auto mixes when a single video is given
		if (list != null && LIST_ID.matcher(list).matches() && !(isMix && hasVideo)) {
			return new Parsed(Type.PLAYLIST, list);
		}
		if (hasVideo) {
			return new Parsed(Type.VIDEO, videoId);
		}
		return null;
	}

	public static boolean isVideoId(String id) {
		return id != null && VIDEO_ID.matcher(id).matches();
	}

	public static String watchUrl(String videoId) {
		return "https://www.youtube.com/watch?v=" + videoId;
	}

	public static String playlistUrl(String listId) {
		return "https://www.youtube.com/playlist?list=" + listId;
	}

	public static String thumbnailUrl(String videoId) {
		return "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg";
	}

	public static CleanQuery cleanTitle(String rawTitle, String rawArtist) {
		String safeTitle = rawTitle == null ? "" : rawTitle;
		String val = BRACKETS.matcher(safeTitle).replaceAll(" ");
		val = NOISE.matcher(val).replaceAll(" ");
		val = FEAT.matcher(val).replaceAll(" ");
		val = val.replaceAll("\\s+", " ").trim();

		String artist = rawArtist == null ? "" : rawArtist;
		artist = TOPIC_SUFFIX.matcher(artist).replaceAll("");
		if (artist.endsWith("VEVO")) {
			artist = artist.substring(0, artist.length() - 4);
		}
		artist = artist.trim();

		Matcher dm = ARTIST_DASH.matcher(val);
		if (dm.matches()) {
			artist = dm.group(1).trim();
			val = dm.group(2).trim();
		}
		return new CleanQuery(val.isEmpty() ? safeTitle.trim() : val, artist);
	}

	private static Map<String, String> parseQuery(String raw) {
		Map<String, String> out = new HashMap<>();
		if (raw == null || raw.isEmpty()) {
			return out;
		}
		for (String pair : raw.split("&")) {
			int eq = pair.indexOf('=');
			if (eq <= 0) {
				continue;
			}
			String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
			String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
			out.put(k, v);
		}
		return out;
	}

	public enum Type {
		VIDEO, PLAYLIST
	}

	public record Parsed(Type type, String id) {
	}

	public record CleanQuery(String title, String artist) {
	}
}

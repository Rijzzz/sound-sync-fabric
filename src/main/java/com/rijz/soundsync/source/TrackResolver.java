package com.rijz.soundsync.source;

import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
import com.rijz.soundsync.core.TtlCache;
import com.rijz.soundsync.core.UrlSafety;
import com.rijz.soundsync.core.YouTubeUrlParser;
import com.rijz.soundsync.platform.ProxyHttpClient;
import com.rijz.soundsync.platform.YtDlpRunner;
import com.rijz.soundsync.video.VideoFormat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TrackResolver {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync-source");
	private static final String AUDIO_FORMAT = "bestaudio[acodec=opus]/bestaudio/best";
	private static final String HLS_AUDIO_FORMAT = "bestaudio[protocol*=m3u8]/bestaudio/best";
	private static final int BLOCKED_AFTER_FAILURES = 3;
	private static final long BLOCKED_PAUSE_MS = 10L * 60_000L;
	private static final Set<String> DIRECT_EXTS = Set.of(".mp3", ".flac", ".ogg", ".opus", ".wav", ".m4a", ".aac",
			".m3u8");
	private static final Pattern SPOTIFY_URL = Pattern
			.compile("https?://open\\.spotify\\.com/(?:intl-[a-z-]+/)?(track|album|playlist|artist)/([A-Za-z0-9]+)");
	private static final Pattern NEXT_DATA_JSON = Pattern.compile("<script id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>",
			Pattern.DOTALL);

	private final ConfigStore config;
	private final YtDlpRunner ytDlp;
	private final ProxyHttpClient http;
	private final TtlCache<String, JsonObject> infoCache = new TtlCache<>(3600_000L, 400);
	private final TtlCache<String, JsonObject> videoInfoCache = new TtlCache<>(3600_000L, 120);
	private final TtlCache<String, List<Track>> searchCache = new TtlCache<>(20 * 60_000L, 300);

	private int ytStreamFailures;
	private long skipYouTubeUntil;

	public TrackResolver(ConfigStore config, YtDlpRunner ytDlp, ProxyHttpClient http) {
		this.config = config;
		this.ytDlp = ytDlp;
		this.http = http;
	}

	public ResolveResult resolve(String rawInput, boolean highPriority) throws IOException {
		if (rawInput == null || rawInput.isBlank()) {
			throw new IOException("no_results");
		}
		String input = rawInput.trim();

		Path maybeLocal = tryLocalPath(input);
		if (maybeLocal != null) {
			List<Track> local = LocalFiles.load(maybeLocal);
			if (local.isEmpty()) {
				throw new IOException("no_results");
			}
			return new ResolveResult(local, local.size() > 1 ? maybeLocal.getFileName().toString() : null);
		}

		Matcher sp = SPOTIFY_URL.matcher(input);
		if (sp.find()) {
			List<Track> tracks = resolveSpotify(sp.group(1), sp.group(2), input);
			if (tracks.isEmpty()) {
				throw new IOException("no_results");
			}
			return new ResolveResult(tracks, tracks.size() > 1 ? "Spotify" : null);
		}

		boolean isUrl = input.startsWith("http://") || input.startsWith("https://");
		if (isUrl) {
			if (UrlSafety.safeRemoteUrl(input) == null) {
				throw new IOException("blocked_private_url");
			}
			YouTubeUrlParser.Parsed yt = YouTubeUrlParser.parse(input);
			if (yt != null) {
				return resolveYouTube(yt, highPriority);
			}
			if (isDirectAudioUrl(input)) {
				String name = extractFileName(input);
				TrackSource src = input.toLowerCase(Locale.ROOT).endsWith(".m3u8")
						? TrackSource.RADIO
						: TrackSource.DIRECT;
				return new ResolveResult(List.of(new Track(input, name, "", "", input, src, 0L,
						src == TrackSource.RADIO, null, false, null, null)), null);
			}
			return resolveGenericUrl(input, highPriority);
		}

		List<Track> found = search(input, 1, TrackSource.YOUTUBE, highPriority);
		if (found.isEmpty()) {
			throw new IOException("no_results");
		}
		return new ResolveResult(found, null);
	}

	public List<Track> search(String query, int limit, TrackSource preferred, boolean highPriority) throws IOException {
		String key = preferred.id() + "|" + limit + "|" + query.trim().toLowerCase(Locale.ROOT);
		List<Track> cached = searchCache.get(key);
		if (cached != null) {
			return cached;
		}
		int capped = Math.clamp(limit, 1, 15);
		List<Track> out;
		if (preferred == TrackSource.SOUNDCLOUD) {
			out = searchSoundCloud(query, capped, highPriority);
		} else {
			if (config.get().youtubeFallback && System.currentTimeMillis() < skipYouTubeUntil) {
				out = searchSoundCloud(query, capped, highPriority);
			} else {
				try {
					out = searchYouTube(query, capped, highPriority);
				} catch (IOException ex) {
					if (!config.get().youtubeFallback) {
						throw ex;
					}
					LOGGER.warn("YouTube search failed, trying SoundCloud fallback: {}", ex.getMessage());
					List<Track> sc = searchSoundCloud(query, capped, highPriority);
					if (sc.isEmpty()) {
						throw ex;
					}
					List<Track> wrapped = new ArrayList<>(sc.size());
					for (Track t : sc) {
						wrapped.add(t.withFallbackFrom(TrackSource.YOUTUBE));
					}
					out = wrapped;
				}
			}
		}
		if (!out.isEmpty()) {
			searchCache.put(key, out);
		}
		return out;
	}

	public JsonObject streamInfo(Track track, boolean highPriority) throws IOException {
		if (track.isLocal()) {
			return null;
		}
		if (track.source() == TrackSource.SPOTIFY) {
			String q = (track.title() + " " + track.displayArtist()).trim();
			List<Track> matches = search(q, 1, TrackSource.YOUTUBE, highPriority);
			if (matches.isEmpty()) {
				throw new IOException("no_results");
			}
			return streamInfo(matches.get(0), highPriority);
		}

		String cacheKey = track.uniqueKey();
		JsonObject cached = infoCache.get(cacheKey);
		if (cached != null && cached.has("url")) {
			return cached;
		}

		if (track.source() == TrackSource.YOUTUBE && config.get().youtubeFallback
				&& System.currentTimeMillis() < skipYouTubeUntil) {
			return fallbackStreamInfo(track, highPriority);
		}

		try {
			JsonObject info = ytDlp.runJson(track.url(), List.of("--no-playlist", "-f", AUDIO_FORMAT), highPriority);
			if (info == null || !info.has("url")) {
				throw new IOException("no_stream_url");
			}
			infoCache.put(cacheKey, info, streamTtlMs(info.get("url").getAsString()));
			if (track.source() == TrackSource.YOUTUBE) {
				ytStreamFailures = 0;
			}
			return info;
		} catch (IOException ex) {
			if (track.source() == TrackSource.YOUTUBE && config.get().youtubeFallback) {
				if (System.currentTimeMillis() >= skipYouTubeUntil && ++ytStreamFailures >= BLOCKED_AFTER_FAILURES) {
					ytStreamFailures = 0;
					skipYouTubeUntil = System.currentTimeMillis() + BLOCKED_PAUSE_MS;
					LOGGER.warn("YouTube refused {} streams in a row, pausing YT for 10 min", BLOCKED_AFTER_FAILURES);
				}
				return fallbackStreamInfo(track, highPriority);
			}
			throw ex;
		}
	}

	public void prefetch(Track track) {
		if (track == null || track.isLocal() || track.live() || config.get().offlineMode) {
			return;
		}
		Thread.ofVirtual().name("sound-sync-prefetch").start(() -> {
			try {
				streamInfo(track, false);
			} catch (Exception ignored) {
			}
		});
	}

	public List<Track> relatedFor(Track track) {
		if (track == null || track.source() != TrackSource.YOUTUBE || !YouTubeUrlParser.isVideoId(track.id())) {
			return List.of();
		}
		try {
			String mixUrl = YouTubeUrlParser.watchUrl(track.id()) + "&list=RD" + track.id();
			JsonObject res = ytDlp.runJson(mixUrl, List.of("--flat-playlist", "--playlist-end", "15"), false);
			List<Track> out = new ArrayList<>();
			for (JsonElement el : entriesOf(res)) {
				if (!el.isJsonObject()) {
					continue;
				}
				JsonObject o = el.getAsJsonObject();
				String id = getStr(o, "id");
				if (!YouTubeUrlParser.isVideoId(id) || id.equals(track.id())) {
					continue;
				}
				long dur = getLong(o, "duration");
				if (dur > 0 && (dur < 60 || dur > 900)) {
					continue;
				}
				out.add(toYouTubeTrack(o));
			}
			return out;
		} catch (Exception ex) {
			return List.of();
		}
	}

	public void evictStream(Track track) {
		if (track != null) {
			infoCache.remove(track.uniqueKey());
		}
	}

	public JsonObject streamInfoHls(Track track, boolean highPriority) throws IOException {
		if (track == null || track.source() != TrackSource.YOUTUBE) {
			throw new IOException("no_stream_url");
		}
		JsonObject info = ytDlp.runJson(track.url(), List.of("--no-playlist", "-f", HLS_AUDIO_FORMAT), highPriority);
		if (info == null || !info.has("url")) {
			throw new IOException("no_stream_url");
		}
		infoCache.put(track.uniqueKey(), info, streamTtlMs(info.get("url").getAsString()));
		ytStreamFailures = 0;
		return info;
	}

	public JsonObject fallbackForYouTube(Track track, boolean highPriority) throws IOException {
		if (track == null || track.source() != TrackSource.YOUTUBE || !config.get().youtubeFallback) {
			throw new IOException("no_stream_url");
		}
		if (System.currentTimeMillis() >= skipYouTubeUntil && ++ytStreamFailures >= BLOCKED_AFTER_FAILURES) {
			ytStreamFailures = 0;
			skipYouTubeUntil = System.currentTimeMillis() + BLOCKED_PAUSE_MS;
			LOGGER.warn("YouTube refused {} streams in a row, pausing YT for 10 min", BLOCKED_AFTER_FAILURES);
		}
		return fallbackStreamInfo(track, highPriority);
	}

	public JsonObject videoFullInfo(Track track, boolean highPriority) throws IOException {
		if (track == null || track.isLocal() || track.source() == TrackSource.SOUNDCLOUD
				|| track.source() == TrackSource.RADIO || track.source() == TrackSource.DIRECT) {
			return null;
		}
		if (track.source() == TrackSource.SPOTIFY) {
			String q = (track.title() + " " + track.displayArtist()).trim();
			List<Track> matches = search(q, 1, TrackSource.YOUTUBE, highPriority);
			if (matches.isEmpty()) {
				return null;
			}
			return videoFullInfo(matches.get(0), highPriority);
		}
		String key = track.uniqueKey();
		JsonObject cached = videoInfoCache.get(key);
		if (cached != null) {
			return cached;
		}
		JsonObject info = ytDlp.runJson(track.url(), List.of("--no-playlist", "--no-check-formats"), highPriority);
		if (info != null) {
			List<VideoFormat> formats = VideoFormat.parseFormats(info);
			if (!formats.isEmpty()) {
				videoInfoCache.put(key, info, 3600_000L);
				return info;
			}
		}
		return null;
	}

	private JsonObject fallbackStreamInfo(Track ytTrack, boolean highPriority) throws IOException {
		String q = (ytTrack.title() + " " + ytTrack.displayArtist()).trim();
		List<Track> sc = searchSoundCloud(q, 1, highPriority);
		if (sc.isEmpty()) {
			throw new IOException("no_stream_url");
		}
		JsonObject info = ytDlp.runJson(sc.get(0).url(), List.of("--no-playlist", "-f", AUDIO_FORMAT), highPriority);
		if (info == null || !info.has("url")) {
			throw new IOException("no_stream_url");
		}
		info.addProperty("soundsync_fallback", "youtube");
		return info;
	}

	private ResolveResult resolveYouTube(YouTubeUrlParser.Parsed parsed, boolean highPriority) throws IOException {
		if (parsed.type() == YouTubeUrlParser.Type.PLAYLIST) {
			int max = config.get().maxPlaylistSize;
			JsonObject obj = ytDlp.runJson(YouTubeUrlParser.playlistUrl(parsed.id()),
					List.of("--flat-playlist", "--playlist-end", String.valueOf(max)), highPriority);
			List<Track> list = new ArrayList<>();
			for (JsonElement el : entriesOf(obj)) {
				if (!el.isJsonObject()) {
					continue;
				}
				JsonObject o = el.getAsJsonObject();
				String id = getStr(o, "id");
				String title = getStr(o, "title");
				if (!YouTubeUrlParser.isVideoId(id) || "[Private video]".equals(title)
						|| "[Deleted video]".equals(title)) {
					continue;
				}
				list.add(toYouTubeTrack(o));
			}
			if (list.isEmpty()) {
				throw new IOException("no_results");
			}
			return new ResolveResult(list, getStr(obj, "title"));
		}

		JsonObject info = ytDlp.runJson(YouTubeUrlParser.watchUrl(parsed.id()),
				List.of("--no-playlist", "-f", AUDIO_FORMAT), highPriority);
		Track track = toYouTubeTrack(info);
		if (info.has("url")) {
			infoCache.put(track.uniqueKey(), info, streamTtlMs(info.get("url").getAsString()));
		}
		return new ResolveResult(List.of(track), null);
	}

	private List<Track> searchYouTube(String query, int limit, boolean highPriority) throws IOException {
		List<String> args = limit == 1 ? List.of("-f", AUDIO_FORMAT) : List.of("--flat-playlist");
		JsonObject res = ytDlp.runJson("ytsearch" + limit + ":" + query, args, highPriority);
		List<Track> out = new ArrayList<>();
		for (JsonElement el : entriesOf(res)) {
			if (!el.isJsonObject()) {
				continue;
			}
			JsonObject o = el.getAsJsonObject();
			if (!YouTubeUrlParser.isVideoId(getStr(o, "id"))) {
				continue;
			}
			Track track = toYouTubeTrack(o);
			if (limit == 1 && o.has("url")) {
				infoCache.put(track.uniqueKey(), o, streamTtlMs(o.get("url").getAsString()));
			}
			out.add(track);
		}
		return out;
	}

	private List<Track> searchSoundCloud(String query, int limit, boolean highPriority) throws IOException {
		JsonObject res = ytDlp.runJson("scsearch" + limit + ":" + query, List.of("--flat-playlist"), highPriority);
		List<Track> out = new ArrayList<>();
		for (JsonElement el : entriesOf(res)) {
			if (!el.isJsonObject()) {
				continue;
			}
			JsonObject o = el.getAsJsonObject();
			String url = firstNonBlank(getStr(o, "webpage_url"), getStr(o, "url"));
			if (url == null) {
				continue;
			}
			out.add(toGenericTrack(o, TrackSource.SOUNDCLOUD));
		}
		return out;
	}

	private ResolveResult resolveGenericUrl(String url, boolean highPriority) throws IOException {
		int max = config.get().maxPlaylistSize;
		JsonObject res = ytDlp.runJson(url,
				List.of("--flat-playlist", "--playlist-end", String.valueOf(max), "-f", "bestaudio/best"),
				highPriority);
		if (res.has("entries") && res.get("entries").isJsonArray()) {
			List<Track> out = new ArrayList<>();
			for (JsonElement el : entriesOf(res)) {
				if (el.isJsonObject()) {
					out.add(toGenericTrack(el.getAsJsonObject(), detectSource(url)));
				}
			}
			if (out.isEmpty()) {
				throw new IOException("no_results");
			}
			return new ResolveResult(out, getStr(res, "title"));
		}
		Track t = toGenericTrack(res, detectSource(url));
		if (res.has("url")) {
			infoCache.put(t.uniqueKey(), res, 3600_000L);
		}
		return new ResolveResult(List.of(t), null);
	}

	private List<Track> resolveSpotify(String type, String id, String originalUrl) throws IOException {
		// no API key needed for public embeds
		String embedUrl = "https://open.spotify.com/embed/" + type + "/" + id;
		String html = http.getString(embedUrl, Map.of("Accept", "text/html"), 15, 4 * 1024 * 1024L);
		Matcher m = NEXT_DATA_JSON.matcher(html);
		if (!m.find()) {
			throw new IOException("unsupported");
		}
		JsonObject root = JsonParser.parseString(m.group(1)).getAsJsonObject();
		JsonObject entity = root.getAsJsonObject("props").getAsJsonObject("pageProps").getAsJsonObject("state")
				.getAsJsonObject("data").getAsJsonObject("entity");
		List<Track> out = new ArrayList<>();
		if ("track".equals(type)) {
			String name = getStr(entity, "name");
			String artist = joinArtists(entity);
			String thumb = extractSpotifyCover(entity);
			long dur = getLong(entity, "duration") / 1000L;
			out.add(new Track(id, name, artist, "", originalUrl, TrackSource.SPOTIFY, dur, false, thumb, false, null,
					null));
		} else if (entity.has("trackList") && entity.get("trackList").isJsonArray()) {
			int max = config.get().maxPlaylistSize;
			String cover = extractSpotifyCover(entity);
			for (JsonElement el : entity.getAsJsonArray("trackList")) {
				if (out.size() >= max || !el.isJsonObject()) {
					break;
				}
				JsonObject t = el.getAsJsonObject();
				String uri = getStr(t, "uri");
				String tid = uri != null ? uri.substring(uri.lastIndexOf(':') + 1) : String.valueOf(out.size());
				String title = getStr(t, "title");
				String sub = getStr(t, "subtitle");
				long dur = getLong(t, "duration") / 1000L;
				out.add(new Track(tid, title, sub == null ? "" : sub, "", "https://open.spotify.com/track/" + tid,
						TrackSource.SPOTIFY, dur, false, cover, false, null, null));
			}
		}
		return out;
	}

	private static String joinArtists(JsonObject entity) {
		if (!entity.has("artists") || !entity.get("artists").isJsonArray()) {
			return "";
		}
		List<String> names = new ArrayList<>();
		for (JsonElement el : entity.getAsJsonArray("artists")) {
			if (el.isJsonObject()) {
				String n = getStr(el.getAsJsonObject(), "name");
				if (n != null && !n.isBlank()) {
					names.add(n);
				}
			}
		}
		return String.join(", ", names);
	}

	private static String extractSpotifyCover(JsonObject entity) {
		if (!entity.has("visualIdentity")) {
			return null;
		}
		JsonObject vi = entity.getAsJsonObject("visualIdentity");
		if (vi.has("image") && vi.get("image").isJsonArray() && !vi.getAsJsonArray("image").isEmpty()) {
			return getStr(vi.getAsJsonArray("image").get(0).getAsJsonObject(), "url");
		}
		return null;
	}

	private static Track toYouTubeTrack(JsonObject o) {
		String id = getStr(o, "id");
		boolean live = getBool(o, "is_live") || "is_live".equals(getStr(o, "live_status"));
		String title = firstNonBlank(getStr(o, "title"), getStr(o, "fulltitle"), id);
		String url = YouTubeUrlParser.isVideoId(id)
				? YouTubeUrlParser.watchUrl(id)
				: firstNonBlank(getStr(o, "webpage_url"), getStr(o, "url"));
		String thumb = YouTubeUrlParser.isVideoId(id) ? YouTubeUrlParser.thumbnailUrl(id) : getStr(o, "thumbnail");
		String uploader = firstNonBlank(getStr(o, "uploader"), getStr(o, "channel"), "");
		String uploaderUrl = firstNonBlank(getStr(o, "uploader_url"), getStr(o, "channel_url"), "");
		return new Track(id, title, uploader, uploaderUrl, url, TrackSource.YOUTUBE, live ? 0L : getLong(o, "duration"),
				live, thumb, getLong(o, "age_limit") >= 18L, null, null);
	}

	private static Track toGenericTrack(JsonObject o, TrackSource src) {
		String url = firstNonBlank(getStr(o, "webpage_url"), getStr(o, "url"), "");
		String id = firstNonBlank(getStr(o, "id"), url);
		boolean live = getBool(o, "is_live");
		String title = firstNonBlank(getStr(o, "title"), id);
		String thumb = getStr(o, "thumbnail");
		String uploader = firstNonBlank(getStr(o, "uploader"), getStr(o, "channel"), "");
		return new Track(id, title, uploader, "", url, src, live ? 0L : getLong(o, "duration"), live, thumb,
				getLong(o, "age_limit") >= 18L, null, null);
	}

	private static TrackSource detectSource(String url) {
		String low = url.toLowerCase(Locale.ROOT);
		if (low.contains("soundcloud.com")) {
			return TrackSource.SOUNDCLOUD;
		}
		if (low.contains("youtube.com") || low.contains("youtu.be")) {
			return TrackSource.YOUTUBE;
		}
		return TrackSource.GENERIC;
	}

	private static boolean isDirectAudioUrl(String raw) {
		try {
			String p = new URI(raw).getPath();
			if (p == null) {
				return false;
			}
			String low = p.toLowerCase(Locale.ROOT);
			for (String ext : DIRECT_EXTS) {
				if (low.endsWith(ext)) {
					return true;
				}
			}
		} catch (URISyntaxException ignored) {
		}
		return false;
	}

	private static Path tryLocalPath(String input) {
		if (input.startsWith("http://") || input.startsWith("https://")) {
			return null;
		}
		try {
			Path p = Path.of(input);
			return Files.exists(p) ? p : null;
		} catch (InvalidPathException ex) {
			return null;
		}
	}

	private static String extractFileName(String url) {
		try {
			String p = new URI(url).getPath();
			if (p != null && !p.isEmpty()) {
				int slash = p.lastIndexOf('/');
				return slash >= 0 ? p.substring(slash + 1) : p;
			}
		} catch (URISyntaxException ignored) {
		}
		return url;
	}

	private static long streamTtlMs(String url) {
		try {
			String q = new URI(url).getRawQuery();
			if (q != null) {
				for (String part : q.split("&")) {
					if (part.startsWith("expire=")) {
						long expSec = Long.parseLong(part.substring(7));
						long ttl = expSec * 1000L - System.currentTimeMillis() - 30 * 60_000L;
						return Math.clamp(ttl, 60_000L, 4 * 3600_000L);
					}
				}
			}
		} catch (URISyntaxException | NumberFormatException ignored) {
		}
		return 3600_000L;
	}

	private static List<JsonElement> entriesOf(JsonObject obj) {
		if (obj == null) {
			return List.of();
		}
		if (obj.has("entries") && obj.get("entries").isJsonArray()) {
			JsonArray arr = obj.getAsJsonArray("entries");
			List<JsonElement> out = new ArrayList<>(arr.size());
			arr.forEach(out::add);
			return out;
		}
		return List.of(obj);
	}

	private static String getStr(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
	}

	private static long getLong(JsonObject o, String key) {
		try {
			return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsLong() : 0L;
		} catch (NumberFormatException | ClassCastException | IllegalStateException ex) {
			return 0L;
		}
	}

	private static boolean getBool(JsonObject o, String key) {
		try {
			return o.has(key) && o.get(key).isJsonPrimitive() && o.get(key).getAsBoolean();
		} catch (ClassCastException | IllegalStateException ex) {
			return false;
		}
	}

	private static String firstNonBlank(String... values) {
		for (String v : values) {
			if (v != null && !v.isBlank()) {
				return v;
			}
		}
		return null;
	}

	public record ResolveResult(List<Track> tracks, String playlistTitle) {
	}
}

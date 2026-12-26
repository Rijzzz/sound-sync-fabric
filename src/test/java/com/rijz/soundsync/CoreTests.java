package com.rijz.soundsync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rijz.soundsync.core.EqSettings;
import com.rijz.soundsync.core.ErrorClassifier;
import com.rijz.soundsync.core.FilterSpec;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.JsonStore;
import com.rijz.soundsync.core.LrcParser;
import com.rijz.soundsync.core.LyricLine;
import com.rijz.soundsync.core.TtlCache;
import com.rijz.soundsync.core.UrlSafety;
import com.rijz.soundsync.core.YouTubeUrlParser;
import com.rijz.soundsync.core.ZipExtractor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

class CoreTests {
	@Test
	void formatAndParseTime() {
		assertEquals("0:00", Formatters.formatDuration(-5));
		assertEquals("1:05", Formatters.formatDuration(65));
		assertEquals("1:01:01", Formatters.formatDuration(3661));
		assertEquals(90L, Formatters.parseTime("1:30"));
		assertEquals(3723L, Formatters.parseTime("1:02:03"));
		assertEquals(42L, Formatters.parseTime("42"));
		assertNull(Formatters.parseTime("1:60"));
		assertNull(Formatters.parseTime("abc"));
		assertEquals("32", Formatters.formatBandFreq(32));
		assertEquals("1k", Formatters.formatBandFreq(1000));
		assertEquals("16k", Formatters.formatBandFreq(16000));
	}

	@Test
	void youtubeUrlParsingAndCleanTitle() {
		String id = "dQw4w9WgXcQ";
		assertEquals(YouTubeUrlParser.Type.VIDEO, YouTubeUrlParser.parse("https://youtu.be/" + id).type());
		assertEquals(id, YouTubeUrlParser.parse("https://www.youtube.com/shorts/" + id).id());
		assertEquals(YouTubeUrlParser.Type.VIDEO,
				YouTubeUrlParser.parse("https://www.youtube.com/watch?v=" + id + "&list=RD" + id).type());
		assertEquals(YouTubeUrlParser.Type.PLAYLIST,
				YouTubeUrlParser.parse("https://www.youtube.com/playlist?list=PL12345").type());
		assertNull(YouTubeUrlParser.parse("https://soundcloud.com/a/b"));

		YouTubeUrlParser.CleanQuery q = YouTubeUrlParser
				.cleanTitle("Rick Astley - Never Gonna Give You Up (Official Music Video)", "RickAstleyVEVO");
		assertEquals("Never Gonna Give You Up", q.title());
		assertEquals("Rick Astley", q.artist());
	}

	@Test
	void lrcParserSortsAndHandlesMultipleTimestamps() {
		List<LyricLine> lines = LrcParser.parse("[00:12.50]Line two\n[00:05.00][00:20.00]Chorus\nplain note");
		assertEquals(3, lines.size());
		assertEquals(5000L, lines.get(0).timeMs());
		assertEquals("Chorus", lines.get(0).text());
		assertEquals(12500L, lines.get(1).timeMs());
		assertEquals(20000L, lines.get(2).timeMs());
	}

	@Test
	void urlSafetyBlocksSsrfAndRedactsCredentials() {
		assertNull(UrlSafety.safeRemoteUrl("http://127.0.0.1:8080/x"));
		assertNull(UrlSafety.safeRemoteUrl("http://192.168.1.1/admin"));
		assertNull(UrlSafety.safeRemoteUrl("http://169.254.169.254/latest"));
		assertNull(UrlSafety.safeRemoteUrl("http://100.64.0.1/internal"));
		assertNull(UrlSafety.safeRemoteUrl("http://[fc00::1]/secret"));
		assertNull(UrlSafety.safeRemoteUrl("http://localhost/test"));
		assertNull(UrlSafety.safeRemoteUrl("file:///etc/passwd"));
		assertNotNull(UrlSafety.safeRemoteUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"));

		assertTrue(UrlSafety.isValidProxy("socks5h://user:secret@proxy.example:1080"));
		assertFalse(UrlSafety.isValidProxy("ftp://proxy.example:21"));
		assertEquals("socks5h://<redacted>@proxy.example:1080",
				UrlSafety.redactSecrets("socks5h://user:secret@proxy.example:1080"));
	}

	@Test
	void safeZipBlocksTraversal(@TempDir Path dir) throws IOException {
		byte[] evil = zipOf(Map.of("../escape.txt", "boom"));
		assertThrows(IOException.class, () -> ZipExtractor.extract(evil, dir));

		byte[] ok = zipOf(Map.of("bin/tool.txt", "hello"));
		assertEquals(1, ZipExtractor.extract(ok, dir));
		assertEquals("hello", Files.readString(dir.resolve("bin/tool.txt"), StandardCharsets.UTF_8));

		byte[] multi = zipOf(Map.of("pkg/bin/ffmpeg.exe", "ffbin", "pkg/bin/ffplay.exe", "skipme"));
		Path only = dir.resolve("only-ffmpeg.exe");
		ZipExtractor.extractSingleFile(multi, "ffmpeg.exe", only, 1024L);
		assertEquals("ffbin", Files.readString(only, StandardCharsets.UTF_8));
		assertThrows(IOException.class,
				() -> ZipExtractor.extractSingleFile(multi, "ffmpeg.exe", dir.resolve("too-big.exe"), 2L));
	}

	@Test
	void atomicStoreRoundTrips(@TempDir Path dir) {
		JsonStore store = new JsonStore(dir);
		store.write("sample", Map.of("name", "Sound Sync"));
		assertEquals("Sound Sync", store.read("sample", Map.class).get("name"));
		assertEquals(List.of("sample"), store.keys());
		assertThrows(IllegalArgumentException.class, () -> store.fileFor("../bad"));
		store.delete("sample");
		assertNull(store.read("sample", Map.class));
	}

	@Test
	void ttlCacheFiltersEqAndErrors() {
		TtlCache<String, String> cache = new TtlCache<>(500L, 2);
		cache.put("a", "1");
		cache.put("b", "2");
		cache.put("c", "3");
		assertNull(cache.get("a"));
		assertEquals("3", cache.get("c"));
		cache.remove("c");
		assertNull(cache.get("c"));

		assertEquals(15, FilterSpec.values().length);
		assertNotNull(FilterSpec.fromId("bassboost"));
		assertNull(FilterSpec.fromId("unknown"));
		assertTrue(new EqSettings().isFlat());
		assertFalse(EqSettings.preset("bass").isFlat());

		assertEquals("soundsync.error.offline", ErrorClassifier.classifyText("offline_mode"));
		assertEquals("soundsync.error.proxy", ErrorClassifier.classifyText("proxy_required"));
		assertEquals("soundsync.error.ffmpeg_missing", ErrorClassifier.classifyText("ffmpeg_missing"));
		assertEquals("soundsync.error.ytdlp_missing", ErrorClassifier.classifyText("ytdlp_missing"));
		assertEquals("soundsync.error.no_device", ErrorClassifier.classifyText("no_audio_device"));
		assertEquals("soundsync.error.blocked_url", ErrorClassifier.classifyText("blocked_private_url"));
		assertEquals("soundsync.error.youtube_bot_detection",
				ErrorClassifier.classifyText("Sign in to confirm you're not a bot"));
		assertEquals("soundsync.error.stream_failed", ErrorClassifier.classifyText("HTTP Error 403"));
	}

	private static byte[] zipOf(Map<String, String> entries) throws IOException {
		ByteArrayOutputStream bos = new ByteArrayOutputStream();
		try (ZipOutputStream zos = new ZipOutputStream(bos)) {
			for (Map.Entry<String, String> e : entries.entrySet()) {
				zos.putNextEntry(new ZipEntry(e.getKey()));
				zos.write(e.getValue().getBytes(StandardCharsets.UTF_8));
				zos.closeEntry();
			}
		}
		return bos.toByteArray();
	}
}

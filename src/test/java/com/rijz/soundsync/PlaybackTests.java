package com.rijz.soundsync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rijz.soundsync.audio.FilterChain;
import com.rijz.soundsync.audio.LoopbackRelay;
import com.rijz.soundsync.config.HudAnchor;
import com.rijz.soundsync.config.HudLayout;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.EqSettings;
import com.rijz.soundsync.core.RepeatMode;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
import com.rijz.soundsync.platform.ProxyHttpClient;
import com.rijz.soundsync.playback.LibraryStore;
import com.rijz.soundsync.playback.SessionStore;
import com.rijz.soundsync.playback.SleepTimer;
import com.rijz.soundsync.playback.TrackQueue;
import com.rijz.soundsync.source.PlaylistFiles;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

class PlaybackTests {
	private static Track track(int n) {
		return new Track("id" + n, "Song " + n, "Artist " + n, "", "https://www.youtube.com/watch?v=vid0000000" + n,
				TrackSource.YOUTUBE, 180L + n, false, null, false, null, null);
	}

	@Test
	void queueOperationsWork() {
		TrackQueue q = new TrackQueue();
		assertTrue(q.enqueue(List.of(track(1), track(2), track(3)), false, 10));
		assertEquals("Song 1", q.current().title());
		assertEquals(2, q.upcoming().size());
		assertTrue(q.move(1, 0));
		assertEquals("Song 3", q.upcoming().get(0).title());
		assertEquals("Song 3", q.advance(true).title());
		assertEquals("Song 1", q.stepPrevious().title());
		q.setRepeatMode(RepeatMode.TRACK);
		assertEquals("Song 1", q.advance(false).title());
		assertEquals(2, q.clearUpcoming());

		// playlist playback pattern puts first track active and remaining next with no
		// duplicate
		List<Track> playlist = List.of(track(4), track(5), track(6));
		q.playNow(playlist.get(0));
		q.enqueue(playlist.subList(1, playlist.size()), true, 10);
		assertEquals("Song 4", q.current().title());
		assertEquals(2, q.upcoming().size());
		assertEquals("Song 5", q.upcoming().get(0).title());
	}

	@Test
	void storesAndM3uRoundTrip(@TempDir Path dir) throws IOException {
		LibraryStore lib = new LibraryStore(dir);
		assertTrue(lib.toggleFavorite(track(1)));
		assertTrue(lib.isFavorite(track(1)));
		lib.recordHistory(track(2));
		assertEquals(1, lib.history().size());
		var pl = lib.createPlaylist("Mix", List.of(track(1), track(2)));
		assertEquals(1, lib.playlists().size());
		lib.addToPlaylist(pl.id(), track(3));
		assertEquals(3, lib.playlists().get(0).tracks().size());

		lib.addRadio("Chill", "https://example.com/chill.mp3");
		lib.addRadio("Synth", "https://example.com/synth.mp3");
		assertEquals(2, lib.radios().size());
		lib.removeRadio(0);
		assertEquals(1, lib.radios().size());
		assertEquals("Synth", lib.radios().get(0).title());

		String m3u = PlaylistFiles.toM3u(pl.name(), pl.tracks());
		Path file = dir.resolve("mix.m3u");
		Files.writeString(file, m3u, StandardCharsets.UTF_8);
		assertEquals(2, PlaylistFiles.parseM3u(file).size());

		LibraryStore reloaded = new LibraryStore(dir);
		assertEquals(3, reloaded.playlists().get(0).tracks().size());
		assertEquals(1, reloaded.radios().size());

		SessionStore ss = new SessionStore(dir);
		ss.save(track(1), List.of(track(2)), 42.0, RepeatMode.QUEUE, false);
		assertNotNull(ss.loadFresh());
		ss.clear();
		assertEquals(null, ss.loadFresh());
	}

	@Test
	void filterChainTrimInfoSleepAndContrast() {
		String chain = FilterChain.build(List.of("bassboost", "echo"), EqSettings.preset("bass"), 1.25, 1.0, true);
		assertTrue(chain.contains("bass=g=10"));
		assertTrue(chain.contains("equalizer="));
		assertTrue(chain.contains("atempo="));
		assertTrue(chain.contains("loudnorm="));

		JsonObject info = new JsonObject();
		info.addProperty("format_id", "251");
		info.addProperty("description", "huge");
		assertFalse(LoopbackRelay.trimInfo(info).has("description"));

		SleepTimer timer = new SleepTimer();
		timer.setEndOfTrack();
		assertTrue(timer.consumeEndOfTrack());
		assertFalse(timer.isActive());

		// verify primary text contrast exceeds WCAG AA on every theme surface
		assertTrue(
				ThemeTokens.contrastRatio(ThemeTokens.GRAPHITE.textPrimary(), ThemeTokens.GRAPHITE.surface()) >= 4.5);
		assertTrue(
				ThemeTokens.contrastRatio(ThemeTokens.OBSIDIAN.textPrimary(), ThemeTokens.OBSIDIAN.surface()) >= 4.5);
		assertTrue(ThemeTokens.contrastRatio(ThemeTokens.HIGH_CONTRAST.textPrimary(),
				ThemeTokens.HIGH_CONTRAST.surface()) >= 4.5);
		assertTrue(ThemeTokens.contrastRatio(ThemeTokens.VANILLA.textPrimary(), ThemeTokens.VANILLA.surface()) >= 4.5);
	}

	@Test
	void configLayoutAnchorAndResponse() {
		String oldJson = """
				{
				  "volume": 999,
				  "maxVolume": 150,
				  "speed": 9.0,
				  "pitch": -1.0,
				  "guiScale": 4.0,
				  "crossfadeSeconds": 99,
				  "pan": 0.5,
				  "language": "de_de",
				  "cookiesFromBrowser": "chrome",
				  "ytDlpExtractorArgs": "youtube:skip=dash",
				  "ytDlpConcurrency": 8,
				  "ytDlpTimeoutSec": 60,
				  "sponsorCategories": ["sponsor"],
				  "hud": { "scale": 5.0, "opacity": 0.0, "anchor": "top_right", "showLyrics": true }
				}
				""";
		Settings cfg = new Gson().fromJson(oldJson, Settings.class);
		cfg.sanitize();
		assertEquals(150, cfg.maxVolume);
		assertEquals(150, cfg.volume);
		assertEquals(2.0, cfg.speed);
		assertEquals(0.5, cfg.pitch);
		assertEquals(1.8, cfg.guiScale);
		assertEquals(10, cfg.crossfadeSeconds);
		assertEquals(2.0, cfg.hud.scale);
		assertEquals(0.2, cfg.hud.opacity);
		assertEquals(HudAnchor.TOP_RIGHT, cfg.hud.anchorEnum());

		HudAnchor cur = HudAnchor.TOP_LEFT;
		for (int i = 0; i < HudAnchor.values().length; i++) {
			cur = cur.next();
		}
		assertEquals(HudAnchor.TOP_LEFT, cur);

		HudLayout layout = new HudLayout();
		layout.anchor = HudAnchor.BOTTOM_RIGHT.id();
		assertEquals(800 - 200 - 8, layout.resolveX(800, 200));
		assertEquals(600 - 60 - 8, layout.resolveY(600, 60));

		assertTrue(new ProxyHttpClient.Response(200, new byte[0], Map.of()).ok());
		assertFalse(new ProxyHttpClient.Response(404, new byte[0], Map.of()).ok());
		assertFalse(new ProxyHttpClient.Response(500, new byte[0], Map.of()).ok());
		assertEquals(TrackSource.YOUTUBE, track(1).withFallbackFrom(TrackSource.YOUTUBE).fallbackFrom());
	}

	@Test
	void brigadierSeekAcceptsColons() {
		CommandDispatcher<Object> d = new CommandDispatcher<>();
		d.register(LiteralArgumentBuilder.literal("seek")
				.then(RequiredArgumentBuilder.argument("time", StringArgumentType.greedyString()).executes(ctx -> 1)));
		ParseResults<Object> r = d.parse("seek 1:30", new Object());
		assertTrue(r.getExceptions().isEmpty());
		assertEquals("1:30", r.getContext().getLastChild().getArguments().get("time").getResult());
	}
}

package com.rijz.soundsync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rijz.soundsync.audio.LoopbackRelay;
import com.rijz.soundsync.config.RenderCap;
import com.rijz.soundsync.config.VideoFit;
import com.rijz.soundsync.config.VideoFps;
import com.rijz.soundsync.config.VideoLayout;
import com.rijz.soundsync.config.VideoMode;
import com.rijz.soundsync.config.VideoQuality;
import com.rijz.soundsync.gui.Dropdown;
import com.rijz.soundsync.source.LocalFiles;
import com.rijz.soundsync.video.VideoFormat;
import com.rijz.soundsync.video.VideoPlayer;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

class VideoTests {
	private static VideoFormat fmt(String id, int w, int h, double fps, String codec) {
		return new VideoFormat(id, w, h, fps, codec, false, h * fps);
	}

	@Test
	void picksHighestAvailableUpTo8KAndMatchesSourceFps() {
		List<VideoFormat> f1080 = List.of(fmt("18", 640, 360, 30, "avc1"), fmt("22", 1280, 720, 30, "avc1"),
				fmt("299", 1920, 1080, 60, "avc1"), fmt("137", 1920, 1080, 30, "avc1"));
		VideoFormat picked = VideoFormat.pickBest(f1080, VideoQuality.P4320, VideoFps.SOURCE);
		assertNotNull(picked);
		assertEquals(1080, picked.height());
		assertEquals(60.0, picked.fps());

		assertEquals("299", VideoFormat.pickBest(f1080, VideoQuality.AUTO, VideoFps.SOURCE).formatId());

		assertEquals("137", VideoFormat.pickBest(f1080, VideoQuality.P4320, VideoFps.FPS30).formatId());

		List<VideoFormat> f8k = List.of(fmt("137", 1920, 1080, 30, "avc1"), fmt("315", 3840, 2160, 60, "vp9"),
				fmt("571", 7680, 4320, 60, "av01"));
		assertEquals(4320, VideoFormat.pickBest(f8k, VideoQuality.AUTO, VideoFps.SOURCE).height());
		assertEquals(4320, VideoFormat.pickBest(f8k, VideoQuality.P4320, VideoFps.SOURCE).height());
		assertEquals(2160, VideoFormat.pickBest(f8k, VideoQuality.P2160, VideoFps.SOURCE).height());

		assertEquals(VideoQuality.P4320, VideoQuality.fromId("8k"));
		assertEquals(VideoQuality.P2160, VideoQuality.fromId("4K"));
		assertEquals(VideoQuality.AUTO, VideoQuality.fromId("max"));
		assertEquals(VideoFps.SOURCE, VideoFps.fromId("max"));
		assertEquals(VideoFps.FPS60, VideoFps.fromId("60fps"));
	}

	@Test
	void renderCapAndFitFillStretchMath() {
		int[] win = RenderCap.WINDOW.resolveSize(3840, 2160, 640, 360);
		assertEquals(640, win[0]);
		assertEquals(360, win[1]);

		int[] nat = RenderCap.NATIVE.resolveSize(3840, 2160, 640, 360);
		assertEquals(3840, nat[0]);
		assertEquals(2160, nat[1]);

		int[] odd = RenderCap.WINDOW.resolveSize(1280, 720, 401, 225);
		assertEquals(0, odd[0] % 2);
		assertEquals(0, odd[1] % 2);

		float[] fit = VideoLayout.computeBlit(10, 20, 200, 200, 1280, 720, VideoFit.FIT);
		assertEquals(200.0f, fit[2]);
		assertEquals(113.0f, fit[3]);
		assertTrue(fit[1] > 20.0f);

		float[] fill = VideoLayout.computeBlit(0, 0, 200, 200, 1280, 720, VideoFit.FILL);
		assertEquals(200.0f, fill[2]);
		assertEquals(200.0f, fill[3]);
		assertEquals(720.0f, fill[6]);
		assertEquals(280.0f, fill[4]);

		float[] stretch = VideoLayout.computeBlit(0, 0, 200, 100, 1280, 720, VideoFit.STRETCH);
		assertEquals(1280.0f, stretch[6]);
		assertEquals(720.0f, stretch[7]);
	}

	@Test
	void layoutClampResizeDropdownFlipAndSync() {
		VideoLayout vl = new VideoLayout();
		assertEquals(VideoMode.OFF, vl.modeEnum());
		assertEquals(VideoQuality.AUTO, vl.qualityEnum());
		assertEquals(VideoFps.SOURCE, vl.fpsEnum());
		assertEquals(RenderCap.WINDOW, vl.renderCapEnum());

		vl.opacity = 0.0;
		vl.xRatio = 9.0;
		vl.clamp();
		assertEquals(0.2, vl.opacity);
		assertEquals(1.0, vl.xRatio);

		int[] locked = VideoLayout.resizeBox(new int[]{100, 100, 320, 180}, 2 | 8, 160, 0, 1280, 720, true, 16.0 / 9.0);
		assertEquals(480, locked[2]);
		assertEquals(270, locked[3]);

		int[] free = VideoLayout.resizeBox(new int[]{100, 100, 320, 180}, 2 | 8, 100, 200, 1280, 720, false,
				16.0 / 9.0);
		assertEquals(420, free[2]);
		assertEquals(380, free[3]);

		int[] up = Dropdown.computePanelBounds(200, 330, 120, 18, 640, 360, 6, 6, 18);
		assertTrue(up[1] < 330);

		assertTrue(VideoPlayer.shouldDrop(-0.10, 1.0 / 30.0));
		assertFalse(VideoPlayer.shouldDrop(-0.02, 1.0 / 30.0));
		assertEquals(0.25, VideoPlayer.syncDelta(10.25, 10.0), 0.0001);
	}

	@Test
	void localVideoExtsTrimInfoAndVideoCommands() {
		assertTrue(LocalFiles.isVideoFile(Path.of("movie.mp4")));
		assertTrue(LocalFiles.isAudioFile(Path.of("movie.mp4")));
		assertTrue(LocalFiles.isVideoFile(Path.of("clip.mkv")));
		assertFalse(LocalFiles.isVideoFile(Path.of("song.mp3")));

		JsonObject info = new JsonObject();
		info.addProperty("format_id", "299");
		info.addProperty("description", "remove me");
		JsonArray formats = new JsonArray();
		JsonObject f1 = new JsonObject();
		f1.addProperty("format_id", "137");
		JsonObject f2 = new JsonObject();
		f2.addProperty("format_id", "299");
		formats.add(f1);
		formats.add(f2);
		info.add("formats", formats);
		JsonObject trimmed = LoopbackRelay.trimInfo(info);
		assertEquals(1, trimmed.getAsJsonArray("formats").size());
		assertEquals("299", trimmed.getAsJsonArray("formats").get(0).getAsJsonObject().get("format_id").getAsString());

		CommandDispatcher<Object> d = new CommandDispatcher<>();
		d.register(LiteralArgumentBuilder.literal("video")
				.then(LiteralArgumentBuilder.literal("quality")
						.then(RequiredArgumentBuilder.argument("value", StringArgumentType.word()).executes(c -> 1)))
				.then(LiteralArgumentBuilder.literal("opacity").then(RequiredArgumentBuilder
						.argument("value", IntegerArgumentType.integer(20, 100)).executes(c -> 1))));
		assertTrue(d.parse("video quality 8k", new Object()).getExceptions().isEmpty());
		assertTrue(d.parse("video opacity 75", new Object()).getExceptions().isEmpty());
		assertFalse(d.parse("video opacity 5", new Object()).getExceptions().isEmpty());
	}
}

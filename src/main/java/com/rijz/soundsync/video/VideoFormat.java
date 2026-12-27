package com.rijz.soundsync.video;

import com.rijz.soundsync.config.VideoFps;
import com.rijz.soundsync.config.VideoQuality;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record VideoFormat(String formatId, int width, int height, double fps, String codec, boolean muxed, double tbr) {
	public String label() {
		String res = switch (height) {
			case 4320 -> "8K";
			case 2160 -> "4K";
			default -> height + "p";
		};
		int roundedFps = (int) Math.round(fps);
		return roundedFps >= 45 ? res + roundedFps : res;
	}

	public static List<VideoFormat> parseFormats(JsonObject info) {
		if (info == null) {
			return List.of();
		}
		List<VideoFormat> out = new ArrayList<>();
		if (info.has("formats") && info.get("formats").isJsonArray()) {
			JsonArray arr = info.getAsJsonArray("formats");
			for (JsonElement el : arr) {
				if (!el.isJsonObject()) {
					continue;
				}
				VideoFormat f = fromJson(el.getAsJsonObject());
				if (f != null) {
					out.add(f);
				}
			}
		} else {
			VideoFormat single = fromJson(info);
			if (single != null) {
				out.add(single);
			}
		}
		out.sort(Comparator.comparingInt(VideoFormat::height).thenComparingDouble(VideoFormat::fps)
				.thenComparingDouble(VideoFormat::tbr).reversed());
		return out;
	}

	public static VideoFormat pickBest(List<VideoFormat> formats, VideoQuality maxQuality, VideoFps maxFps) {
		if (formats == null || formats.isEmpty()) {
			return null;
		}
		int hCap = maxQuality == null || maxQuality == VideoQuality.AUTO ? Integer.MAX_VALUE : maxQuality.maxHeight();
		int fCap = maxFps == null || maxFps == VideoFps.SOURCE ? Integer.MAX_VALUE : maxFps.maxFps();

		List<VideoFormat> exact = new ArrayList<>();
		List<VideoFormat> heightOnly = new ArrayList<>();
		for (VideoFormat f : formats) {
			if (f.height() <= hCap) {
				heightOnly.add(f);
				if (f.fps() <= fCap + 0.5) {
					exact.add(f);
				}
			}
		}
		List<VideoFormat> pool = !exact.isEmpty() ? exact : (!heightOnly.isEmpty() ? heightOnly : formats);
		// height, fps, then lighter codec on ties
		return pool.stream()
				.max(Comparator.comparingInt(VideoFormat::height).thenComparingInt(f -> (int) Math.round(f.fps()))
						.thenComparingInt(f -> codecRank(f.codec())).thenComparingDouble(VideoFormat::tbr))
				.orElse(null);
	}

	public static Map<Integer, VideoFormat> bestByHeight(List<VideoFormat> formats, VideoFps maxFps) {
		Map<Integer, VideoFormat> best = new HashMap<>();
		if (formats == null) {
			return best;
		}
		int fCap = maxFps == null || maxFps == VideoFps.SOURCE ? Integer.MAX_VALUE : maxFps.maxFps();
		for (VideoFormat f : formats) {
			if (f.height() <= 0) {
				continue;
			}
			VideoFormat prev = best.get(f.height());
			if (prev == null) {
				best.put(f.height(), f);
				continue;
			}
			boolean fOk = f.fps() <= fCap + 0.5;
			boolean pOk = prev.fps() <= fCap + 0.5;
			if (fOk && !pOk) {
				best.put(f.height(), f);
			} else if (fOk == pOk) {
				if (f.fps() > prev.fps() + 0.5 || (Math.abs(f.fps() - prev.fps()) <= 0.5
						&& (codecRank(f.codec()) > codecRank(prev.codec()) || f.tbr() > prev.tbr()))) {
					best.put(f.height(), f);
				}
			}
		}
		return best;
	}

	public static String selectorFor(VideoQuality quality, VideoFps fps) {
		int hCap = quality == null ? 0 : quality.maxHeight();
		int fCap = fps == null ? 0 : fps.maxFps();
		if (hCap <= 0 && fCap <= 0) {
			return "bestvideo/best";
		}
		if (hCap > 0 && fCap > 0) {
			return "bestvideo[height<=" + hCap + "][fps<=" + fCap + "]/bestvideo[height<=" + hCap + "]/best[height<="
					+ hCap + "]/best";
		}
		if (hCap > 0) {
			return "bestvideo[height<=" + hCap + "]/best[height<=" + hCap + "]/best";
		}
		return "bestvideo[fps<=" + fCap + "]/bestvideo/best";
	}

	private static int codecRank(String codec) {
		if (codec == null) {
			return 0;
		}
		String low = codec.toLowerCase();
		if (low.startsWith("avc1") || low.startsWith("h264")) {
			return 3;
		}
		if (low.startsWith("vp9") || low.startsWith("vp09")) {
			return 2;
		}
		if (low.startsWith("av01")) {
			return 1;
		}
		return 0;
	}

	private static VideoFormat fromJson(JsonObject o) {
		if (!o.has("format_id") || !o.has("vcodec")) {
			return null;
		}
		String vcodec = str(o, "vcodec");
		if (vcodec == null || "none".equalsIgnoreCase(vcodec)) {
			return null;
		}
		int height = numInt(o, "height");
		int width = numInt(o, "width");
		if (height <= 0 || width <= 0) {
			return null;
		}
		String acodec = str(o, "acodec");
		boolean muxed = acodec != null && !"none".equalsIgnoreCase(acodec);
		double fps = numDouble(o, "fps");
		if (fps <= 0.0) {
			fps = 30.0;
		}
		double tbr = numDouble(o, "tbr");
		return new VideoFormat(str(o, "format_id"), width, height, fps, vcodec, muxed, tbr);
	}

	private static String str(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
	}

	private static int numInt(JsonObject o, String key) {
		try {
			return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsInt() : 0;
		} catch (RuntimeException ex) {
			return 0;
		}
	}

	private static double numDouble(JsonObject o, String key) {
		try {
			return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsDouble() : 0.0;
		} catch (RuntimeException ex) {
			return 0.0;
		}
	}
}

package com.rijz.soundsync.core;

import java.util.Locale;
import java.util.regex.Pattern;

public final class ErrorClassifier {
	private static final Pattern BOT_DETECT = Pattern.compile("sign in to confirm|not a bot|confirm you.re not");
	private static final Pattern AGE_RESTRICT = Pattern
			.compile("age.?restrict|confirm your age|inappropriate for some users");
	private static final Pattern GEO_BLOCK = Pattern
			.compile("available in your country|geo.?restrict|blocked it in your country");
	private static final Pattern RATE_LIMIT = Pattern.compile("\\b429\\b|too many requests|rate.?limit");
	private static final Pattern UNAVAILABLE = Pattern
			.compile("video unavailable|private video|has been removed|does not exist|no longer available");
	private static final Pattern NETWORK = Pattern
			.compile("econnreset|etimedout|enotfound|eai_again|socket hang up|network|timed out|connection refused");
	private static final Pattern STREAM = Pattern.compile("ffmpeg|403|forbidden|no_stream_url");

	private ErrorClassifier() {
	}

	public static String classify(Throwable error) {
		if (error == null) {
			return "soundsync.error.unknown";
		}
		return classifyText(error.getMessage());
	}

	public static String classifyText(String message) {
		String text = message == null ? "" : message.toLowerCase(Locale.ROOT);
		if (text.contains("offline_mode")) {
			return "soundsync.error.offline";
		}
		if (text.contains("proxy_required") || text.contains("proxy_failed")) {
			return "soundsync.error.proxy";
		}
		if (text.contains("blocked_private_url")) {
			return "soundsync.error.blocked_url";
		}
		if (text.contains("no_audio_device")) {
			return "soundsync.error.no_device";
		}
		if (text.contains("ytdlp_missing")) {
			return "soundsync.error.ytdlp_missing";
		}
		if (text.contains("ffmpeg_missing")) {
			return "soundsync.error.ffmpeg_missing";
		}
		if (BOT_DETECT.matcher(text).find()) {
			return "soundsync.error.youtube_bot_detection";
		}
		if (AGE_RESTRICT.matcher(text).find()) {
			return "soundsync.error.youtube_age_restricted";
		}
		if (GEO_BLOCK.matcher(text).find()) {
			return "soundsync.error.youtube_geo_blocked";
		}
		if (RATE_LIMIT.matcher(text).find()) {
			return "soundsync.error.rate_limited";
		}
		if (UNAVAILABLE.matcher(text).find()) {
			return "soundsync.error.youtube_unavailable";
		}
		if (text.contains("no_results") || text.contains("no result")) {
			return "soundsync.error.no_results";
		}
		if (text.contains("unsupported")) {
			return "soundsync.error.unsupported";
		}
		if (NETWORK.matcher(text).find()) {
			return "soundsync.error.network";
		}
		if (STREAM.matcher(text).find()) {
			return "soundsync.error.stream_failed";
		}
		return "soundsync.error.unknown";
	}
}

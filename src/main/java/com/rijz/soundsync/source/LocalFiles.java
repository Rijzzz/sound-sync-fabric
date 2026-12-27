package com.rijz.soundsync.source;

import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

public final class LocalFiles {
	private static final Set<String> AUDIO_EXTS = Set.of(".mp3", ".flac", ".ogg", ".opus", ".wav", ".m4a", ".aac",
			".webm");
	private static final Set<String> VIDEO_EXTS = Set.of(".mp4", ".mkv", ".mov", ".avi", ".webm");

	private LocalFiles() {
	}

	public static List<Track> load(Path target) {
		if (target == null || !Files.exists(target)) {
			return List.of();
		}
		if (Files.isRegularFile(target)) {
			return isAudioFile(target) ? List.of(toTrack(target)) : List.of();
		}
		if (!Files.isDirectory(target)) {
			return List.of();
		}
		List<Track> out = new ArrayList<>();
		try (Stream<Path> stream = Files.walk(target, 4)) {
			stream.filter(Files::isRegularFile).filter(LocalFiles::isAudioFile)
					.sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).limit(500)
					.forEach(p -> out.add(toTrack(p)));
		} catch (IOException ignored) {
		}
		return out;
	}

	public static boolean isAudioFile(Path p) {
		String ext = extensionOf(p);
		return AUDIO_EXTS.contains(ext) || VIDEO_EXTS.contains(ext);
	}

	public static boolean isVideoFile(Path p) {
		return VIDEO_EXTS.contains(extensionOf(p));
	}

	private static String extensionOf(Path p) {
		if (p == null || p.getFileName() == null) {
			return "";
		}
		String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
		int dot = name.lastIndexOf('.');
		return dot >= 0 ? name.substring(dot) : "";
	}

	private static Track toTrack(Path file) {
		String raw = file.getFileName().toString();
		int dot = raw.lastIndexOf('.');
		String title = dot > 0 ? raw.substring(0, dot) : raw;
		String artist = file.getParent() != null ? file.getParent().getFileName().toString() : "";
		String abs = file.toAbsolutePath().normalize().toString();
		return new Track(abs, title, artist, "", abs, TrackSource.LOCAL, 0L, false, null, false, null, abs);
	}
}

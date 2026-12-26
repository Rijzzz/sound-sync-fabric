package com.rijz.soundsync.source;

import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class PlaylistFiles {
	private PlaylistFiles() {
	}

	public static String toM3u(String name, List<Track> tracks) {
		StringBuilder sb = new StringBuilder();
		sb.append("#EXTM3U\n");
		if (name != null && !name.isBlank()) {
			sb.append("#PLAYLIST:").append(name).append('\n');
		}
		for (Track t : tracks) {
			sb.append("#EXTINF:").append(t.durationSec() > 0 ? t.durationSec() : -1).append(',');
			if (!t.displayArtist().isEmpty()) {
				sb.append(t.displayArtist()).append(" - ");
			}
			sb.append(t.title()).append('\n');
			sb.append(t.isLocal() ? t.localPath() : t.url()).append('\n');
		}
		return sb.toString();
	}

	public static List<Track> parseM3u(Path file) throws IOException {
		List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
		List<Track> out = new ArrayList<>();
		String pendingTitle = null;
		long pendingDur = 0L;
		for (String raw : lines) {
			String line = raw.trim();
			if (line.isEmpty()) {
				continue;
			}
			if (line.startsWith("#EXTINF:")) {
				int comma = line.indexOf(',');
				if (comma > 8) {
					try {
						pendingDur = Math.max(0L, Long.parseLong(line.substring(8, comma).trim()));
					} catch (NumberFormatException ignored) {
					}
					pendingTitle = line.substring(comma + 1).trim();
				}
				continue;
			}
			if (line.startsWith("#")) {
				continue;
			}
			boolean remote = line.startsWith("http://") || line.startsWith("https://");
			String title = pendingTitle != null && !pendingTitle.isBlank() ? pendingTitle : line;
			out.add(new Track(line, title, "", "", line, remote ? TrackSource.DIRECT : TrackSource.LOCAL, pendingDur,
					false, null, false, null, remote ? null : line));
			pendingTitle = null;
			pendingDur = 0L;
		}
		return out;
	}
}

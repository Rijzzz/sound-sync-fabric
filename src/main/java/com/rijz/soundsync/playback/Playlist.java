package com.rijz.soundsync.playback;

import com.rijz.soundsync.core.Track;

import java.util.List;

public record Playlist(String id, String name, List<Track> tracks) {
}

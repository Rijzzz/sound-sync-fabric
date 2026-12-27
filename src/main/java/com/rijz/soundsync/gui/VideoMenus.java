package com.rijz.soundsync.gui;

import com.rijz.soundsync.config.RenderCap;
import com.rijz.soundsync.config.VideoFit;
import com.rijz.soundsync.config.VideoFps;
import com.rijz.soundsync.config.VideoLayout;
import com.rijz.soundsync.config.VideoMode;
import com.rijz.soundsync.config.VideoQuality;
import com.rijz.soundsync.playback.MusicPlayer;
import com.rijz.soundsync.video.VideoFormat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class VideoMenus {
	private VideoMenus() {
	}

	public static List<Dropdown.Item> modeItems(VideoLayout vl) {
		List<Dropdown.Item> out = new ArrayList<>();
		VideoMode cur = vl.modeEnum();
		for (VideoMode m : VideoMode.values()) {
			out.add(new Dropdown.Item(m.id(), Draw.tr(m.langKey()), "", m == cur, false));
		}
		return out;
	}

	public static List<Dropdown.Item> fitItems(VideoLayout vl) {
		List<Dropdown.Item> out = new ArrayList<>();
		VideoFit cur = vl.fitEnum();
		for (VideoFit f : VideoFit.values()) {
			out.add(new Dropdown.Item(f.id(), Draw.tr(f.langKey()), "", f == cur, false));
		}
		return out;
	}

	public static List<Dropdown.Item> fpsItems(VideoLayout vl, MusicPlayer c) {
		List<Dropdown.Item> out = new ArrayList<>();
		VideoFps cur = vl.fpsEnum();
		VideoFormat active = c.activeVideoFormat();
		for (VideoFps f : VideoFps.values()) {
			String badge = "";
			if (f == VideoFps.SOURCE && active != null) {
				badge = Math.round(active.fps()) + "fps";
			}
			out.add(new Dropdown.Item(f.id(), Draw.tr(f.langKey()), badge, f == cur, false));
		}
		return out;
	}

	public static List<Dropdown.Item> capItems(VideoLayout vl) {
		List<Dropdown.Item> out = new ArrayList<>();
		RenderCap cur = vl.renderCapEnum();
		for (RenderCap cap : RenderCap.values()) {
			String badge = cap == RenderCap.NATIVE ? Draw.tr("soundsync.video.cap.heavy") : "";
			out.add(new Dropdown.Item(cap.id(), Draw.tr(cap.langKey()), badge, cap == cur, false));
		}
		return out;
	}

	public static List<Dropdown.Item> qualityItems(VideoLayout vl, MusicPlayer c) {
		List<Dropdown.Item> out = new ArrayList<>();
		VideoQuality cur = vl.qualityEnum();
		List<VideoFormat> formats = c.availableVideoFormats();
		Map<Integer, VideoFormat> byHeight = VideoFormat.bestByHeight(formats, vl.fpsEnum());
		VideoFormat active = c.activeVideoFormat();

		for (VideoQuality q : VideoQuality.values()) {
			String badge = "";
			if (q == VideoQuality.AUTO) {
				badge = active != null ? active.label() : "";
			} else if (!formats.isEmpty()) {
				VideoFormat match = findBestAtOrBelow(byHeight, q.maxHeight());
				boolean exact = byHeight.containsKey(q.maxHeight());
				if (exact) {
					badge = Math.round(byHeight.get(q.maxHeight()).fps()) + "fps";
				} else if (match != null) {
					badge = Draw.tr("soundsync.video.quality.fallback_badge", match.label());
				}
			}
			out.add(new Dropdown.Item(q.id(), Draw.tr(q.langKey()), badge, q == cur, false));
		}
		return out;
	}

	private static VideoFormat findBestAtOrBelow(Map<Integer, VideoFormat> byHeight, int maxH) {
		int bestH = -1;
		for (int h : byHeight.keySet()) {
			if (h <= maxH && h > bestH) {
				bestH = h;
			}
		}
		return bestH > 0 ? byHeight.get(bestH) : null;
	}
}

package com.rijz.soundsync.hud;

import com.rijz.soundsync.audio.SpectrumAnalyzer;
import com.rijz.soundsync.config.HudLayout;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.Lyrics;
import com.rijz.soundsync.core.PlaybackStatus;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.enrich.AlbumArt;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

public final class HudOverlay {
	private final MusicController controller;
	private final float[] barBuf = new float[SpectrumAnalyzer.BAR_COUNT];

	public HudOverlay(MusicController controller) {
		this.controller = controller;
	}

	public void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.font == null || mc.gui == null) {
			return;
		}
		Settings cfg = controller.configManager().get();
		HudLayout layout = cfg.hud;
		if (!layout.enabled) {
			return;
		}
		Track track = controller.queue().current();
		PlaybackStatus st = controller.status();
		String toast = controller.activeToast();
		boolean active = track != null
				&& (st == PlaybackStatus.PLAYING || st == PlaybackStatus.PAUSED || st == PlaybackStatus.LOADING);
		if (layout.showOnlyWhenPlaying && !active && toast == null) {
			return;
		}
		if (track == null && toast == null) {
			return;
		}

		renderWidget(g, mc.font, g.guiWidth(), g.guiHeight(), layout, cfg, track, toast, false);
	}

	public int[] measure(HudLayout layout) {
		return switch (layout.styleEnum()) {
			case COMPACT_PILL -> new int[]{216, 40};
			case FULL_CARD -> new int[]{224, layout.showNextTrack && layout.showProgress ? 78 : 68};
			case VINYL_DISC -> new int[]{180, 44};
			case MINI_VISUALIZER -> new int[]{176, 36};
			case LYRICS_STRIP -> new int[]{240, 32};
			case MINIMAL_TEXT -> new int[]{208, 18};
		};
	}

	public void renderWidget(GuiGraphicsExtractor g, Font font, int screenW, int screenH, HudLayout layout,
			Settings cfg, Track track, String toast, boolean preview) {
		float scale = (float) Math.clamp(layout.scale, 0.5, 2.0);
		float opacity = (float) Math.clamp(layout.opacity, 0.2, 1.0);
		int[] dims = measure(layout);
		int rawW = dims[0];
		int rawH = dims[1];
		int scaledW = Math.round(rawW * scale);
		int scaledH = Math.round(rawH * scale);
		int x = layout.resolveX(screenW, scaledW);
		int y = layout.resolveY(screenH, scaledH);

		AlbumArt.ArtEntry art = track != null && layout.showArt
				? controller.artManager().get(track.thumbnailUrl())
				: null;
		int extracted = art != null ? art.accentColor() : 0;
		ThemeTokens theme = ThemeTokens.of(cfg.themePreset(), cfg.dynamicAccent, extracted);
		controller.audio().analyzer().snapshot(barBuf);

		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);

		int bg = ThemeTokens.withAlpha(theme.surface(), opacity);
		int bd = ThemeTokens.withAlpha(theme.borderStrong(), opacity * 0.7f);
		boolean allowMarquee = !cfg.reducedMotion && layout.marquee;
		if (track != null) {
			switch (layout.styleEnum()) {
				case COMPACT_PILL -> drawCompact(g, font, rawW, rawH, layout, allowMarquee, track, art, theme, bg, bd);
				case FULL_CARD -> drawFull(g, font, rawW, rawH, layout, allowMarquee, track, art, theme, bg, bd);
				case VINYL_DISC -> drawVinyl(g, font, rawW, rawH, allowMarquee, track, art, theme, bg, bd);
				case MINI_VISUALIZER -> drawVisualizer(g, font, rawW, rawH, allowMarquee, track, theme, bg, bd);
				case LYRICS_STRIP -> drawLyricsStrip(g, font, rawW, rawH, track, theme, bg, bd, preview);
				case MINIMAL_TEXT -> drawMinimal(g, font, rawW, allowMarquee, track, theme);
			}
		}

		if (toast != null && !preview) {
			int ty = track != null ? rawH + 4 : 0;
			int tw = Math.min(rawW, font.width(toast) + 16);
			Draw.fillCard(g, 0, ty, tw, 18, bg, bd);
			g.text(font, Draw.trimToWidth(font, toast, tw - 12), 6, Draw.centerTextY(ty, 18), theme.textPrimary(),
					false);
		}

		g.pose().popMatrix();
	}

	private void drawCompact(GuiGraphicsExtractor g, Font font, int w, int h, HudLayout layout, boolean allowMarquee,
			Track track, AlbumArt.ArtEntry art, ThemeTokens theme, int bg, int bd) {
		Draw.fillCard(g, 0, 0, w, h, bg, bd);
		int tx = 8;
		if (layout.showArt) {
			Draw.drawArt(g, art, 4, 4, h - 8, theme);
			tx = h + 4;
		}
		int avail = w - tx - 8;
		String title = Draw.marqueeText(font, track.title(), avail - 36, allowMarquee);
		g.text(font, title, tx, 6, theme.textPrimary(), false);

		String time = track.live()
				? Draw.tr("soundsync.label.live")
				: Formatters.formatDuration((long) controller.audio().positionSec());
		g.text(font, time, w - 8 - Draw.inkWidth(font, time), 6, theme.textMuted(), false);

		String sub = track.displayArtist().isEmpty() ? track.source().id() : track.displayArtist();
		g.text(font, Draw.trimToWidth(font, sub, avail), tx, 18, theme.textSecondary(), false);

		if (layout.showProgress) {
			Draw.drawSeekBar(g, tx, 30, avail, 6, controller.audio().positionSec(), track.durationSec(),
					controller.currentSegments(), theme, false);
		}
	}

	private void drawFull(GuiGraphicsExtractor g, Font font, int w, int h, HudLayout layout, boolean allowMarquee,
			Track track, AlbumArt.ArtEntry art, ThemeTokens theme, int bg, int bd) {
		Draw.fillCard(g, 0, 0, w, h, bg, bd);
		int tx = 8;
		if (layout.showArt) {
			Draw.drawArt(g, art, 8, 8, 40, theme);
			tx = 56;
		}
		int avail = w - tx - 8;
		g.text(font, Draw.marqueeText(font, track.title(), avail, allowMarquee), tx, 8, theme.textPrimary(), false);
		g.text(font, Draw.trimToWidth(font, track.displayArtist(), avail), tx, 20, theme.textSecondary(), false);

		if (layout.showVisualizer) {
			Draw.drawSpectrum(g, barBuf, tx, 32, avail, 14, theme.accent(), theme.raised());
		}
		if (layout.showProgress) {
			double pos = controller.audio().positionSec();
			String left = Formatters.formatDuration((long) pos);
			String right = track.live()
					? Draw.tr("soundsync.label.live")
					: Formatters.formatDuration(track.durationSec());
			g.text(font, left, 8, 52, theme.textMuted(), false);
			g.text(font, right, w - 8 - Draw.inkWidth(font, right), 52, theme.textMuted(), false);
			int barX = 8 + font.width(left) + 6;
			int barW = Math.max(20, w - barX - font.width(right) - 14);
			Draw.drawSeekBar(g, barX, 53, barW, 8, pos, track.durationSec(), controller.currentSegments(), theme,
					false);
		}
		if (layout.showNextTrack) {
			List<Track> up = controller.queue().upcoming();
			if (!up.isEmpty()) {
				int ny = layout.showProgress ? 64 : 52;
				g.text(font,
						Draw.trimToWidth(font, Draw.tr("soundsync.label.up_next") + ": " + up.get(0).title(), w - 16),
						8, ny, theme.textMuted(), false);
			}
		}
	}

	private void drawVinyl(GuiGraphicsExtractor g, Font font, int w, int h, boolean allowMarquee, Track track,
			AlbumArt.ArtEntry art, ThemeTokens theme, int bg, int bd) {
		Draw.fillCard(g, 0, 0, w, h, bg, bd);
		int discSize = h - 8;
		Draw.drawArt(g, art, 4, 4, discSize, theme);
		g.fill(4 + discSize / 2 - 2, 4 + discSize / 2 - 2, 4 + discSize / 2 + 2, 4 + discSize / 2 + 2, theme.surface());
		int tx = discSize + 12;
		int avail = w - tx - 8;
		g.text(font, Draw.marqueeText(font, track.title(), avail, allowMarquee), tx, 8, theme.textPrimary(), false);
		String time = track.live()
				? Draw.tr("soundsync.label.live")
				: Formatters.formatDuration((long) controller.audio().positionSec()) + " / "
						+ Formatters.formatDuration(track.durationSec());
		g.text(font, time, tx, 20, theme.textMuted(), false);
		Draw.drawSeekBar(g, tx, 32, avail, 6, controller.audio().positionSec(), track.durationSec(), List.of(), theme,
				false);
	}

	private void drawVisualizer(GuiGraphicsExtractor g, Font font, int w, int h, boolean allowMarquee, Track track,
			ThemeTokens theme, int bg, int bd) {
		Draw.fillCard(g, 0, 0, w, h, bg, bd);
		g.text(font, Draw.marqueeText(font, track.title(), w - 16, allowMarquee), 8, 5, theme.textPrimary(), false);
		Draw.drawSpectrum(g, barBuf, 8, 17, w - 16, h - 22, theme.accent(), theme.raised());
	}

	private void drawLyricsStrip(GuiGraphicsExtractor g, Font font, int w, int h, Track track, ThemeTokens theme,
			int bg, int bd, boolean preview) {
		Lyrics lyrics = controller.currentLyrics();
		String lineNow = track.title();
		String lineNext = track.displayArtist();
		if (lyrics != null && lyrics.hasSynced()) {
			int idx = lyrics.activeIndex((long) (controller.audio().positionSec() * 1000.0));
			if (idx >= 0) {
				lineNow = lyrics.syncedLines().get(idx).text();
				lineNext = idx + 1 < lyrics.syncedLines().size() ? lyrics.syncedLines().get(idx + 1).text() : "";
			}
		} else if (preview) {
			lineNow = Draw.tr("soundsync.tab.lyrics");
			lineNext = track.title();
		}
		Draw.fillCard(g, 0, 0, w, h, bg, bd);
		g.text(font, Draw.trimToWidth(font, lineNow, w - 16), 8, 6, theme.textPrimary(), false);
		g.text(font, Draw.trimToWidth(font, lineNext, w - 16), 8, 18, theme.textMuted(), false);
	}

	private void drawMinimal(GuiGraphicsExtractor g, Font font, int w, boolean allowMarquee, Track track,
			ThemeTokens theme) {
		String time = track.live()
				? Draw.tr("soundsync.label.live")
				: Formatters.formatDuration((long) controller.audio().positionSec());
		String line = Draw.marqueeText(font, track.title(), w - font.width(time) - 16, allowMarquee);
		int textY = Draw.centerTextY(0, 18);
		g.text(font, line, 4, textY, theme.textPrimary(), true);
		g.text(font, time, w - 4 - Draw.inkWidth(font, time), textY, theme.textMuted(), true);
	}
}

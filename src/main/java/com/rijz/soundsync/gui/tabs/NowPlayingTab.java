package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.audio.SpectrumAnalyzer;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.PlaybackStatus;
import com.rijz.soundsync.core.RepeatMode;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
import com.rijz.soundsync.enrich.AlbumArt;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

public final class NowPlayingTab {
	private final MusicController controller;
	private final Font font;
	private final float[] bars = new float[SpectrumAnalyzer.BAR_COUNT];
	private boolean draggingSeek;
	private boolean draggingVol;

	public NowPlayingTab(MusicController controller, Font font) {
		this.controller = controller;
		this.font = font;
	}

	private int artSizeFor(int w, int h) {
		return Math.clamp(Math.min(h - 48, w / 3 - 8), 64, 128);
	}

	private int[] rowYs(int y, int h) {
		int specH = Math.clamp(h - 132, 20, 44);
		int specY = y + (h < 180 ? 26 : 36);
		int seekY = specY + specH + (h < 180 ? 6 : 8);
		int by = seekY + (h < 180 ? 23 : 28);
		int sy = by + (h < 180 ? 24 : 26);
		int vy = sy + (h < 180 ? 22 : 24);
		return new int[]{specY, specH, seekY, by, sy, vy};
	}

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, ThemeTokens theme,
			AlbumArt.ArtEntry art) {
		Settings cfg = controller.configManager().get();
		Track cur = controller.queue().current();
		int artSize = artSizeFor(w, h);
		Draw.drawArt(g, art, x, y + 2, artSize, theme);

		List<Track> upcoming = controller.queue().upcoming();
		int ny = y + artSize + 8;
		g.text(font, Draw.tr("soundsync.label.up_next"), x, ny, theme.textMuted(), false);
		if (!upcoming.isEmpty()) {
			Track nxt = upcoming.get(0);
			g.text(font, Draw.trimToWidth(font, nxt.title(), artSize), x, ny + 11, theme.textSecondary(), false);
			String dur = nxt.live() ? Draw.tr("soundsync.label.live") : Formatters.formatDuration(nxt.durationSec());
			g.text(font, dur, x, ny + 21, theme.textMuted(), false);
		} else {
			g.text(font, Draw.tr("soundsync.label.empty_queue"), x, ny + 11, theme.textMuted(), false);
		}

		int rx = x + artSize + 14;
		int rw = w - artSize - 14;
		if (rw < 120) {
			return;
		}

		int likeW = Math.max(40,
				font.width(Draw.tr(cur != null && controller.library().isFavorite(cur)
						? "soundsync.action.liked"
						: "soundsync.action.like")) + 12);
		String title = cur == null
				? Draw.tr("soundsync.label.nothing_playing")
				: Draw.marqueeText(font, cur.title(), rw - likeW - 8, !cfg.reducedMotion && cfg.hud.marquee);
		g.text(font, title, rx, y + 2, theme.textPrimary(), false);

		String artist = cur == null ? "" : cur.displayArtist();
		if (cur != null && cur.fallbackFrom() == TrackSource.YOUTUBE) {
			artist = (artist.isEmpty() ? "" : artist + "  |  ") + Draw.tr("soundsync.label.fallback_sc");
		} else if (controller.status() == PlaybackStatus.LOADING) {
			artist = Draw.tr("soundsync.label.loading");
		}
		g.text(font, Draw.trimToWidth(font, artist, rw - likeW - 8), rx, y + 14, theme.textSecondary(), false);

		if (cur != null) {
			boolean fav = controller.library().isFavorite(cur);
			Draw.drawButton(g, font, rx + rw - likeW, y + 2, likeW, 18,
					Draw.tr(fav ? "soundsync.action.liked" : "soundsync.action.like"), false, fav,
					Draw.inRect(mx, my, rx + rw - likeW, y + 2, likeW, 18), false, theme);
		}

		int[] ys = rowYs(y, h);
		int specY = ys[0];
		int specH = ys[1];
		int seekY = ys[2];
		int by = ys[3];
		int sy = ys[4];
		int vy = ys[5];
		int btnH = h < 180 ? 20 : 22;

		controller.audio().analyzer().snapshot(bars);
		Draw.drawSpectrum(g, bars, rx, specY, rw, specH, theme.accent(), theme.raised());

		double pos = controller.audio().positionSec();
		double dur = cur == null ? 0.0 : cur.durationSec();
		boolean hovSeek = Draw.inRect(mx, my, rx, seekY, rw, 12);
		Draw.drawSeekBar(g, rx, seekY, rw, 10, pos, dur, controller.currentSegments(), theme, hovSeek || draggingSeek);

		String tLeft = Formatters.formatDuration((long) pos);
		String tRight = cur != null && cur.live()
				? Draw.tr("soundsync.label.live")
				: Formatters.formatDuration((long) dur);
		g.text(font, tLeft, rx, seekY + 11, theme.textMuted(), false);
		g.text(font, tRight, rx + rw - Draw.inkWidth(font, tRight), seekY + 11, theme.textMuted(), false);
		if (controller.canUndoSkip()) {
			int uw = Math.max(58, font.width(Draw.tr("soundsync.action.undo_skip")) + 10);
			int ux = rx + (rw - uw) / 2;
			Draw.drawButton(g, font, ux, seekY + 9, uw, 14, Draw.tr("soundsync.action.undo_skip"), false, false,
					Draw.inRect(mx, my, ux, seekY + 9, uw, 14), false, theme);
		}

		boolean playing = controller.status() == PlaybackStatus.PLAYING;
		int prevW = Math.max(48, Math.min(60, font.width(Draw.tr("soundsync.action.previous")) + 12));
		int skipW = Math.max(40, Math.min(54, font.width(Draw.tr("soundsync.action.skip")) + 12));
		int stopW = Math.max(40, Math.min(54, font.width(Draw.tr("soundsync.action.stop")) + 12));
		int playW = Math.max(54, rw - prevW - skipW - stopW - 12);
		Draw.drawButton(g, font, rx, by, prevW, btnH, Draw.tr("soundsync.action.previous"), false, false,
				Draw.inRect(mx, my, rx, by, prevW, btnH), cur == null, theme);
		int pxPlay = rx + prevW + 4;
		Draw.drawButton(g, font, pxPlay, by, playW, btnH,
				Draw.tr(playing ? "soundsync.action.pause" : "soundsync.action.play"), true, false,
				Draw.inRect(mx, my, pxPlay, by, playW, btnH), cur == null, theme);
		int pxSkip = pxPlay + playW + 4;
		Draw.drawButton(g, font, pxSkip, by, skipW, btnH, Draw.tr("soundsync.action.skip"), false, false,
				Draw.inRect(mx, my, pxSkip, by, skipW, btnH), cur == null, theme);
		int pxStop = pxSkip + skipW + 4;
		Draw.drawButton(g, font, pxStop, by, stopW, btnH, Draw.tr("soundsync.action.stop"), false, false,
				Draw.inRect(mx, my, pxStop, by, stopW, btnH), cur == null, theme);

		RepeatMode loop = controller.queue().repeatMode();
		String loopLbl = Draw.tr("soundsync.loop." + loop.id());
		int loopW = Math.max(56, font.width(loopLbl) + 12);
		int autoW = Math.max(56, font.width(Draw.tr("soundsync.label.autoplay")) + 12);
		Draw.drawButton(g, font, rx, sy, loopW, 18, loopLbl, false, loop != RepeatMode.OFF,
				Draw.inRect(mx, my, rx, sy, loopW, 18), false, theme);
		Draw.drawButton(g, font, rx + loopW + 4, sy, autoW, 18, Draw.tr("soundsync.label.autoplay"), false,
				cfg.autoplay, Draw.inRect(mx, my, rx + loopW + 4, sy, autoW, 18), false, theme);
		String sleepLbl = controller.sleepTimer().isEndOfTrack()
				? Draw.tr("soundsync.label.sleep_track")
				: (controller.sleepTimer().isActive()
						? Draw.tr("soundsync.label.sleep_min", Math.max(1, controller.sleepTimer().remainingSec() / 60))
						: Draw.tr("soundsync.label.sleep") + ": " + Draw.tr("soundsync.label.sleep_off"));
		int slpX = rx + loopW + autoW + 8;
		Draw.drawButton(g, font, slpX, sy, Math.max(48, rw - (slpX - rx)), 18, sleepLbl, false,
				controller.sleepTimer().isActive(), Draw.inRect(mx, my, slpX, sy, Math.max(48, rw - (slpX - rx)), 18),
				false, theme);

		String vLbl = Draw.tr("soundsync.label.volume") + " " + cfg.volume + "%";
		g.text(font, vLbl, rx, vy + 2, theme.textSecondary(), false);
		int slX = rx + 74;
		int slW = Math.max(40, rw - 74);
		int trackY = vy + 5;
		g.fill(slX, trackY, slX + slW, trackY + 2, theme.raised());
		int fill = (int) Math.round(slW * (cfg.volume / (double) Math.max(100, cfg.maxVolume)));
		g.fill(slX, trackY, slX + fill, trackY + 2, theme.accent());
		g.fill(Math.clamp(slX + fill - 2, slX, slX + slW - 4), vy + 2, Math.clamp(slX + fill + 2, slX + 4, slX + slW),
				vy + 10, theme.textPrimary());

		if (controller.status() == PlaybackStatus.ERROR && controller.lastErrorKey() != null) {
			int ey = Math.min(vy + 15, y + h - 20);
			String err = Draw.tr(controller.lastErrorKey());
			Draw.fillCard(g, rx, ey, rw, 19, theme.raised(), theme.danger());
			g.text(font, Draw.trimToWidth(font, err, rw - 58), rx + 6, Draw.centerTextY(ey, 19), theme.danger(), false);
			Draw.drawButton(g, font, rx + rw - 46, ey + 2, 42, 15, Draw.tr("soundsync.action.retry"), false, false,
					Draw.inRect(mx, my, rx + rw - 46, ey + 2, 42, 15), false, theme);
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h) {
		int artSize = artSizeFor(w, h);
		int rx = x + artSize + 14;
		int rw = w - artSize - 14;
		int[] ys = rowYs(y, h);
		int seekY = ys[2];
		int by = ys[3];
		int sy = ys[4];
		int vy = ys[5];
		int btnH = h < 180 ? 20 : 22;
		Track cur = controller.queue().current();
		int likeW = Math.max(40,
				font.width(Draw.tr(cur != null && controller.library().isFavorite(cur)
						? "soundsync.action.liked"
						: "soundsync.action.like")) + 12);

		if (cur != null && Draw.inRect(mx, my, rx + rw - likeW, y + 2, likeW, 18)) {
			controller.library().toggleFavorite(cur);
			return true;
		}
		if (cur != null && cur.isSeekable() && Draw.inRect(mx, my, rx, seekY, rw, 12)) {
			draggingSeek = true;
			applySeek(mx, rx, rw, cur.durationSec());
			return true;
		}
		int uw = Math.max(58, font.width(Draw.tr("soundsync.action.undo_skip")) + 10);
		if (controller.canUndoSkip() && Draw.inRect(mx, my, rx + (rw - uw) / 2, seekY + 9, uw, 14)) {
			controller.undoLastSkip();
			return true;
		}
		int prevW = Math.max(48, Math.min(60, font.width(Draw.tr("soundsync.action.previous")) + 12));
		int skipW = Math.max(40, Math.min(54, font.width(Draw.tr("soundsync.action.skip")) + 12));
		int stopW = Math.max(40, Math.min(54, font.width(Draw.tr("soundsync.action.stop")) + 12));
		int playW = Math.max(54, rw - prevW - skipW - stopW - 12);
		int pxPlay = rx + prevW + 4;
		int pxSkip = pxPlay + playW + 4;
		int pxStop = pxSkip + skipW + 4;
		if (cur != null && Draw.inRect(mx, my, rx, by, prevW, btnH)) {
			controller.previous();
			return true;
		}
		if (cur != null && Draw.inRect(mx, my, pxPlay, by, playW, btnH)) {
			controller.togglePause();
			return true;
		}
		if (cur != null && Draw.inRect(mx, my, pxSkip, by, skipW, btnH)) {
			controller.skip();
			return true;
		}
		if (cur != null && Draw.inRect(mx, my, pxStop, by, stopW, btnH)) {
			controller.stop();
			return true;
		}
		RepeatMode loop = controller.queue().repeatMode();
		int loopW = Math.max(56, font.width(Draw.tr("soundsync.loop." + loop.id())) + 12);
		int autoW = Math.max(56, font.width(Draw.tr("soundsync.label.autoplay")) + 12);
		int slpX = rx + loopW + autoW + 8;
		if (Draw.inRect(mx, my, rx, sy, loopW, 18)) {
			controller.cycleLoop();
			return true;
		}
		if (Draw.inRect(mx, my, rx + loopW + 4, sy, autoW, 18)) {
			controller.toggleAutoplay();
			return true;
		}
		if (Draw.inRect(mx, my, slpX, sy, Math.max(48, rw - (slpX - rx)), 18)) {
			cycleSleep();
			return true;
		}
		int slX = rx + 74;
		int slW = Math.max(40, rw - 74);
		if (Draw.inRect(mx, my, slX, vy, slW, 14)) {
			draggingVol = true;
			applyVol(mx, slX, slW);
			return true;
		}
		int ey = Math.min(vy + 15, y + h - 20);
		if (controller.status() == PlaybackStatus.ERROR && cur != null
				&& Draw.inRect(mx, my, rx + rw - 46, ey + 2, 42, 15)) {
			controller.playTrackNow(cur);
			return true;
		}
		return false;
	}

	public boolean mouseDragged(double mx, double my, int x, int y, int w, int h) {
		int artSize = artSizeFor(w, h);
		int rx = x + artSize + 14;
		int rw = w - artSize - 14;
		Track cur = controller.queue().current();
		if (draggingSeek && cur != null && cur.isSeekable()) {
			applySeek(mx, rx, rw, cur.durationSec());
			return true;
		}
		if (draggingVol) {
			applyVol(mx, rx + 74, Math.max(40, rw - 74));
			return true;
		}
		return false;
	}

	public void mouseReleased() {
		draggingSeek = false;
		draggingVol = false;
	}

	private void applySeek(double mx, int rx, int rw, long durSec) {
		double ratio = Math.clamp((mx - rx) / Math.max(1, rw), 0.0, 1.0);
		controller.seek(ratio * durSec);
	}

	private void applyVol(double mx, int slX, int slW) {
		double ratio = Math.clamp((mx - slX) / Math.max(1, slW), 0.0, 1.0);
		controller.setVolume((int) Math.round(ratio * Math.max(100, controller.configManager().get().maxVolume)));
	}

	private void cycleSleep() {
		if (!controller.sleepTimer().isActive()) {
			controller.sleepTimer().setMinutes(15);
		} else if (controller.sleepTimer().isEndOfTrack()) {
			controller.sleepTimer().cancel();
		} else {
			long min = controller.sleepTimer().remainingSec() / 60;
			if (min <= 16) {
				controller.sleepTimer().setMinutes(30);
			} else if (min <= 31) {
				controller.sleepTimer().setMinutes(60);
			} else {
				controller.sleepTimer().setEndOfTrack();
			}
		}
	}
}

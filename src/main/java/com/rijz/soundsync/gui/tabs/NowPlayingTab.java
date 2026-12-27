package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.audio.SpectrumAnalyzer;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.config.VideoLayout;
import com.rijz.soundsync.config.VideoMode;
import com.rijz.soundsync.config.VideoQuality;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.PlaybackStatus;
import com.rijz.soundsync.core.RepeatMode;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
import com.rijz.soundsync.enrich.AlbumArt;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.gui.Dropdown;
import com.rijz.soundsync.gui.VideoEditorScreen;
import com.rijz.soundsync.gui.VideoMenus;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.playback.MusicPlayer;
import com.rijz.soundsync.video.VideoFrame;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;

public final class NowPlayingTab {
	private static final int MENU_LOOP = 1;
	private static final int MENU_SLEEP = 2;
	private static final int MENU_QUALITY = 3;

	private final MusicPlayer player;
	private final VideoOverlay videoOverlay;
	private final Screen parent;
	private final Font font;
	private final Dropdown dropdown = new Dropdown();
	private final float[] bars = new float[SpectrumAnalyzer.BAR_COUNT];
	private boolean draggingSeek;
	private boolean draggingVol;
	private int openMenu;

	public NowPlayingTab(MusicPlayer player, VideoOverlay videoOverlay, Screen parent, Font font) {
		this.player = player;
		this.videoOverlay = videoOverlay;
		this.parent = parent;
		this.font = font;
	}

	public boolean closeDropdown() {
		openMenu = 0;
		return dropdown.close();
	}

	public boolean scroll(double delta) {
		return dropdown.scroll(delta);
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

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, int screenW, int screenH,
			ThemeTokens theme, AlbumArt.ArtEntry art) {
		Settings cfg = player.config().get();
		Track cur = player.queue().current();
		VideoLayout vl = cfg.video;
		VideoFrame vf = vl.modeEnum().wantsGui() ? player.video().currentFrame() : null;

		if (player.isTheaterMode() && vl.modeEnum().wantsGui()) {
			renderTheater(g, x, y, w, h, mx, my, cfg, cur, vf, theme);
			if (dropdown.isOpen()) {
				dropdown.render(g, font, mx, my, theme);
			}
			return;
		}

		int artSize = artSizeFor(w, h);
		if (vf != null) {
			Draw.drawVideoFrame(g, vf, x, y + 2, artSize, artSize, vl.fitEnum(), 1.0, true, theme);
		} else {
			Draw.drawArt(g, art, x, y + 2, artSize, theme);
		}

		int vBtnY = y + artSize + 6;
		int halfW = (artSize - 4) / 2;
		boolean videoOn = vl.modeEnum().wantsGui();
		Draw.drawButton(g, font, x, vBtnY, halfW, 15,
				Draw.tr(videoOn ? "soundsync.video.short" : "soundsync.video.art"), false, videoOn,
				!dropdown.isOpen() && Draw.inRect(mx, my, x, vBtnY, halfW, 15), false, theme);
		Draw.drawButton(g, font, x + halfW + 4, vBtnY, artSize - halfW - 4, 15, Draw.tr("soundsync.video.expand"),
				false, false, !dropdown.isOpen() && Draw.inRect(mx, my, x + halfW + 4, vBtnY, artSize - halfW - 4, 15),
				!videoOn, theme);

		List<Track> upcoming = player.queue().upcoming();
		int ny = vBtnY + 20;
		g.text(font, Draw.tr("soundsync.label.up_next"), x, ny, theme.textMuted(), false);
		if (!upcoming.isEmpty()) {
			Track nxt = upcoming.get(0);
			g.text(font, Draw.trimToWidth(font, nxt.title(), artSize), x, ny + 10, theme.textSecondary(), false);
		} else {
			g.text(font, Draw.tr("soundsync.label.empty_queue"), x, ny + 10, theme.textMuted(), false);
		}

		int rx = x + artSize + 14;
		int rw = w - artSize - 14;
		if (rw < 120) {
			return;
		}

		int likeW = Math.max(40, font.width(Draw.tr(
				cur != null && player.library().isFavorite(cur) ? "soundsync.action.liked" : "soundsync.action.like"))
				+ 12);
		String title = cur == null
				? Draw.tr("soundsync.label.nothing_playing")
				: Draw.marqueeText(font, cur.title(), rw - likeW - 8, !cfg.reducedMotion && cfg.hud.marquee);
		g.text(font, title, rx, y + 2, theme.textPrimary(), false);

		String artist = cur == null ? "" : cur.displayArtist();
		if (cur != null && cur.fallbackFrom() == TrackSource.YOUTUBE) {
			artist = (artist.isEmpty() ? "" : artist + "  |  ") + Draw.tr("soundsync.label.fallback_sc");
		} else if (player.status() == PlaybackStatus.LOADING) {
			artist = Draw.tr("soundsync.label.loading");
		}
		g.text(font, Draw.trimToWidth(font, artist, rw - likeW - 8), rx, y + 14, theme.textSecondary(), false);

		if (cur != null) {
			boolean fav = player.library().isFavorite(cur);
			Draw.drawButton(g, font, rx + rw - likeW, y + 2, likeW, 18,
					Draw.tr(fav ? "soundsync.action.liked" : "soundsync.action.like"), false, fav,
					!dropdown.isOpen() && Draw.inRect(mx, my, rx + rw - likeW, y + 2, likeW, 18), false, theme);
		}

		int[] ys = rowYs(y, h);
		int specY = ys[0];
		int specH = ys[1];
		int seekY = ys[2];
		int by = ys[3];
		int sy = ys[4];
		int vy = ys[5];
		int btnH = h < 180 ? 20 : 22;

		player.audio().analyzer().snapshot(bars);
		Draw.drawSpectrum(g, bars, rx, specY, rw, specH, theme.accent(), theme.raised());

		double pos = player.audio().positionSec();
		double dur = cur == null ? 0.0 : cur.durationSec();
		boolean hovSeek = !dropdown.isOpen() && Draw.inRect(mx, my, rx, seekY, rw, 12);
		Draw.drawSeekBar(g, rx, seekY, rw, 10, pos, dur, player.currentSegments(), theme, hovSeek || draggingSeek);

		String tLeft = Formatters.formatDuration((long) pos);
		String tRight = cur != null && cur.live()
				? Draw.tr("soundsync.label.live")
				: Formatters.formatDuration((long) dur);
		g.text(font, tLeft, rx, seekY + 11, theme.textMuted(), false);
		g.text(font, tRight, rx + rw - Draw.inkWidth(font, tRight), seekY + 11, theme.textMuted(), false);
		if (player.canUndoSkip()) {
			int uw = Math.max(58, font.width(Draw.tr("soundsync.action.undo_skip")) + 10);
			int ux = rx + (rw - uw) / 2;
			Draw.drawButton(g, font, ux, seekY + 9, uw, 14, Draw.tr("soundsync.action.undo_skip"), false, false,
					!dropdown.isOpen() && Draw.inRect(mx, my, ux, seekY + 9, uw, 14), false, theme);
		}

		boolean playing = player.status() == PlaybackStatus.PLAYING;
		int prevW = Math.max(48, Math.min(60, font.width(Draw.tr("soundsync.action.previous")) + 12));
		int skipW = Math.max(40, Math.min(54, font.width(Draw.tr("soundsync.action.skip")) + 12));
		int stopW = Math.max(40, Math.min(54, font.width(Draw.tr("soundsync.action.stop")) + 12));
		int playW = Math.max(54, rw - prevW - skipW - stopW - 12);
		Draw.drawButton(g, font, rx, by, prevW, btnH, Draw.tr("soundsync.action.previous"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, rx, by, prevW, btnH), cur == null, theme);
		int pxPlay = rx + prevW + 4;
		Draw.drawButton(g, font, pxPlay, by, playW, btnH,
				Draw.tr(playing ? "soundsync.action.pause" : "soundsync.action.play"), true, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, pxPlay, by, playW, btnH), cur == null, theme);
		int pxSkip = pxPlay + playW + 4;
		Draw.drawButton(g, font, pxSkip, by, skipW, btnH, Draw.tr("soundsync.action.skip"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, pxSkip, by, skipW, btnH), cur == null, theme);
		int pxStop = pxSkip + skipW + 4;
		Draw.drawButton(g, font, pxStop, by, stopW, btnH, Draw.tr("soundsync.action.stop"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, pxStop, by, stopW, btnH), cur == null, theme);

		RepeatMode loop = player.queue().repeatMode();
		String loopLbl = Draw.tr("soundsync.loop." + loop.id());
		int loopW = Math.max(70, Draw.inkWidth(font, loopLbl) + 22);
		int autoW = Math.max(56, font.width(Draw.tr("soundsync.label.autoplay")) + 12);
		boolean loopOpen = dropdown.isOpen() && openMenu == MENU_LOOP;
		Dropdown.drawTrigger(g, font, rx, sy, loopW, 18, loopLbl, loop != RepeatMode.OFF || loopOpen, loopOpen,
				!dropdown.isOpen() && Draw.inRect(mx, my, rx, sy, loopW, 18), theme);
		Draw.drawButton(g, font, rx + loopW + 4, sy, autoW, 18, Draw.tr("soundsync.label.autoplay"), false,
				cfg.autoplay, !dropdown.isOpen() && Draw.inRect(mx, my, rx + loopW + 4, sy, autoW, 18), false, theme);

		String sleepLbl = sleepLabel();
		int slpX = rx + loopW + autoW + 8;
		int slpW = Math.max(58, rw - (slpX - rx));
		boolean sleepOpen = dropdown.isOpen() && openMenu == MENU_SLEEP;
		Dropdown.drawTrigger(g, font, slpX, sy, slpW, 18, sleepLbl, player.sleepTimer().isActive() || sleepOpen,
				sleepOpen, !dropdown.isOpen() && Draw.inRect(mx, my, slpX, sy, slpW, 18), theme);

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

		if (player.status() == PlaybackStatus.ERROR && player.lastErrorKey() != null) {
			int ey = Math.min(vy + 15, y + h - 20);
			String err = Draw.tr(player.lastErrorKey());
			Draw.fillCard(g, rx, ey, rw, 19, theme.raised(), theme.danger());
			g.text(font, Draw.trimToWidth(font, err, rw - 58), rx + 6, Draw.centerTextY(ey, 19), theme.danger(), false);
			Draw.drawButton(g, font, rx + rw - 46, ey + 2, 42, 15, Draw.tr("soundsync.action.retry"), false, false,
					!dropdown.isOpen() && Draw.inRect(mx, my, rx + rw - 46, ey + 2, 42, 15), false, theme);
		}

		if (dropdown.isOpen()) {
			dropdown.render(g, font, mx, my, theme);
		}
	}

	private void renderTheater(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, Settings cfg,
			Track cur, VideoFrame vf, ThemeTokens theme) {
		int ctrlH = 22;
		int vidH = Math.max(60, h - ctrlH - 12);
		Draw.drawVideoFrame(g, vf, x, y, w, vidH, cfg.video.fitEnum(), 1.0, true, theme);
		if (vf == null) {
			String msg = cur == null ? Draw.tr("soundsync.label.nothing_playing") : Draw.tr("soundsync.label.loading");
			g.text(font, msg, Draw.centerTextX(font, x, w, msg), Draw.centerTextY(y, vidH), theme.textMuted(), false);
		}

		int seekY = y + vidH + 2;
		double pos = player.audio().positionSec();
		double dur = cur == null ? 0.0 : cur.durationSec();
		Draw.drawSeekBar(g, x, seekY, w, 8, pos, dur, player.currentSegments(), theme,
				!dropdown.isOpen() && Draw.inRect(mx, my, x, seekY, w, 10));

		int by = seekY + 10;
		boolean playing = player.status() == PlaybackStatus.PLAYING;
		int[] tw = theaterWidths(playing);
		int bx = x;
		Draw.drawButton(g, font, bx, by, tw[0], 18, Draw.tr("soundsync.action.previous"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, bx, by, tw[0], 18), cur == null, theme);
		bx += tw[0] + 4;
		Draw.drawButton(g, font, bx, by, tw[1], 18,
				Draw.tr(playing ? "soundsync.action.pause" : "soundsync.action.play"), true, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, bx, by, tw[1], 18), cur == null, theme);
		bx += tw[1] + 4;
		Draw.drawButton(g, font, bx, by, tw[2], 18, Draw.tr("soundsync.action.skip"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, bx, by, tw[2], 18), cur == null, theme);
		bx += tw[2] + 4;

		String qLbl = player.videoQualityReadout();
		int qW = Math.clamp(Draw.inkWidth(font, qLbl) + 22, 62, 128);
		boolean qOpen = dropdown.isOpen() && openMenu == MENU_QUALITY;
		Dropdown.drawTrigger(g, font, bx, by, qW, 18, qLbl, qOpen, qOpen,
				!dropdown.isOpen() && Draw.inRect(mx, my, bx, by, qW, 18), theme);

		int rx = x + w;
		rx -= tw[5];
		Draw.drawButton(g, font, rx, by, tw[5], 18, Draw.tr("soundsync.video.shrink"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, rx, by, tw[5], 18), false, theme);
		rx -= tw[4] + 4;
		Draw.drawButton(g, font, rx, by, tw[4], 18, Draw.tr("soundsync.video.popout"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, rx, by, tw[4], 18), false, theme);
		rx -= tw[3] + 4;
		Draw.drawButton(g, font, rx, by, tw[3], 18, Draw.tr("soundsync.video.edit_short"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, rx, by, tw[3], 18), false, theme);
	}

	private int[] theaterWidths(boolean playing) {
		int prevW = Math.max(48, Draw.inkWidth(font, Draw.tr("soundsync.action.previous")) + 12);
		int playW = Math.max(48,
				Draw.inkWidth(font, Draw.tr(playing ? "soundsync.action.pause" : "soundsync.action.play")) + 12);
		int skipW = Math.max(38, Draw.inkWidth(font, Draw.tr("soundsync.action.skip")) + 12);
		int editW = Math.max(40, Draw.inkWidth(font, Draw.tr("soundsync.video.edit_short")) + 12);
		int popW = Math.max(48, Draw.inkWidth(font, Draw.tr("soundsync.video.popout")) + 12);
		int shrinkW = Math.max(46, Draw.inkWidth(font, Draw.tr("soundsync.video.shrink")) + 12);
		return new int[]{prevW, playW, skipW, editW, popW, shrinkW};
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h, int screenW, int screenH) {
		if (dropdown.isOpen()) {
			boolean handled = dropdown.mouseClicked(mx, my);
			if (!dropdown.isOpen()) {
				openMenu = 0;
			}
			if (handled) {
				return true;
			}
		}

		Settings cfg = player.config().get();
		VideoLayout vl = cfg.video;
		Track cur = player.queue().current();

		if (player.isTheaterMode() && vl.modeEnum().wantsGui()) {
			return theaterClicked(mx, my, x, y, w, h, screenW, screenH, vl, cur);
		}

		int artSize = artSizeFor(w, h);
		int vBtnY = y + artSize + 6;
		int halfW = (artSize - 4) / 2;
		if (Draw.inRect(mx, my, x, vBtnY, halfW, 15)) {
			VideoMode m = vl.modeEnum();
			if (m.wantsGui()) {
				player.setVideoMode(m == VideoMode.BOTH ? VideoMode.HUD : VideoMode.OFF);
			} else {
				player.setVideoMode(m == VideoMode.HUD ? VideoMode.BOTH : VideoMode.GUI);
			}
			return true;
		}
		if (vl.modeEnum().wantsGui() && Draw.inRect(mx, my, x + halfW + 4, vBtnY, artSize - halfW - 4, 15)) {
			player.setTheaterMode(true);
			return true;
		}

		int rx = x + artSize + 14;
		int rw = w - artSize - 14;
		int[] ys = rowYs(y, h);
		int seekY = ys[2];
		int by = ys[3];
		int sy = ys[4];
		int vy = ys[5];
		int btnH = h < 180 ? 20 : 22;
		int likeW = Math.max(40, font.width(Draw.tr(
				cur != null && player.library().isFavorite(cur) ? "soundsync.action.liked" : "soundsync.action.like"))
				+ 12);

		if (cur != null && Draw.inRect(mx, my, rx + rw - likeW, y + 2, likeW, 18)) {
			player.library().toggleFavorite(cur);
			return true;
		}
		if (cur != null && cur.isSeekable() && Draw.inRect(mx, my, rx, seekY, rw, 12)) {
			draggingSeek = true;
			applySeek(mx, rx, rw, cur.durationSec());
			return true;
		}
		int uw = Math.max(58, font.width(Draw.tr("soundsync.action.undo_skip")) + 10);
		if (player.canUndoSkip() && Draw.inRect(mx, my, rx + (rw - uw) / 2, seekY + 9, uw, 14)) {
			player.undoLastSkip();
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
			player.previous();
			return true;
		}
		if (cur != null && Draw.inRect(mx, my, pxPlay, by, playW, btnH)) {
			player.togglePause();
			return true;
		}
		if (cur != null && Draw.inRect(mx, my, pxSkip, by, skipW, btnH)) {
			player.skip();
			return true;
		}
		if (cur != null && Draw.inRect(mx, my, pxStop, by, stopW, btnH)) {
			player.stop();
			return true;
		}

		RepeatMode loop = player.queue().repeatMode();
		int loopW = Math.max(70, Draw.inkWidth(font, Draw.tr("soundsync.loop." + loop.id())) + 22);
		int autoW = Math.max(56, font.width(Draw.tr("soundsync.label.autoplay")) + 12);
		int slpX = rx + loopW + autoW + 8;
		int slpW = Math.max(58, rw - (slpX - rx));
		if (Draw.inRect(mx, my, rx, sy, loopW, 18)) {
			openMenu = MENU_LOOP;
			List<Dropdown.Item> items = List.of(
					new Dropdown.Item(RepeatMode.OFF.id(), Draw.tr("soundsync.loop.off"), "", loop == RepeatMode.OFF,
							false),
					new Dropdown.Item(RepeatMode.TRACK.id(), Draw.tr("soundsync.loop.track"), "",
							loop == RepeatMode.TRACK, false),
					new Dropdown.Item(RepeatMode.QUEUE.id(), Draw.tr("soundsync.loop.queue"), "",
							loop == RepeatMode.QUEUE, false));
			dropdown.openList(rx, sy, Math.max(loopW, 96), 18, screenW, screenH, 1, 4, false, items, id -> {
				player.setLoop(RepeatMode.fromId(id));
				openMenu = 0;
			});
			return true;
		}
		if (Draw.inRect(mx, my, rx + loopW + 4, sy, autoW, 18)) {
			player.toggleAutoplay();
			return true;
		}
		if (Draw.inRect(mx, my, slpX, sy, slpW, 18)) {
			openMenu = MENU_SLEEP;
			boolean off = !player.sleepTimer().isActive();
			boolean eot = player.sleepTimer().isEndOfTrack();
			List<Dropdown.Item> items = new ArrayList<>();
			items.add(new Dropdown.Item("off", Draw.tr("soundsync.label.sleep_off"), "", off, false));
			for (int mins : new int[]{15, 30, 45, 60, 90}) {
				items.add(new Dropdown.Item(String.valueOf(mins), Draw.tr("soundsync.label.sleep_min", mins), "", false,
						false));
			}
			items.add(new Dropdown.Item("track", Draw.tr("soundsync.label.sleep_track"), "", eot, false));
			dropdown.openList(slpX, sy, Math.max(slpW, 112), 18, screenW, screenH, 1, 7, false, items, id -> {
				if ("off".equals(id)) {
					player.sleepTimer().cancel();
				} else if ("track".equals(id)) {
					player.sleepTimer().setEndOfTrack();
				} else {
					player.sleepTimer().setMinutes(Integer.parseInt(id));
				}
				openMenu = 0;
			});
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
		if (player.status() == PlaybackStatus.ERROR && cur != null
				&& Draw.inRect(mx, my, rx + rw - 46, ey + 2, 42, 15)) {
			player.playTrackNow(cur);
			return true;
		}
		return false;
	}

	private boolean theaterClicked(double mx, double my, int x, int y, int w, int h, int screenW, int screenH,
			VideoLayout vl, Track cur) {
		int ctrlH = 22;
		int vidH = Math.max(60, h - ctrlH - 12);
		int seekY = y + vidH + 2;
		if (cur != null && cur.isSeekable() && Draw.inRect(mx, my, x, seekY, w, 10)) {
			draggingSeek = true;
			applySeek(mx, x, w, cur.durationSec());
			return true;
		}
		int by = seekY + 10;
		int[] tw = theaterWidths(player.status() == PlaybackStatus.PLAYING);
		int bx = x;
		if (cur != null && Draw.inRect(mx, my, bx, by, tw[0], 18)) {
			player.previous();
			return true;
		}
		bx += tw[0] + 4;
		if (cur != null && Draw.inRect(mx, my, bx, by, tw[1], 18)) {
			player.togglePause();
			return true;
		}
		bx += tw[1] + 4;
		if (cur != null && Draw.inRect(mx, my, bx, by, tw[2], 18)) {
			player.skip();
			return true;
		}
		bx += tw[2] + 4;
		String qLbl = player.videoQualityReadout();
		int qW = Math.clamp(Draw.inkWidth(font, qLbl) + 22, 62, 128);
		if (Draw.inRect(mx, my, bx, by, qW, 18)) {
			openMenu = MENU_QUALITY;
			dropdown.openList(bx, by, Math.max(qW, 156), 18, screenW, screenH, 1, 8, false,
					VideoMenus.qualityItems(vl, player), id -> {
						vl.quality = VideoQuality.fromId(id).id();
						player.config().save();
						player.reloadVideoNow();
						openMenu = 0;
					});
			return true;
		}
		int rx = x + w;
		rx -= tw[5];
		if (Draw.inRect(mx, my, rx, by, tw[5], 18)) {
			player.setTheaterMode(false);
			return true;
		}
		rx -= tw[4] + 4;
		if (Draw.inRect(mx, my, rx, by, tw[4], 18)) {
			player.setTheaterMode(false);
			player.setVideoMode(VideoMode.HUD);
			if (Minecraft.getInstance() != null) {
				Minecraft.getInstance().gui.setScreen(null);
			}
			return true;
		}
		rx -= tw[3] + 4;
		if (Draw.inRect(mx, my, rx, by, tw[3], 18)) {
			Minecraft.getInstance().gui.setScreen(new VideoEditorScreen(player, videoOverlay, parent));
			return true;
		}
		return false;
	}

	public boolean mouseDragged(double mx, double my, int x, int y, int w, int h) {
		if (dropdown.isOpen()) {
			return false;
		}
		Track cur = player.queue().current();
		if (player.isTheaterMode() && player.config().get().video.modeEnum().wantsGui()) {
			if (draggingSeek && cur != null && cur.isSeekable()) {
				applySeek(mx, x, w, cur.durationSec());
				return true;
			}
			return false;
		}
		int artSize = artSizeFor(w, h);
		int rx = x + artSize + 14;
		int rw = w - artSize - 14;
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

	private String sleepLabel() {
		if (player.sleepTimer().isEndOfTrack()) {
			return Draw.tr("soundsync.label.sleep_track");
		}
		if (player.sleepTimer().isActive()) {
			return Draw.tr("soundsync.label.sleep_min", Math.max(1, player.sleepTimer().remainingSec() / 60));
		}
		return Draw.tr("soundsync.label.sleep") + ": " + Draw.tr("soundsync.label.sleep_off");
	}

	private void applySeek(double mx, int rx, int rw, long durSec) {
		double ratio = Math.clamp((mx - rx) / Math.max(1, rw), 0.0, 1.0);
		player.seek(ratio * durSec);
	}

	private void applyVol(double mx, int slX, int slW) {
		double ratio = Math.clamp((mx - slX) / Math.max(1, slW), 0.0, 1.0);
		player.setVolume((int) Math.round(ratio * Math.max(100, player.config().get().maxVolume)));
	}
}

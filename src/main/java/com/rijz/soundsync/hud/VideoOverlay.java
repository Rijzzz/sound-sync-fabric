package com.rijz.soundsync.hud;

import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.config.VideoLayout;
import com.rijz.soundsync.config.VideoMode;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.gui.MusicScreen;
import com.rijz.soundsync.gui.VideoEditorScreen;
import com.rijz.soundsync.playback.MusicPlayer;
import com.rijz.soundsync.video.VideoFrame;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class VideoOverlay {
	private final MusicPlayer player;

	public VideoOverlay(MusicPlayer player) {
		this.player = player;
	}

	public void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.font == null || mc.gui == null) {
			return;
		}
		if (mc.gui.screen() instanceof VideoEditorScreen) {
			return;
		}
		Settings cfg = player.config().get();
		VideoLayout vl = cfg.video;
		VideoMode mode = vl.modeEnum();
		if (mode == VideoMode.OFF || !player.video().hasFrame()) {
			return;
		}
		boolean inMusicGui = mc.gui.screen() instanceof MusicScreen;
		boolean showPopOut = mode == VideoMode.GUI && vl.popOutOnClose && !inMusicGui;
		if (!mode.wantsHud() && !showPopOut) {
			return;
		}
		if (inMusicGui && mode == VideoMode.BOTH) {
			return;
		}
		if (mc.gui.screen() != null && !inMusicGui && !vl.showOverMenus) {
			return;
		}
		renderBox(g, mc.font, g.guiWidth(), g.guiHeight(), vl, cfg, player.queue().current(),
				player.video().currentFrame(), false);
	}

	public void renderBox(GuiGraphicsExtractor g, Font font, int screenW, int screenH, VideoLayout vl, Settings cfg,
			Track track, VideoFrame frame, boolean preview) {
		double aspect = frame != null ? frame.aspect() : player.video().sourceAspect();
		int[] r = vl.resolveRect(screenW, screenH, aspect);
		int x = r[0];
		int y = r[1];
		int w = r[2];
		int h = r[3];
		ThemeTokens theme = ThemeTokens.of(cfg.themePreset(), false, 0);

		Draw.drawVideoFrame(g, frame, x, y, w, h, vl.fitEnum(), vl.opacity, vl.showBorder, theme);
		if (frame == null && preview) {
			Draw.fillCard(g, x, y, w, h, ThemeTokens.withAlpha(theme.surface(), (float) vl.opacity),
					vl.showBorder ? theme.borderStrong() : 0);
			String lbl = Draw.tr("soundsync.video.preview");
			g.text(font, Draw.trimToWidth(font, lbl, w - 12), Draw.centerTextX(font, x, w, lbl),
					Draw.centerTextY(y, h) - 6, theme.textPrimary(), false);
			String dims = w + "x" + h;
			g.text(font, dims, Draw.centerTextX(font, x, w, dims), Draw.centerTextY(y, h) + 6, theme.textMuted(),
					false);
		}
		if (vl.showTitle && (track != null || preview)) {
			int barH = 14;
			int by = y + h - barH;
			int barBg = ThemeTokens.withAlpha(0xFF0E0F12, (float) (vl.opacity * 0.78));
			g.fill(x + 1, by, x + w - 1, y + h - 1, barBg);
			String title = track != null ? track.title() : Draw.tr("soundsync.video.preview");
			String q = player.videoQualityReadout();
			int qw = Draw.inkWidth(font, q) + 8;
			g.text(font, Draw.trimToWidth(font, title, Math.max(16, w - qw - 8)), x + 5, Draw.centerTextY(by, barH),
					theme.textPrimary(), false);
			if (w >= qw + 48) {
				g.text(font, q, x + w - 5 - Draw.inkWidth(font, q), Draw.centerTextY(by, barH), theme.accent(), false);
			}
			if (track != null && track.durationSec() > 0) {
				double ratio = Math.clamp(player.audio().positionSec() / track.durationSec(), 0.0, 1.0);
				int pw = (int) Math.round((w - 2) * ratio);
				g.fill(x + 1, y + h - 2, x + 1 + pw, y + h - 1, theme.accent());
			}
		}
	}
}

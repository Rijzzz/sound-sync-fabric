package com.rijz.soundsync.gui;

import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.PlaybackStatus;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.playback.MusicPlayer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class MiniBarScreen extends Screen {
	private final MusicPlayer player;
	private final HudOverlay hud;
	private final VideoOverlay videoOverlay;
	private EditBox searchBox;
	private int px;
	private int py;
	private int pw = 340;
	private final int ph = 72;

	public MiniBarScreen(MusicPlayer player, HudOverlay hud, VideoOverlay videoOverlay) {
		super(Component.translatable("soundsync.name"));
		this.player = player;
		this.hud = hud;
		this.videoOverlay = videoOverlay;
	}

	@Override
	protected void init() {
		pw = Math.min(340, Math.max(296, width - 16));
		px = (width - pw) / 2;
		py = height - ph - 36;
		searchBox = new EditBox(font, px + 8, py + 8, pw - 72, 18,
				Component.translatable("soundsync.label.search_hint"));
		searchBox.setHint(Component.translatable("soundsync.label.search_hint"));
		searchBox.setMaxLength(500);
		addRenderableWidget(searchBox);
		setInitialFocus(searchBox);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		Settings cfg = player.config().get();
		ThemeTokens theme = ThemeTokens.of(cfg.themePreset(), false, 0);

		Draw.fillCard(g, px, py, pw, ph, theme.surface(), theme.borderStrong());
		// redraw above panel fill
		searchBox.extractWidgetRenderState(g, mouseX, mouseY, delta);

		int playBtnX = px + pw - 58;
		Draw.drawButton(g, font, playBtnX, py + 8, 50, 18, Draw.tr("soundsync.action.play"), false, false,
				Draw.inRect(mouseX, mouseY, playBtnX, py + 8, 50, 18), false, theme);

		Track cur = player.queue().current();
		String title = cur == null ? Draw.tr("soundsync.label.nothing_playing") : cur.title();
		String time = cur == null
				? "0:00"
				: (cur.live()
						? Draw.tr("soundsync.label.live")
						: Formatters.formatDuration((long) player.audio().positionSec()));
		g.text(font, Draw.trimToWidth(font, title, pw - 64), px + 8, py + 32, theme.textPrimary(), false);
		g.text(font, time, px + pw - 8 - Draw.inkWidth(font, time), py + 32, theme.textMuted(), false);

		int by = py + 46;
		boolean playing = player.status() == PlaybackStatus.PLAYING;
		int prevW = Math.max(48, font.width(Draw.tr("soundsync.action.previous")) + 12);
		int playW = Math.max(54,
				font.width(Draw.tr(playing ? "soundsync.action.pause" : "soundsync.action.play")) + 14);
		int skipW = Math.max(40, font.width(Draw.tr("soundsync.action.skip")) + 12);
		int stopW = Math.max(40, font.width(Draw.tr("soundsync.action.stop")) + 12);
		int openW = Math.max(66, font.width(Draw.tr("soundsync.tab.now_playing")) + 12);
		int bx = px + 8;
		Draw.drawButton(g, font, bx, by, prevW, 18, Draw.tr("soundsync.action.previous"), false, false,
				Draw.inRect(mouseX, mouseY, bx, by, prevW, 18), false, theme);
		bx += prevW + 4;
		Draw.drawButton(g, font, bx, by, playW, 18,
				Draw.tr(playing ? "soundsync.action.pause" : "soundsync.action.play"), true, false,
				Draw.inRect(mouseX, mouseY, bx, by, playW, 18), false, theme);
		bx += playW + 4;
		Draw.drawButton(g, font, bx, by, skipW, 18, Draw.tr("soundsync.action.skip"), false, false,
				Draw.inRect(mouseX, mouseY, bx, by, skipW, 18), false, theme);
		bx += skipW + 4;
		Draw.drawButton(g, font, bx, by, stopW, 18, Draw.tr("soundsync.action.stop"), false, false,
				Draw.inRect(mouseX, mouseY, bx, by, stopW, 18), false, theme);
		Draw.drawButton(g, font, px + pw - openW - 8, by, openW, 18, Draw.tr("soundsync.tab.now_playing"), false, false,
				Draw.inRect(mouseX, mouseY, px + pw - openW - 8, by, openW, 18), false, theme);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (Draw.inRect(mx, my, px + pw - 58, py + 8, 50, 18)) {
			submitSearch();
			return true;
		}
		int by = py + 46;
		boolean playing = player.status() == PlaybackStatus.PLAYING;
		int prevW = Math.max(48, font.width(Draw.tr("soundsync.action.previous")) + 12);
		int playW = Math.max(54,
				font.width(Draw.tr(playing ? "soundsync.action.pause" : "soundsync.action.play")) + 14);
		int skipW = Math.max(40, font.width(Draw.tr("soundsync.action.skip")) + 12);
		int stopW = Math.max(40, font.width(Draw.tr("soundsync.action.stop")) + 12);
		int openW = Math.max(66, font.width(Draw.tr("soundsync.tab.now_playing")) + 12);
		int bx = px + 8;
		if (Draw.inRect(mx, my, bx, by, prevW, 18)) {
			player.previous();
			return true;
		}
		bx += prevW + 4;
		if (Draw.inRect(mx, my, bx, by, playW, 18)) {
			player.togglePause();
			return true;
		}
		bx += playW + 4;
		if (Draw.inRect(mx, my, bx, by, skipW, 18)) {
			player.skip();
			return true;
		}
		bx += skipW + 4;
		if (Draw.inRect(mx, my, bx, by, stopW, 18)) {
			player.stop();
			return true;
		}
		if (Draw.inRect(mx, my, px + pw - openW - 8, by, openW, 18)) {
			if (minecraft != null) {
				minecraft.gui.setScreen(new MusicScreen(player, hud, videoOverlay, 0));
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if ((event.key() == 257 || event.key() == 335) && searchBox.isFocused()) {
			submitSearch();
			return true;
		}
		return super.keyPressed(event);
	}

	private void submitSearch() {
		String q = searchBox.getValue().trim();
		if (!q.isEmpty()) {
			player.playQueryAsync(q, false);
			searchBox.setValue("");
			onClose();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

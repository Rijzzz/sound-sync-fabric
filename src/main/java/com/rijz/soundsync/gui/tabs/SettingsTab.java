package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.gui.HudEditorScreen;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SettingsTab {
	private final MusicController controller;
	private final HudOverlay hud;
	private final Screen parent;
	private final Font font;

	private final EditBox proxyBox;
	private final EditBox cookiesBox;
	private final EditBox poTokenBox;
	private final EditBox ytDlpBox;
	private final EditBox ffmpegBox;
	private final EditBox localDirBox;

	private int section;
	private int scrollOffset;
	private boolean visible;

	public SettingsTab(MusicController controller, HudOverlay hud, Screen parent, Font font, int x, int y, int w) {
		this.controller = controller;
		this.hud = hud;
		this.parent = parent;
		this.font = font;
		Settings cfg = controller.configManager().get();
		int bw = Math.max(120, w - 150);
		proxyBox = makeBox(x + 146, y + 70, bw, 16, cfg.proxyUrl, "soundsync.settings.proxy_url");
		cookiesBox = makeBox(x + 146, y + 26, bw, 15, cfg.cookiesFile, "soundsync.settings.cookies_file");
		poTokenBox = makeBox(x + 146, y + 44, bw, 15, cfg.youtubePoToken, "soundsync.settings.po_token");
		ytDlpBox = makeBox(x + 146, y + 62, bw, 15, cfg.ytDlpPath, "soundsync.settings.ytdlp_path");
		ffmpegBox = makeBox(x + 146, y + 80, bw, 15, cfg.ffmpegPath, "soundsync.settings.ffmpeg_path");
		localDirBox = makeBox(x + 146, y + 98, bw, 15, cfg.localMusicDir, "soundsync.settings.local_dir");
	}

	public EditBox proxyBox() {
		return proxyBox;
	}

	public EditBox cookiesBox() {
		return cookiesBox;
	}

	public EditBox poTokenBox() {
		return poTokenBox;
	}

	public EditBox ytDlpBox() {
		return ytDlpBox;
	}

	public EditBox ffmpegBox() {
		return ffmpegBox;
	}

	public EditBox localDirBox() {
		return localDirBox;
	}

	public void setVisible(boolean value) {
		this.visible = value;
		syncBoxes();
	}

	private static final String[] SECTION_KEYS = {"soundsync.settings.section.ui", "soundsync.settings.section.hud",
			"soundsync.settings.section.privacy", "soundsync.settings.section.tools"};

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, float delta,
			ThemeTokens theme) {
		int sx = x;
		for (int i = 0; i < SECTION_KEYS.length; i++) {
			String lbl = Draw.tr(SECTION_KEYS[i]);
			int sw = font.width(lbl) + 12;
			Draw.drawButton(g, font, sx, y + 2, sw, 18, lbl, false, i == section,
					Draw.inRect(mx, my, sx, y + 2, sw, 18), false, theme);
			sx += sw + 4;
		}
		Draw.drawButton(g, font, x + w - 52, y + 2, 52, 18, Draw.tr("soundsync.action.save"), true, false,
				Draw.inRect(mx, my, x + w - 52, y + 2, 52, 18), false, theme);

		int ry = y + 28;
		Settings cfg = controller.configManager().get();

		if (section == 0) {
			List<RowItem> rows = List.of(toggleRow("soundsync.settings.theme", Draw.tr(cfg.themePreset().langKey())),
					toggleRow("soundsync.settings.dynamic_accent", onOff(cfg.dynamicAccent)),
					toggleRow("soundsync.settings.gui_scale", String.format(Locale.ROOT, "%.1fx", cfg.guiScale)),
					toggleRow("soundsync.settings.reduced_motion", onOff(cfg.reducedMotion)),
					toggleRow("soundsync.settings.duck_vanilla", onOff(cfg.duckVanillaMusic)),
					toggleRow("soundsync.settings.restore_session", onOff(cfg.restoreSessionOnLaunch)),
					toggleRow("soundsync.settings.fallback_sc", onOff(cfg.youtubeFallback)),
					toggleRow("soundsync.settings.max_vol", cfg.maxVolume + "%"),
					toggleRow("soundsync.settings.music_alias", onOff(cfg.enableMusicAlias)));
			drawRows(g, rows, x, ry, w, h - 30, mx, my, theme);
		} else if (section == 1) {
			List<RowItem> rows = List.of(toggleRow("soundsync.settings.hud_enabled", onOff(cfg.hud.enabled)),
					toggleRow("soundsync.settings.hud_style", Draw.tr(cfg.hud.styleEnum().langKey())),
					toggleRow("soundsync.settings.hud_anchor", Draw.tr(cfg.hud.anchorEnum().langKey())),
					toggleRow("soundsync.settings.hud_scale", String.format(Locale.ROOT, "%.2fx", cfg.hud.scale)),
					toggleRow("soundsync.settings.hud_opacity", Math.round(cfg.hud.opacity * 100) + "%"),
					toggleRow("soundsync.settings.hud_art", onOff(cfg.hud.showArt)),
					toggleRow("soundsync.settings.hud_progress", onOff(cfg.hud.showProgress)),
					toggleRow("soundsync.settings.hud_visualizer", onOff(cfg.hud.showVisualizer)),
					toggleRow("soundsync.settings.hud_next", onOff(cfg.hud.showNextTrack)),
					toggleRow("soundsync.settings.hud_only_playing", onOff(cfg.hud.showOnlyWhenPlaying)),
					toggleRow("soundsync.settings.hud_toasts", onOff(cfg.hud.showToasts)),
					new RowItem(Draw.tr("soundsync.action.edit_hud"), Draw.tr("soundsync.action.edit_hud")));
			drawRows(g, rows, x, ry, w, h - 30, mx, my, theme);
		} else if (section == 2) {
			List<RowItem> rows = List.of(toggleRow("soundsync.settings.offline", onOff(cfg.offlineMode)),
					toggleRow("soundsync.settings.strict_proxy", onOff(cfg.strictProxy)));
			drawRows(g, rows, x, ry, w, 40, mx, my, theme);
			g.text(font, Draw.trimToWidth(font, Draw.tr("soundsync.settings.proxy_url"), 140), x, y + 74,
					theme.textSecondary(), false);
			int py = y + 92;
			List<RowItem> more = List.of(toggleRow("soundsync.settings.autocomplete", onOff(cfg.enableAutocomplete)),
					toggleRow("soundsync.settings.lyrics", onOff(cfg.enableLyrics)),
					toggleRow("soundsync.settings.sponsorblock", onOff(cfg.enableSponsorBlock)),
					toggleRow("soundsync.settings.remote_art", onOff(cfg.enableRemoteArt)),
					toggleRow("soundsync.settings.auto_update", onOff(cfg.autoUpdateYtDlp)));
			drawRows(g, more, x, py, w, h - (py - y), mx, my, theme);
		} else {
			g.text(font, Draw.trimToWidth(font, Draw.tr("soundsync.settings.cookies_file"), 140), x, y + 29,
					theme.textSecondary(), false);
			g.text(font, Draw.trimToWidth(font, Draw.tr("soundsync.settings.po_token"), 140), x, y + 47,
					theme.textSecondary(), false);
			g.text(font, Draw.trimToWidth(font, Draw.tr("soundsync.settings.ytdlp_path"), 140), x, y + 65,
					theme.textSecondary(), false);
			g.text(font, Draw.trimToWidth(font, Draw.tr("soundsync.settings.ffmpeg_path"), 140), x, y + 83,
					theme.textSecondary(), false);
			g.text(font, Draw.trimToWidth(font, Draw.tr("soundsync.settings.local_dir"), 140), x, y + 101,
					theme.textSecondary(), false);

			int dy = y + 118;
			String yt = controller.binaries().ytDlpVersion() != null
					? controller.binaries().ytDlpVersion()
					: Draw.tr("soundsync.diag.missing");
			String ff = controller.binaries().ffmpegBinary() != null
					? Draw.tr("soundsync.diag.ready")
					: Draw.tr("soundsync.diag.missing");
			String js = controller.binaries().jsRuntime() != null
					? controller.binaries().jsRuntime().name()
					: Draw.tr("soundsync.diag.missing");
			String diagLine = Draw.tr("soundsync.diag.ytdlp") + ": " + yt + "  |  " + Draw.tr("soundsync.diag.ffmpeg")
					+ ": " + ff + "  |  " + Draw.tr("soundsync.diag.js") + ": " + js;
			g.text(font, Draw.trimToWidth(font, diagLine, w), x, dy, theme.textMuted(), false);
			int refreshW = Math.max(76, font.width(Draw.tr("soundsync.action.refresh_bins")) + 12);
			int updateW = Math.max(82, font.width(Draw.tr("soundsync.action.update_ytdlp")) + 12);
			Draw.drawButton(g, font, x, dy + 14, refreshW, 18, Draw.tr("soundsync.action.refresh_bins"), false, false,
					Draw.inRect(mx, my, x, dy + 14, refreshW, 18), false, theme);
			Draw.drawButton(g, font, x + refreshW + 6, dy + 14, updateW, 18, Draw.tr("soundsync.action.update_ytdlp"),
					false, false, Draw.inRect(mx, my, x + refreshW + 6, dy + 14, updateW, 18), false, theme);
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h) {
		int sx = x;
		for (int i = 0; i < SECTION_KEYS.length; i++) {
			int sw = font.width(Draw.tr(SECTION_KEYS[i])) + 12;
			if (Draw.inRect(mx, my, sx, y + 2, sw, 18)) {
				saveBoxes();
				section = i;
				scrollOffset = 0;
				syncBoxes();
				return true;
			}
			sx += sw + 4;
		}
		if (Draw.inRect(mx, my, x + w - 52, y + 2, 52, 18)) {
			saveBoxes();
			controller.showToast(Draw.tr("soundsync.toast.saved"), 2000L);
			return true;
		}

		Settings cfg = controller.configManager().get();
		int ry = y + 28;
		if (section == 0) {
			int idx = rowHit(mx, my, x, ry, w, h - 30, 9);
			if (idx < 0) {
				return false;
			}
			switch (idx) {
				case 0 -> cfg.theme = cfg.themePreset().next().id();
				case 1 -> cfg.dynamicAccent = !cfg.dynamicAccent;
				case 2 -> cfg.guiScale = cfg.guiScale >= 1.55 ? 0.8 : Math.round((cfg.guiScale + 0.1) * 10.0) / 10.0;
				case 3 -> cfg.reducedMotion = !cfg.reducedMotion;
				case 4 -> cfg.duckVanillaMusic = !cfg.duckVanillaMusic;
				case 5 -> cfg.restoreSessionOnLaunch = !cfg.restoreSessionOnLaunch;
				case 6 -> cfg.youtubeFallback = !cfg.youtubeFallback;
				case 7 -> cfg.maxVolume = cfg.maxVolume == 100 ? 200 : 100;
				case 8 -> cfg.enableMusicAlias = !cfg.enableMusicAlias;
				default -> {
				}
			}
			controller.configManager().save();
			return true;
		}
		if (section == 1) {
			int idx = rowHit(mx, my, x, ry, w, h - 30, 12);
			if (idx < 0) {
				return false;
			}
			switch (idx) {
				case 0 -> cfg.hud.enabled = !cfg.hud.enabled;
				case 1 -> cfg.hud.style = cfg.hud.styleEnum().next().id();
				case 2 -> cfg.hud.anchor = cfg.hud.anchorEnum().next().id();
				case 3 -> cfg.hud.scale = cfg.hud.scale >= 1.9 ? 0.6 : Math.round((cfg.hud.scale + 0.1) * 10.0) / 10.0;
				case 4 ->
					cfg.hud.opacity = cfg.hud.opacity >= 0.99 ? 0.4 : Math.round((cfg.hud.opacity + 0.1) * 10.0) / 10.0;
				case 5 -> cfg.hud.showArt = !cfg.hud.showArt;
				case 6 -> cfg.hud.showProgress = !cfg.hud.showProgress;
				case 7 -> cfg.hud.showVisualizer = !cfg.hud.showVisualizer;
				case 8 -> cfg.hud.showNextTrack = !cfg.hud.showNextTrack;
				case 9 -> cfg.hud.showOnlyWhenPlaying = !cfg.hud.showOnlyWhenPlaying;
				case 10 -> cfg.hud.showToasts = !cfg.hud.showToasts;
				case 11 -> Minecraft.getInstance().gui.setScreen(new HudEditorScreen(controller, hud, parent));
				default -> {
				}
			}
			controller.configManager().save();
			return true;
		}
		if (section == 2) {
			int topIdx = rowHit(mx, my, x, ry, w, 40, 2);
			if (topIdx == 0) {
				cfg.offlineMode = !cfg.offlineMode;
				controller.configManager().save();
				return true;
			}
			if (topIdx == 1) {
				cfg.strictProxy = !cfg.strictProxy;
				controller.configManager().save();
				return true;
			}
			int py = y + 92;
			int moreIdx = rowHit(mx, my, x, py, w, h - (py - y), 5);
			if (moreIdx >= 0) {
				switch (moreIdx) {
					case 0 -> cfg.enableAutocomplete = !cfg.enableAutocomplete;
					case 1 -> cfg.enableLyrics = !cfg.enableLyrics;
					case 2 -> cfg.enableSponsorBlock = !cfg.enableSponsorBlock;
					case 3 -> cfg.enableRemoteArt = !cfg.enableRemoteArt;
					case 4 -> cfg.autoUpdateYtDlp = !cfg.autoUpdateYtDlp;
					default -> {
					}
				}
				controller.configManager().save();
				return true;
			}
		}
		if (section == 3) {
			int dy = y + 118;
			int refreshW = Math.max(76, font.width(Draw.tr("soundsync.action.refresh_bins")) + 12);
			int updateW = Math.max(82, font.width(Draw.tr("soundsync.action.update_ytdlp")) + 12);
			if (Draw.inRect(mx, my, x, dy + 14, refreshW, 18)) {
				saveBoxes();
				controller.refreshBinariesAsync(true, false);
				return true;
			}
			if (Draw.inRect(mx, my, x + refreshW + 6, dy + 14, updateW, 18)) {
				saveBoxes();
				controller.refreshBinariesAsync(true, true);
				return true;
			}
		}
		return false;
	}

	public boolean scroll(double delta) {
		scrollOffset = Math.max(0, scrollOffset - (int) Math.signum(delta));
		return true;
	}

	private void drawRows(GuiGraphicsExtractor g, List<RowItem> rows, int x, int y, int w, int h, int mx, int my,
			ThemeTokens theme) {
		int rowH = 20;
		int visibleRows = Math.max(1, h / rowH);
		boolean overflow = rows.size() > visibleRows;
		int start = 0;
		if (overflow) {
			scrollOffset = Math.clamp(scrollOffset, 0, rows.size() - visibleRows);
			start = scrollOffset;
		}
		int btnRight = overflow ? x + w - 6 : x + w;
		for (int i = 0; i < visibleRows && start + i < rows.size(); i++) {
			RowItem r = rows.get(start + i);
			int ry = y + i * rowH;
			g.text(font, Draw.trimToWidth(font, r.label, w - 122), x, Draw.centerTextY(ry + 1, 17),
					theme.textSecondary(), false);
			Draw.drawButton(g, font, btnRight - 110, ry + 1, 110, 17, r.value, false, false,
					Draw.inRect(mx, my, btnRight - 110, ry + 1, 110, 17), false, theme);
		}
		if (overflow) {
			int trackH = visibleRows * rowH - 2;
			int thumbH = Math.max(16, trackH * visibleRows / rows.size());
			int thumbY = y + (trackH - thumbH) * start / Math.max(1, rows.size() - visibleRows);
			g.fill(x + w - 3, y + 1, x + w - 1, y + trackH, theme.raised());
			g.fill(x + w - 3, thumbY, x + w - 1, thumbY + thumbH, theme.borderStrong());
		}
	}

	private int rowHit(double mx, double my, int x, int y, int w, int h, int total) {
		int rowH = 20;
		int visibleRows = Math.max(1, h / rowH);
		boolean overflow = total > visibleRows;
		int start = 0;
		if (overflow) {
			scrollOffset = Math.clamp(scrollOffset, 0, total - visibleRows);
			start = scrollOffset;
		}
		int btnRight = overflow ? x + w - 6 : x + w;
		for (int i = 0; i < visibleRows && start + i < total; i++) {
			int ry = y + i * rowH;
			if (Draw.inRect(mx, my, btnRight - 110, ry + 1, 110, 17)) {
				return start + i;
			}
		}
		return -1;
	}

	private void syncBoxes() {
		boolean showPrivacy = visible && section == 2;
		boolean showTools = visible && section == 3;
		setBox(proxyBox, showPrivacy);
		setBox(cookiesBox, showTools);
		setBox(poTokenBox, showTools);
		setBox(ytDlpBox, showTools);
		setBox(ffmpegBox, showTools);
		setBox(localDirBox, showTools);
	}

	private void saveBoxes() {
		Settings cfg = controller.configManager().get();
		cfg.proxyUrl = proxyBox.getValue().trim();
		cfg.cookiesFile = cookiesBox.getValue().trim();
		cfg.youtubePoToken = poTokenBox.getValue().trim();
		cfg.ytDlpPath = ytDlpBox.getValue().trim();
		cfg.ffmpegPath = ffmpegBox.getValue().trim();
		cfg.localMusicDir = localDirBox.getValue().trim();
		controller.configManager().save();
	}

	private EditBox makeBox(int x, int y, int w, int h, String val, String hintKey) {
		EditBox b = new EditBox(font, x, y, w, h, Component.translatable(hintKey));
		b.setMaxLength(500);
		b.setValue(val == null ? "" : val);
		b.setVisible(false);
		b.active = false;
		return b;
	}

	private static void setBox(EditBox b, boolean on) {
		b.setVisible(on);
		b.active = on;
	}

	private static RowItem toggleRow(String key, String value) {
		return new RowItem(Draw.tr(key), value);
	}

	private static String onOff(boolean on) {
		return Draw.tr(on ? "soundsync.action.on" : "soundsync.action.off");
	}

	private record RowItem(String label, String value) {
	}

	public List<EditBox> allBoxes() {
		List<EditBox> list = new ArrayList<>();
		list.add(proxyBox);
		list.add(cookiesBox);
		list.add(poTokenBox);
		list.add(ytDlpBox);
		list.add(ffmpegBox);
		list.add(localDirBox);
		return list;
	}
}

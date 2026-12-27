package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.config.HudAnchor;
import com.rijz.soundsync.config.HudStyle;
import com.rijz.soundsync.config.RenderCap;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemePreset;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.config.VideoFit;
import com.rijz.soundsync.config.VideoFps;
import com.rijz.soundsync.config.VideoLayout;
import com.rijz.soundsync.config.VideoMode;
import com.rijz.soundsync.config.VideoQuality;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.gui.Dropdown;
import com.rijz.soundsync.gui.HudEditorScreen;
import com.rijz.soundsync.gui.VideoEditorScreen;
import com.rijz.soundsync.gui.VideoMenus;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.playback.MusicPlayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public final class SettingsTab {
	private static final String[] SECTION_KEYS = {"soundsync.settings.section.ui", "soundsync.settings.section.hud",
			"soundsync.settings.section.video", "soundsync.settings.section.privacy",
			"soundsync.settings.section.tools"};
	private static final int ROW_H = 20;
	private static final int BTN_W = 122;

	private final MusicPlayer player;
	private final HudOverlay hud;
	private final VideoOverlay videoOverlay;
	private final Screen parent;
	private final Font font;
	private final Dropdown dropdown = new Dropdown();

	private final EditBox proxyBox;
	private final EditBox cookiesBox;
	private final EditBox poTokenBox;
	private final EditBox ytDlpBox;
	private final EditBox ffmpegBox;
	private final EditBox localDirBox;

	private int section;
	private int scrollOffset;
	private int openRow = -1;
	private boolean visible;

	public SettingsTab(MusicPlayer player, HudOverlay hud, VideoOverlay videoOverlay, Screen parent, Font font, int x,
			int y, int w) {
		this.player = player;
		this.hud = hud;
		this.videoOverlay = videoOverlay;
		this.parent = parent;
		this.font = font;
		Settings cfg = player.config().get();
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
		if (!value) {
			closeDropdown();
		}
		syncBoxes();
	}

	public boolean closeDropdown() {
		openRow = -1;
		return dropdown.close();
	}

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, int screenW, int screenH,
			ThemeTokens theme) {
		int sx = x;
		for (int i = 0; i < SECTION_KEYS.length; i++) {
			String lbl = Draw.tr(SECTION_KEYS[i]);
			int sw = font.width(lbl) + 10;
			Draw.drawButton(g, font, sx, y + 2, sw, 18, lbl, false, i == section,
					!dropdown.isOpen() && Draw.inRect(mx, my, sx, y + 2, sw, 18), false, theme);
			sx += sw + 3;
		}
		Draw.drawButton(g, font, x + w - 48, y + 2, 48, 18, Draw.tr("soundsync.action.save"), true, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, x + w - 48, y + 2, 48, 18), false, theme);

		int ry = y + 28;
		Settings cfg = player.config().get();

		if (section == 0) {
			drawRows(g, uiRows(cfg), x, ry, w, h - 30, mx, my, theme);
		} else if (section == 1) {
			drawRows(g, hudRows(cfg), x, ry, w, h - 30, mx, my, theme);
		} else if (section == 2) {
			drawRows(g, videoRows(cfg.video), x, ry, w, h - 30, mx, my, theme);
		} else if (section == 3) {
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
			String yt = player.binaries().ytDlpVersion() != null
					? player.binaries().ytDlpVersion()
					: Draw.tr("soundsync.diag.missing");
			String ff = player.binaries().ffmpegBinary() != null
					? Draw.tr("soundsync.diag.ready")
					: Draw.tr("soundsync.diag.missing");
			String js = player.binaries().jsRuntime() != null
					? player.binaries().jsRuntime().name()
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

		if (dropdown.isOpen()) {
			dropdown.render(g, font, mx, my, theme);
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h, int screenW, int screenH) {
		if (dropdown.isOpen()) {
			boolean handled = dropdown.mouseClicked(mx, my);
			if (!dropdown.isOpen()) {
				openRow = -1;
			}
			if (handled) {
				return true;
			}
		}

		int sx = x;
		for (int i = 0; i < SECTION_KEYS.length; i++) {
			int sw = font.width(Draw.tr(SECTION_KEYS[i])) + 10;
			if (Draw.inRect(mx, my, sx, y + 2, sw, 18)) {
				saveBoxes();
				closeDropdown();
				section = i;
				scrollOffset = 0;
				syncBoxes();
				return true;
			}
			sx += sw + 3;
		}
		if (Draw.inRect(mx, my, x + w - 48, y + 2, 48, 18)) {
			saveBoxes();
			player.showToast(Draw.tr("soundsync.toast.saved"), 2000L);
			return true;
		}

		Settings cfg = player.config().get();
		int ry = y + 28;
		if (section == 0) {
			RowHit hit = rowHit(mx, my, x, ry, w, h - 30, 9);
			if (hit == null) {
				return false;
			}
			switch (hit.idx) {
				case 0 -> openMenu(hit, screenW, screenH, themeItems(cfg), id -> {
					cfg.theme = ThemePreset.fromId(id).id();
					player.config().save();
				});
				case 1 -> cfg.dynamicAccent = !cfg.dynamicAccent;
				case 2 -> cfg.guiScale = cfg.guiScale >= 1.55 ? 0.8 : Math.round((cfg.guiScale + 0.1) * 10.0) / 10.0;
				case 3 -> cfg.reducedMotion = !cfg.reducedMotion;
				case 4 -> cfg.duckVanillaMusic = !cfg.duckVanillaMusic;
				case 5 -> cfg.restoreSessionOnLaunch = !cfg.restoreSessionOnLaunch;
				case 6 -> cfg.youtubeFallback = !cfg.youtubeFallback;
				case 7 -> openMenu(hit, screenW, screenH,
						List.of(new Dropdown.Item("100", "100%", "", cfg.maxVolume == 100, false),
								new Dropdown.Item("200", "200%", "", cfg.maxVolume == 200, false)),
						id -> {
							cfg.maxVolume = Integer.parseInt(id);
							cfg.volume = Math.min(cfg.volume, cfg.maxVolume);
							player.config().save();
						});
				case 8 -> cfg.enableMusicAlias = !cfg.enableMusicAlias;
				default -> {
				}
			}
			player.config().save();
			return true;
		}
		if (section == 1) {
			RowHit hit = rowHit(mx, my, x, ry, w, h - 30, 12);
			if (hit == null) {
				return false;
			}
			switch (hit.idx) {
				case 0 -> cfg.hud.enabled = !cfg.hud.enabled;
				case 1 -> openMenu(hit, screenW, screenH, hudStyleItems(cfg), id -> {
					cfg.hud.style = HudStyle.fromId(id).id();
					player.config().save();
				});
				case 2 -> openMenu(hit, screenW, screenH, hudAnchorItems(cfg), id -> {
					cfg.hud.anchor = HudAnchor.fromId(id).id();
					player.config().save();
				});
				case 3 -> cfg.hud.scale = cfg.hud.scale >= 1.9 ? 0.6 : Math.round((cfg.hud.scale + 0.1) * 10.0) / 10.0;
				case 4 ->
					cfg.hud.opacity = cfg.hud.opacity >= 0.99 ? 0.4 : Math.round((cfg.hud.opacity + 0.1) * 10.0) / 10.0;
				case 5 -> cfg.hud.showArt = !cfg.hud.showArt;
				case 6 -> cfg.hud.showProgress = !cfg.hud.showProgress;
				case 7 -> cfg.hud.showVisualizer = !cfg.hud.showVisualizer;
				case 8 -> cfg.hud.showNextTrack = !cfg.hud.showNextTrack;
				case 9 -> cfg.hud.showOnlyWhenPlaying = !cfg.hud.showOnlyWhenPlaying;
				case 10 -> cfg.hud.showToasts = !cfg.hud.showToasts;
				case 11 -> Minecraft.getInstance().gui.setScreen(new HudEditorScreen(player, hud, parent));
				default -> {
				}
			}
			player.config().save();
			return true;
		}
		if (section == 2) {
			VideoLayout vl = cfg.video;
			RowHit hit = rowHit(mx, my, x, ry, w, h - 30, 13);
			if (hit == null) {
				return false;
			}
			switch (hit.idx) {
				case 0 -> openMenu(hit, screenW, screenH, VideoMenus.modeItems(vl),
						id -> player.setVideoMode(VideoMode.fromId(id)));
				case 1 -> openMenu(hit, screenW, screenH, VideoMenus.qualityItems(vl, player), id -> {
					vl.quality = VideoQuality.fromId(id).id();
					player.config().save();
					player.reloadVideoNow();
				});
				case 2 -> openMenu(hit, screenW, screenH, VideoMenus.fpsItems(vl, player), id -> {
					vl.fps = VideoFps.fromId(id).id();
					player.config().save();
					player.reloadVideoNow();
				});
				case 3 -> openMenu(hit, screenW, screenH, VideoMenus.fitItems(vl), id -> {
					vl.fit = VideoFit.fromId(id).id();
					player.config().save();
				});
				case 4 -> openMenu(hit, screenW, screenH, VideoMenus.capItems(vl), id -> {
					vl.renderCap = RenderCap.fromId(id).id();
					player.config().save();
					player.reloadVideoNow();
				});
				case 5 -> vl.aspectLock = !vl.aspectLock;
				case 6 -> vl.opacity = vl.opacity >= 0.99 ? 0.3 : Math.round((vl.opacity + 0.1) * 10.0) / 10.0;
				case 7 -> vl.showBorder = !vl.showBorder;
				case 8 -> vl.showTitle = !vl.showTitle;
				case 9 -> vl.showOverMenus = !vl.showOverMenus;
				case 10 -> vl.popOutOnClose = !vl.popOutOnClose;
				case 11 -> vl.snapToGrid = !vl.snapToGrid;
				case 12 -> Minecraft.getInstance().gui.setScreen(new VideoEditorScreen(player, videoOverlay, parent));
				default -> {
				}
			}
			player.config().save();
			return true;
		}
		if (section == 3) {
			RowHit top = rowHit(mx, my, x, ry, w, 40, 2);
			if (top != null) {
				if (top.idx == 0) {
					cfg.offlineMode = !cfg.offlineMode;
				} else {
					cfg.strictProxy = !cfg.strictProxy;
				}
				player.config().save();
				return true;
			}
			int py = y + 92;
			RowHit more = rowHit(mx, my, x, py, w, h - (py - y), 5);
			if (more != null) {
				switch (more.idx) {
					case 0 -> cfg.enableAutocomplete = !cfg.enableAutocomplete;
					case 1 -> cfg.enableLyrics = !cfg.enableLyrics;
					case 2 -> cfg.enableSponsorBlock = !cfg.enableSponsorBlock;
					case 3 -> cfg.enableRemoteArt = !cfg.enableRemoteArt;
					case 4 -> cfg.autoUpdateYtDlp = !cfg.autoUpdateYtDlp;
					default -> {
					}
				}
				player.config().save();
				return true;
			}
		}
		if (section == 4) {
			int dy = y + 118;
			int refreshW = Math.max(76, font.width(Draw.tr("soundsync.action.refresh_bins")) + 12);
			int updateW = Math.max(82, font.width(Draw.tr("soundsync.action.update_ytdlp")) + 12);
			if (Draw.inRect(mx, my, x, dy + 14, refreshW, 18)) {
				saveBoxes();
				player.refreshBinariesAsync(true, false);
				return true;
			}
			if (Draw.inRect(mx, my, x + refreshW + 6, dy + 14, updateW, 18)) {
				saveBoxes();
				player.refreshBinariesAsync(true, true);
				return true;
			}
		}
		return false;
	}

	public boolean scroll(double delta) {
		if (dropdown.isOpen()) {
			return dropdown.scroll(delta);
		}
		scrollOffset = Math.max(0, scrollOffset - (int) Math.signum(delta));
		return true;
	}

	private void openMenu(RowHit hit, int screenW, int screenH, List<Dropdown.Item> items, Consumer<String> onPick) {
		openRow = hit.idx;
		int dropW = Math.max(hit.btnW, 152);
		int dropX = hit.btnX + hit.btnW - dropW;
		dropdown.openList(dropX, hit.btnY, dropW, 17, screenW, screenH, 1, 7, false, items, id -> {
			onPick.accept(id);
			openRow = -1;
		});
	}

	private List<RowItem> uiRows(Settings cfg) {
		return List.of(dropRow("soundsync.settings.theme", Draw.tr(cfg.themePreset().langKey())),
				toggleRow("soundsync.settings.dynamic_accent", onOff(cfg.dynamicAccent)),
				toggleRow("soundsync.settings.gui_scale", String.format(Locale.ROOT, "%.1fx", cfg.guiScale)),
				toggleRow("soundsync.settings.reduced_motion", onOff(cfg.reducedMotion)),
				toggleRow("soundsync.settings.duck_vanilla", onOff(cfg.duckVanillaMusic)),
				toggleRow("soundsync.settings.restore_session", onOff(cfg.restoreSessionOnLaunch)),
				toggleRow("soundsync.settings.fallback_sc", onOff(cfg.youtubeFallback)),
				dropRow("soundsync.settings.max_vol", cfg.maxVolume + "%"),
				toggleRow("soundsync.settings.music_alias", onOff(cfg.enableMusicAlias)));
	}

	private List<RowItem> hudRows(Settings cfg) {
		return List.of(toggleRow("soundsync.settings.hud_enabled", onOff(cfg.hud.enabled)),
				dropRow("soundsync.settings.hud_style", Draw.tr(cfg.hud.styleEnum().langKey())),
				dropRow("soundsync.settings.hud_anchor", Draw.tr(cfg.hud.anchorEnum().langKey())),
				toggleRow("soundsync.settings.hud_scale", String.format(Locale.ROOT, "%.2fx", cfg.hud.scale)),
				toggleRow("soundsync.settings.hud_opacity", Math.round(cfg.hud.opacity * 100) + "%"),
				toggleRow("soundsync.settings.hud_art", onOff(cfg.hud.showArt)),
				toggleRow("soundsync.settings.hud_progress", onOff(cfg.hud.showProgress)),
				toggleRow("soundsync.settings.hud_visualizer", onOff(cfg.hud.showVisualizer)),
				toggleRow("soundsync.settings.hud_next", onOff(cfg.hud.showNextTrack)),
				toggleRow("soundsync.settings.hud_only_playing", onOff(cfg.hud.showOnlyWhenPlaying)),
				toggleRow("soundsync.settings.hud_toasts", onOff(cfg.hud.showToasts)),
				new RowItem(Draw.tr("soundsync.action.edit_hud"), Draw.tr("soundsync.action.edit_hud"), false));
	}

	private List<RowItem> videoRows(VideoLayout vl) {
		return List.of(dropRow("soundsync.settings.video_mode", Draw.tr(vl.modeEnum().langKey())),
				dropRow("soundsync.settings.video_quality", player.videoQualityReadout()),
				dropRow("soundsync.settings.video_fps", Draw.tr(vl.fpsEnum().langKey())),
				dropRow("soundsync.settings.video_fit", Draw.tr(vl.fitEnum().langKey())),
				dropRow("soundsync.settings.video_cap", Draw.tr(vl.renderCapEnum().langKey())),
				toggleRow("soundsync.settings.video_aspect", onOff(vl.aspectLock)),
				toggleRow("soundsync.settings.video_opacity", Math.round(vl.opacity * 100) + "%"),
				toggleRow("soundsync.settings.video_border", onOff(vl.showBorder)),
				toggleRow("soundsync.settings.video_title", onOff(vl.showTitle)),
				toggleRow("soundsync.settings.video_over_menus", onOff(vl.showOverMenus)),
				toggleRow("soundsync.settings.video_popout", onOff(vl.popOutOnClose)),
				toggleRow("soundsync.settings.video_snap", onOff(vl.snapToGrid)),
				new RowItem(Draw.tr("soundsync.video.edit"), Draw.tr("soundsync.video.edit"), false));
	}

	private List<Dropdown.Item> themeItems(Settings cfg) {
		ThemePreset cur = cfg.themePreset();
		List<Dropdown.Item> out = new ArrayList<>();
		for (ThemePreset t : ThemePreset.values()) {
			out.add(new Dropdown.Item(t.id(), Draw.tr(t.langKey()), "", t == cur, false));
		}
		return out;
	}

	private List<Dropdown.Item> hudStyleItems(Settings cfg) {
		HudStyle cur = cfg.hud.styleEnum();
		List<Dropdown.Item> out = new ArrayList<>();
		for (HudStyle s : HudStyle.values()) {
			out.add(new Dropdown.Item(s.id(), Draw.tr(s.langKey()), "", s == cur, false));
		}
		return out;
	}

	private List<Dropdown.Item> hudAnchorItems(Settings cfg) {
		HudAnchor cur = cfg.hud.anchorEnum();
		List<Dropdown.Item> out = new ArrayList<>();
		for (HudAnchor a : HudAnchor.values()) {
			out.add(new Dropdown.Item(a.id(), Draw.tr(a.langKey()), "", a == cur, false));
		}
		return out;
	}

	private void drawRows(GuiGraphicsExtractor g, List<RowItem> rows, int x, int y, int w, int h, int mx, int my,
			ThemeTokens theme) {
		int visibleRows = Math.max(1, h / ROW_H);
		boolean overflow = rows.size() > visibleRows;
		int start = 0;
		if (overflow) {
			scrollOffset = Math.clamp(scrollOffset, 0, rows.size() - visibleRows);
			start = scrollOffset;
		}
		int btnRight = overflow ? x + w - 6 : x + w;
		int bx = btnRight - BTN_W;
		for (int i = 0; i < visibleRows && start + i < rows.size(); i++) {
			int idx = start + i;
			RowItem r = rows.get(idx);
			int ry = y + i * ROW_H;
			g.text(font, Draw.trimToWidth(font, r.label, w - BTN_W - 12), x, Draw.centerTextY(ry + 1, 17),
					theme.textSecondary(), false);
			boolean hov = !dropdown.isOpen() && Draw.inRect(mx, my, bx, ry + 1, BTN_W, 17);
			if (r.isDrop) {
				boolean isOpen = dropdown.isOpen() && openRow == idx;
				Dropdown.drawTrigger(g, font, bx, ry + 1, BTN_W, 17, r.value, isOpen, isOpen, hov, theme);
			} else {
				Draw.drawButton(g, font, bx, ry + 1, BTN_W, 17, r.value, false, false, hov, false, theme);
			}
		}
		if (overflow) {
			int trackH = visibleRows * ROW_H - 2;
			int thumbH = Math.max(16, trackH * visibleRows / rows.size());
			int thumbY = y + (trackH - thumbH) * start / Math.max(1, rows.size() - visibleRows);
			g.fill(x + w - 3, y + 1, x + w - 1, y + trackH, theme.raised());
			g.fill(x + w - 3, thumbY, x + w - 1, thumbY + thumbH, theme.borderStrong());
		}
	}

	private RowHit rowHit(double mx, double my, int x, int y, int w, int h, int total) {
		int visibleRows = Math.max(1, h / ROW_H);
		boolean overflow = total > visibleRows;
		int start = 0;
		if (overflow) {
			scrollOffset = Math.clamp(scrollOffset, 0, total - visibleRows);
			start = scrollOffset;
		}
		int btnRight = overflow ? x + w - 6 : x + w;
		int bx = btnRight - BTN_W;
		for (int i = 0; i < visibleRows && start + i < total; i++) {
			int ry = y + i * ROW_H;
			if (Draw.inRect(mx, my, bx, ry + 1, BTN_W, 17)) {
				return new RowHit(start + i, bx, ry + 1, BTN_W);
			}
		}
		return null;
	}

	private void syncBoxes() {
		boolean showPrivacy = visible && section == 3;
		boolean showTools = visible && section == 4;
		setBox(proxyBox, showPrivacy);
		setBox(cookiesBox, showTools);
		setBox(poTokenBox, showTools);
		setBox(ytDlpBox, showTools);
		setBox(ffmpegBox, showTools);
		setBox(localDirBox, showTools);
	}

	private void saveBoxes() {
		Settings cfg = player.config().get();
		cfg.proxyUrl = proxyBox.getValue().trim();
		cfg.cookiesFile = cookiesBox.getValue().trim();
		cfg.youtubePoToken = poTokenBox.getValue().trim();
		cfg.ytDlpPath = ytDlpBox.getValue().trim();
		cfg.ffmpegPath = ffmpegBox.getValue().trim();
		cfg.localMusicDir = localDirBox.getValue().trim();
		player.config().save();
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
		return new RowItem(Draw.tr(key), value, false);
	}

	private static RowItem dropRow(String key, String value) {
		return new RowItem(Draw.tr(key), value, true);
	}

	private static String onOff(boolean on) {
		return Draw.tr(on ? "soundsync.action.on" : "soundsync.action.off");
	}

	private record RowItem(String label, String value, boolean isDrop) {
	}

	private record RowHit(int idx, int btnX, int btnY, int btnW) {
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

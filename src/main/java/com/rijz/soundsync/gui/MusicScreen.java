package com.rijz.soundsync.gui;

import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.enrich.AlbumArt;
import com.rijz.soundsync.gui.tabs.EffectsTab;
import com.rijz.soundsync.gui.tabs.LibraryTab;
import com.rijz.soundsync.gui.tabs.LyricsTab;
import com.rijz.soundsync.gui.tabs.NowPlayingTab;
import com.rijz.soundsync.gui.tabs.QueueTab;
import com.rijz.soundsync.gui.tabs.SearchTab;
import com.rijz.soundsync.gui.tabs.SettingsTab;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.playback.MusicPlayer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class MusicScreen extends Screen {
	private static final String[] TAB_KEYS = {"soundsync.tab.now_playing", "soundsync.tab.search",
			"soundsync.tab.queue", "soundsync.tab.lyrics", "soundsync.tab.library", "soundsync.tab.fx",
			"soundsync.tab.settings"};

	private final MusicPlayer player;
	private final HudOverlay hud;
	private final VideoOverlay videoOverlay;
	private int activeTab;

	private int px;
	private int py;
	private int pw;
	private int ph;

	private NowPlayingTab nowPlayingTab;
	private SearchTab searchTab;
	private QueueTab queueTab;
	private LyricsTab lyricsTab;
	private LibraryTab libraryTab;
	private EffectsTab effectsTab;
	private SettingsTab settingsTab;

	public MusicScreen(MusicPlayer player, HudOverlay hud, VideoOverlay videoOverlay, int initialTab) {
		super(Component.translatable("soundsync.name"));
		this.player = player;
		this.hud = hud;
		this.videoOverlay = videoOverlay;
		this.activeTab = Math.clamp(initialTab, 0, TAB_KEYS.length - 1);
	}

	@Override
	protected void init() {
		Settings cfg = player.config().get();
		double gs = Math.clamp(cfg.guiScale, 0.6, 1.8);
		pw = Math.clamp((int) Math.round(Math.min(width - 24, 520 * gs)), 320, Math.max(320, width - 16));
		ph = Math.clamp((int) Math.round(Math.min(height - 24, 300 * gs)), 210, Math.max(210, height - 16));
		px = (width - pw) / 2;
		py = (height - ph) / 2;

		int cx = px + 12;
		int cy = py + 34;
		int cw = pw - 24;
		int ch = ph - 58;

		nowPlayingTab = new NowPlayingTab(player, videoOverlay, this, font);
		searchTab = new SearchTab(player, font, cx, cy, cw);
		queueTab = new QueueTab(player, font);
		lyricsTab = new LyricsTab(player, font, cx, cy, cw);
		libraryTab = new LibraryTab(player, font, cx, cy, cw);
		effectsTab = new EffectsTab(player, font);
		settingsTab = new SettingsTab(player, hud, videoOverlay, this, font, cx, cy, cw);

		addWidgetBox(searchTab.inputBox());
		addWidgetBox(lyricsTab.inputBox());
		addWidgetBox(libraryTab.primaryBox());
		addWidgetBox(libraryTab.secondaryBox());
		addWidgetBox(settingsTab.proxyBox());
		addWidgetBox(settingsTab.cookiesBox());
		addWidgetBox(settingsTab.poTokenBox());
		addWidgetBox(settingsTab.ytDlpBox());
		addWidgetBox(settingsTab.ffmpegBox());
		addWidgetBox(settingsTab.localDirBox());
		updateBoxVisibility(cx, cy, cw, ch);
	}

	private void addWidgetBox(EditBox box) {
		if (box != null) {
			addRenderableWidget(box);
		}
	}

	private void updateBoxVisibility(int cx, int cy, int cw, int ch) {
		searchTab.setVisible(activeTab == 1);
		lyricsTab.setVisible(activeTab == 3);
		libraryTab.setVisible(activeTab == 4);
		settingsTab.setVisible(activeTab == 6);
		if (activeTab == 1) {
			setFocused(searchTab.inputBox());
		} else {
			setFocused(null);
		}
		if (activeTab != 0) {
			nowPlayingTab.closeDropdown();
			player.setTheaterMode(false);
		}
		if (activeTab != 5) {
			effectsTab.closeDropdown();
		}
		if (activeTab != 6) {
			settingsTab.closeDropdown();
		}
	}

	private int headerTabStartX() {
		String brand = Draw.tr("soundsync.name");
		if (pw >= 470) {
			return px + 18 + font.width(brand);
		}
		return px + 28;
	}

	private int headerTabGap() {
		return pw >= 470 ? 8 : 6;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x80000000);
		Settings cfg = player.config().get();
		Track cur = player.queue().current();
		AlbumArt.ArtEntry art = cur != null ? player.albumArt().get(cur.thumbnailUrl()) : null;
		ThemeTokens theme = ThemeTokens.of(cfg.themePreset(), cfg.dynamicAccent, art != null ? art.accentColor() : 0);

		Draw.fillCard(g, px, py, pw, ph, theme.canvas(), theme.borderStrong());

		g.fill(px + 1, py + 1, px + pw - 1, py + 28, theme.surface());
		g.fill(px + 1, py + 28, px + pw - 1, py + 29, theme.border());
		int headerTextY = Draw.centerTextY(py + 1, 27);
		if (pw >= 470) {
			g.text(font, Draw.tr("soundsync.name"), px + 10, headerTextY, theme.textPrimary(), false);
		} else {
			Draw.drawWaveformGlyph(g, px + 16, py + 14, 12, theme.textPrimary());
		}

		int tabX = headerTabStartX();
		int closeW = 18;
		int maxTabEnd = px + pw - closeW - 8;
		int gap = headerTabGap();
		for (int i = 0; i < TAB_KEYS.length; i++) {
			String label = Draw.tr(TAB_KEYS[i]);
			int tw = font.width(label) + (pw >= 470 ? 4 : 2);
			if (tabX + tw > maxTabEnd) {
				break;
			}
			boolean sel = i == activeTab;
			boolean hov = Draw.inRect(mouseX, mouseY, tabX - 2, py + 4, tw + 4, 22);
			g.text(font, label, tabX, headerTextY,
					sel ? theme.textPrimary() : (hov ? theme.textSecondary() : theme.textMuted()), false);
			if (sel) {
				g.fill(tabX, py + 26, tabX + Draw.inkWidth(font, label), py + 28, theme.accent());
			}
			tabX += tw + gap;
		}
		Draw.drawButton(g, font, px + pw - closeW - 6, py + 6, closeW, 16, "x", false, false,
				Draw.inRect(mouseX, mouseY, px + pw - closeW - 6, py + 6, closeW, 16), false, theme);

		int cx = px + 12;
		int cy = py + 34;
		int cw = pw - 24;
		int ch = ph - 58;

		switch (activeTab) {
			case 0 -> nowPlayingTab.render(g, cx, cy, cw, ch, mouseX, mouseY, width, height, theme, art);
			case 1 -> {
				searchTab.render(g, cx, cy, cw, ch, mouseX, mouseY, delta, theme);
				searchTab.inputBox().extractWidgetRenderState(g, mouseX, mouseY, delta);
			}
			case 2 -> queueTab.render(g, cx, cy, cw, ch, mouseX, mouseY, theme);
			case 3 -> {
				lyricsTab.render(g, cx, cy, cw, ch, mouseX, mouseY, delta, theme);
				lyricsTab.inputBox().extractWidgetRenderState(g, mouseX, mouseY, delta);
			}
			case 4 -> {
				libraryTab.render(g, cx, cy, cw, ch, mouseX, mouseY, delta, theme);
				if (libraryTab.primaryBox().isVisible()) {
					libraryTab.primaryBox().extractWidgetRenderState(g, mouseX, mouseY, delta);
				}
				if (libraryTab.secondaryBox().isVisible()) {
					libraryTab.secondaryBox().extractWidgetRenderState(g, mouseX, mouseY, delta);
				}
			}
			case 5 -> effectsTab.render(g, cx, cy, cw, ch, mouseX, mouseY, width, height, theme);
			case 6 -> {
				settingsTab.render(g, cx, cy, cw, ch, mouseX, mouseY, width, height, theme);
				for (EditBox b : settingsTab.allBoxes()) {
					if (b.isVisible()) {
						b.extractWidgetRenderState(g, mouseX, mouseY, delta);
					}
				}
			}
			default -> {
			}
		}

		int fy = py + ph - 19;
		int footerTextY = Draw.centerTextY(fy + 1, 18);
		g.fill(px + 1, fy, px + pw - 1, fy + 1, theme.border());
		g.fill(px + 1, fy + 1, px + pw - 1, py + ph - 1, theme.surface());
		String stats = Draw.tr("soundsync.label.queue_count", player.queue().upcoming().size()) + "  |  "
				+ Draw.tr("soundsync.label.remaining", Formatters.formatDuration(player.queue().upcomingDurationSec()));
		g.text(font, Draw.trimToWidth(font, stats, cw / 2 + 40), px + 10, footerTextY, theme.textMuted(), false);

		String net = cfg.offlineMode
				? Draw.tr("soundsync.label.offline_on")
				: (!cfg.proxyList().isEmpty()
						? Draw.tr("soundsync.label.proxy_on")
						: Draw.tr("soundsync.label.proxy_off"));
		int netCol = cfg.offlineMode
				? theme.warning()
				: (!cfg.proxyList().isEmpty() ? theme.success() : theme.textMuted());
		g.text(font, net, px + pw - 10 - Draw.inkWidth(font, net), footerTextY, netCol, false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();

		int closeW = 18;
		if (Draw.inRect(mx, my, px + pw - closeW - 6, py + 6, closeW, 16)) {
			onClose();
			return true;
		}
		int tabX = headerTabStartX();
		int maxTabEnd = px + pw - closeW - 8;
		int gap = headerTabGap();
		int cx = px + 12;
		int cy = py + 34;
		int cw = pw - 24;
		int ch = ph - 58;
		for (int i = 0; i < TAB_KEYS.length; i++) {
			String label = Draw.tr(TAB_KEYS[i]);
			int tw = font.width(label) + (pw >= 470 ? 4 : 2);
			if (tabX + tw > maxTabEnd) {
				break;
			}
			if (Draw.inRect(mx, my, tabX - 2, py + 4, tw + 4, 22)) {
				activeTab = i;
				updateBoxVisibility(cx, cy, cw, ch);
				return true;
			}
			tabX += tw + gap;
		}

		boolean handled = switch (activeTab) {
			case 0 -> nowPlayingTab.mouseClicked(mx, my, cx, cy, cw, ch, width, height);
			case 1 -> searchTab.mouseClicked(mx, my, cx, cy, cw, ch);
			case 2 -> queueTab.mouseClicked(mx, my, cx, cy, cw, ch);
			case 3 -> lyricsTab.mouseClicked(mx, my, cx, cy, cw, ch);
			case 4 -> libraryTab.mouseClicked(mx, my, cx, cy, cw, ch);
			case 5 -> effectsTab.mouseClicked(mx, my, cx, cy, cw, ch, width, height);
			case 6 -> settingsTab.mouseClicked(mx, my, cx, cy, cw, ch, width, height);
			default -> false;
		};
		if (handled) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		int cx = px + 12;
		int cy = py + 34;
		int cw = pw - 24;
		int ch = ph - 58;
		if (activeTab == 0 && nowPlayingTab.mouseDragged(event.x(), event.y(), cx, cy, cw, ch)) {
			return true;
		}
		if (activeTab == 5 && effectsTab.mouseDragged(event.x(), event.y(), cx, cy, cw, ch)) {
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (activeTab == 0) {
			nowPlayingTab.mouseReleased();
		}
		if (activeTab == 5) {
			effectsTab.mouseReleased();
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		return switch (activeTab) {
			case 0 -> nowPlayingTab.scroll(scrollY);
			case 1 -> searchTab.scroll(scrollY);
			case 2 -> queueTab.scroll(scrollY);
			case 3 -> lyricsTab.scroll(scrollY);
			case 4 -> libraryTab.scroll(scrollY);
			case 5 -> effectsTab.scroll(scrollY);
			case 6 -> settingsTab.scroll(scrollY);
			default -> super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		};
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == 256) {
			if (activeTab == 0 && nowPlayingTab.closeDropdown()) {
				return true;
			}
			if (activeTab == 5 && effectsTab.closeDropdown()) {
				return true;
			}
			if (activeTab == 6 && settingsTab.closeDropdown()) {
				return true;
			}
		}
		boolean typing = getFocused() instanceof EditBox eb && eb.isFocused();
		if (activeTab == 1 && (event.key() == 257 || event.key() == 335) && typing) {
			searchTab.runSearch();
			return true;
		}
		if (activeTab == 3 && (event.key() == 257 || event.key() == 335) && typing) {
			lyricsTab.runLookup();
			return true;
		}
		if (!typing && event.key() == 32) {
			player.togglePause();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

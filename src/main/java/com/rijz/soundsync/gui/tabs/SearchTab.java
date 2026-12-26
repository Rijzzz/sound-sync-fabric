package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.List;

public final class SearchTab {
	private final MusicController controller;
	private final Font font;
	private final EditBox input;

	private volatile List<Track> results = List.of();
	private volatile List<String> suggestions = List.of();
	private volatile boolean searching;
	private TrackSource source = TrackSource.YOUTUBE;
	private int scrollOffset;
	private String lastSuggestQuery = "";

	public SearchTab(MusicController controller, Font font, int x, int y, int w) {
		this.controller = controller;
		this.font = font;
		this.input = new EditBox(font, x, y + 4, Math.max(120, w - 166), 18,
				Component.translatable("soundsync.label.search_hint"));
		this.input.setHint(Component.translatable("soundsync.label.search_hint"));
		this.input.setMaxLength(500);
		this.input.setResponder(this::onQueryTyped);
	}

	public EditBox inputBox() {
		return input;
	}

	public void setVisible(boolean visible) {
		input.setVisible(visible);
		input.active = visible;
	}

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, float delta,
			ThemeTokens theme) {
		int srcX = x + w - 160;
		Draw.drawButton(g, font, srcX, y + 4, 52, 18, source == TrackSource.YOUTUBE ? "YT" : "SC", false, false,
				Draw.inRect(mx, my, srcX, y + 4, 52, 18), false, theme);
		Draw.drawButton(g, font, srcX + 56, y + 4, 50, 18, Draw.tr("soundsync.action.search"), false, false,
				Draw.inRect(mx, my, srcX + 56, y + 4, 50, 18), searching, theme);
		Draw.drawButton(g, font, srcX + 110, y + 4, 50, 18, Draw.tr("soundsync.action.play"), true, false,
				Draw.inRect(mx, my, srcX + 110, y + 4, 50, 18), false, theme);

		int listY = y + 30;
		int listH = h - 32;
		if (searching) {
			g.text(font, Draw.tr("soundsync.label.loading"), x, listY + 6, theme.textMuted(), false);
			return;
		}
		if (results.isEmpty() && !suggestions.isEmpty() && input.isFocused()) {
			int ry = listY;
			for (String s : suggestions) {
				if (ry + 16 > listY + listH) {
					break;
				}
				boolean hov = Draw.inRect(mx, my, x, ry, w, 16);
				if (hov) {
					g.fill(x, ry, x + w, ry + 16, theme.hover());
				}
				g.text(font, Draw.trimToWidth(font, s, w - 12), x + 6, ry + 4,
						hov ? theme.textPrimary() : theme.textSecondary(), false);
				ry += 16;
			}
			return;
		}
		if (results.isEmpty()) {
			g.text(font, Draw.tr("soundsync.label.no_results"), x, listY + 6, theme.textMuted(), false);
			return;
		}

		int playW = Math.max(36, font.width(Draw.tr("soundsync.action.play")) + 12);
		int nextW = Math.max(52, font.width(Draw.tr("soundsync.action.play_next")) + 12);
		int qW = Math.max(40, font.width(Draw.tr("soundsync.action.queue")) + 12);
		int btnBlockW = playW + nextW + qW + 8;

		int rowH = 26;
		int visibleRows = Math.max(1, listH / rowH);
		scrollOffset = Math.clamp(scrollOffset, 0, Math.max(0, results.size() - visibleRows));
		for (int i = 0; i < visibleRows && scrollOffset + i < results.size(); i++) {
			Track t = results.get(scrollOffset + i);
			int ry = listY + i * rowH;
			boolean hov = Draw.inRect(mx, my, x, ry, w, rowH - 2);
			Draw.fillCard(g, x, ry, w, rowH - 2, hov ? theme.hover() : theme.surface(), theme.border());
			g.text(font, Draw.trimToWidth(font, t.title(), w - btnBlockW - 14), x + 6, ry + 4, theme.textPrimary(),
					false);
			String meta = t.displayArtist() + (t.live()
					? " | " + Draw.tr("soundsync.label.live")
					: " | " + Formatters.formatDuration(t.durationSec()));
			g.text(font, Draw.trimToWidth(font, meta, w - btnBlockW - 14), x + 6, ry + 13, theme.textMuted(), false);

			int bx = x + w - btnBlockW - 4;
			Draw.drawButton(g, font, bx, ry + 4, playW, 16, Draw.tr("soundsync.action.play"), false, false,
					Draw.inRect(mx, my, bx, ry + 4, playW, 16), false, theme);
			Draw.drawButton(g, font, bx + playW + 4, ry + 4, nextW, 16, Draw.tr("soundsync.action.play_next"), false,
					false, Draw.inRect(mx, my, bx + playW + 4, ry + 4, nextW, 16), false, theme);
			Draw.drawButton(g, font, bx + playW + nextW + 8, ry + 4, qW, 16, Draw.tr("soundsync.action.queue"), false,
					false, Draw.inRect(mx, my, bx + playW + nextW + 8, ry + 4, qW, 16), false, theme);
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h) {
		int srcX = x + w - 160;
		if (Draw.inRect(mx, my, srcX, y + 4, 52, 18)) {
			source = source == TrackSource.YOUTUBE ? TrackSource.SOUNDCLOUD : TrackSource.YOUTUBE;
			return true;
		}
		if (Draw.inRect(mx, my, srcX + 56, y + 4, 50, 18)) {
			runSearch();
			return true;
		}
		if (Draw.inRect(mx, my, srcX + 110, y + 4, 50, 18)) {
			String q = input.getValue().trim();
			if (!q.isEmpty()) {
				controller.playQueryAsync(q, false);
			}
			return true;
		}

		int listY = y + 30;
		int listH = h - 32;
		if (results.isEmpty() && !suggestions.isEmpty() && input.isFocused()) {
			int ry = listY;
			for (String s : suggestions) {
				if (ry + 16 > listY + listH) {
					break;
				}
				if (Draw.inRect(mx, my, x, ry, w, 16)) {
					input.setValue(s);
					runSearch();
					return true;
				}
				ry += 16;
			}
		}

		int playW = Math.max(36, font.width(Draw.tr("soundsync.action.play")) + 12);
		int nextW = Math.max(52, font.width(Draw.tr("soundsync.action.play_next")) + 12);
		int qW = Math.max(40, font.width(Draw.tr("soundsync.action.queue")) + 12);
		int btnBlockW = playW + nextW + qW + 8;

		int rowH = 26;
		int visibleRows = Math.max(1, listH / rowH);
		for (int i = 0; i < visibleRows && scrollOffset + i < results.size(); i++) {
			Track t = results.get(scrollOffset + i);
			int ry = listY + i * rowH;
			int bx = x + w - btnBlockW - 4;
			if (Draw.inRect(mx, my, bx, ry + 4, playW, 16)) {
				controller.playTrackNow(t);
				return true;
			}
			if (Draw.inRect(mx, my, bx + playW + 4, ry + 4, nextW, 16)) {
				controller.enqueueTrack(t, true);
				return true;
			}
			if (Draw.inRect(mx, my, bx + playW + nextW + 8, ry + 4, qW, 16)) {
				controller.enqueueTrack(t, false);
				return true;
			}
		}
		return false;
	}

	public void runSearch() {
		String q = input.getValue().trim();
		if (q.isEmpty()) {
			return;
		}
		searching = true;
		suggestions = List.of();
		scrollOffset = 0;
		TrackSource preferred = source;
		Thread.ofVirtual().name("sound-sync-search").start(() -> {
			try {
				if (q.startsWith("http://") || q.startsWith("https://")) {
					results = controller.resolver().resolve(q, true).tracks();
				} else {
					results = controller.resolver().search(q, 10, preferred, true);
				}
			} catch (IOException ex) {
				results = List.of();
				controller.showToast(Draw.tr("soundsync.error.no_results"), 3000L);
			} finally {
				searching = false;
			}
		});
	}

	public boolean scroll(double delta) {
		scrollOffset = Math.max(0, scrollOffset - (int) Math.signum(delta));
		return true;
	}

	private void onQueryTyped(String val) {
		String trimmed = val.trim();
		if (trimmed.equals(lastSuggestQuery) || trimmed.length() < 2) {
			if (trimmed.length() < 2) {
				suggestions = List.of();
			}
			return;
		}
		lastSuggestQuery = trimmed;
		results = List.of();
		Thread.ofVirtual().name("sound-sync-suggest").start(() -> {
			List<String> list = controller.suggest().suggest(trimmed);
			if (trimmed.equals(lastSuggestQuery)) {
				suggestions = list;
			}
		});
	}
}

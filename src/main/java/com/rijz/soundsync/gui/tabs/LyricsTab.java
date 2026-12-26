package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.LyricLine;
import com.rijz.soundsync.core.Lyrics;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class LyricsTab {
	private final MusicController controller;
	private final Font font;
	private final EditBox input;
	private volatile Lyrics customResult;
	private volatile boolean loading;
	private int scrollOffset;
	private int lastActiveLine = -2;

	public LyricsTab(MusicController controller, Font font, int x, int y, int w) {
		this.controller = controller;
		this.font = font;
		this.input = new EditBox(font, x, y + 4, Math.max(120, w - 66), 18,
				Component.translatable("soundsync.label.lyrics_hint"));
		this.input.setHint(Component.translatable("soundsync.label.lyrics_hint"));
		this.input.setMaxLength(200);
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
		Draw.drawButton(g, font, x + w - 58, y + 4, 58, 18, Draw.tr("soundsync.action.search"), false, false,
				Draw.inRect(mx, my, x + w - 58, y + 4, 58, 18), loading, theme);

		int bodyY = y + 30;
		int bodyH = h - 32;
		Lyrics lr = customResult != null ? customResult : controller.currentLyrics();
		if (loading) {
			g.text(font, Draw.tr("soundsync.label.loading"), x, bodyY + 6, theme.textMuted(), false);
			return;
		}
		if (lr == null || (!lr.hasSynced() && lr.plainLyrics().isBlank())) {
			g.text(font, Draw.tr("soundsync.label.no_lyrics"), x, bodyY + 6, theme.textMuted(), false);
			return;
		}

		int lineH = 14;
		int visible = Math.max(1, bodyH / lineH);
		if (lr.hasSynced()) {
			List<LyricLine> lines = lr.syncedLines();
			int active = customResult == null ? lr.activeIndex((long) (controller.audio().positionSec() * 1000.0)) : -1;
			if (active >= 0 && active != lastActiveLine) {
				scrollOffset = Math.clamp(active - visible / 3, 0, Math.max(0, lines.size() - visible));
				lastActiveLine = active;
			} else {
				if (active < 0) {
					lastActiveLine = -2;
				}
				scrollOffset = Math.clamp(scrollOffset, 0, Math.max(0, lines.size() - visible));
			}
			for (int i = 0; i < visible && scrollOffset + i < lines.size(); i++) {
				int idx = scrollOffset + i;
				LyricLine line = lines.get(idx);
				int ly = bodyY + i * lineH;
				boolean isActive = idx == active;
				if (isActive) {
					g.fill(x, ly, x + 2, ly + lineH - 2, theme.accent());
				}
				String ts = Formatters.formatDuration(line.timeMs() / 1000L);
				g.text(font, ts, x + 6, ly + 2, theme.textMuted(), false);
				g.text(font, Draw.trimToWidth(font, line.text(), w - 50), x + 42, ly + 2,
						isActive ? theme.textPrimary() : theme.textSecondary(), false);
			}
		} else {
			String[] lines = lr.plainLyrics().split("\\r?\\n");
			scrollOffset = Math.clamp(scrollOffset, 0, Math.max(0, lines.length - visible));
			for (int i = 0; i < visible && scrollOffset + i < lines.length; i++) {
				g.text(font, Draw.trimToWidth(font, lines[scrollOffset + i], w - 8), x + 4, bodyY + i * lineH + 2,
						theme.textSecondary(), false);
			}
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h) {
		if (Draw.inRect(mx, my, x + w - 58, y + 4, 58, 18)) {
			runLookup();
			return true;
		}
		Lyrics lr = customResult != null ? customResult : controller.currentLyrics();
		if (lr != null && lr.hasSynced() && customResult == null) {
			int bodyY = y + 30;
			int bodyH = h - 32;
			int lineH = 14;
			int visible = Math.max(1, bodyH / lineH);
			for (int i = 0; i < visible && scrollOffset + i < lr.syncedLines().size(); i++) {
				int ly = bodyY + i * lineH;
				if (Draw.inRect(mx, my, x, ly, w, lineH)) {
					controller.seek(lr.syncedLines().get(scrollOffset + i).timeMs() / 1000.0);
					return true;
				}
			}
		}
		return false;
	}

	public void runLookup() {
		String q = input.getValue().trim();
		if (q.isEmpty()) {
			customResult = null;
			return;
		}
		loading = true;
		scrollOffset = 0;
		Thread.ofVirtual().name("sound-sync-lyrics-search").start(() -> {
			try {
				customResult = controller.lyricsClient().findByQuery(q, "", 0L);
			} finally {
				loading = false;
			}
		});
	}

	public boolean scroll(double delta) {
		scrollOffset = Math.max(0, scrollOffset - (int) Math.signum(delta));
		return true;
	}
}

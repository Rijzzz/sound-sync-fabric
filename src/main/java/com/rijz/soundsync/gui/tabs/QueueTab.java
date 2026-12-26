package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

public final class QueueTab {
	private final MusicController controller;
	private final Font font;
	private int scrollOffset;

	public QueueTab(MusicController controller, Font font) {
		this.controller = controller;
		this.font = font;
	}

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, ThemeTokens theme) {
		List<Track> upcoming = controller.queue().upcoming();
		Draw.drawButton(g, font, x, y + 2, 60, 18, Draw.tr("soundsync.action.shuffle"), false, false,
				Draw.inRect(mx, my, x, y + 2, 60, 18), upcoming.size() < 2, theme);
		Draw.drawButton(g, font, x + 64, y + 2, 96, 18, Draw.tr("soundsync.action.save_playlist"), false, false,
				Draw.inRect(mx, my, x + 64, y + 2, 96, 18), controller.queue().current() == null, theme);
		Draw.drawButton(g, font, x + w - 54, y + 2, 54, 18, Draw.tr("soundsync.action.clear"), false, false,
				Draw.inRect(mx, my, x + w - 54, y + 2, 54, 18), upcoming.isEmpty(), theme);

		int listY = y + 28;
		int listH = h - 30;
		if (upcoming.isEmpty()) {
			g.text(font, Draw.tr("soundsync.label.empty_queue"), x, listY + 6, theme.textMuted(), false);
			return;
		}
		int playW = Math.max(36, font.width(Draw.tr("soundsync.action.play")) + 10);
		int remW = Math.max(46, font.width(Draw.tr("soundsync.action.remove")) + 10);
		int btnBlockW = playW + 22 + 22 + remW + 12;

		int rowH = 22;
		int visibleRows = Math.max(1, listH / rowH);
		scrollOffset = Math.clamp(scrollOffset, 0, Math.max(0, upcoming.size() - visibleRows));
		for (int i = 0; i < visibleRows && scrollOffset + i < upcoming.size(); i++) {
			int idx = scrollOffset + i;
			Track t = upcoming.get(idx);
			int ry = listY + i * rowH;
			boolean hov = Draw.inRect(mx, my, x, ry, w, rowH - 2);
			Draw.fillCard(g, x, ry, w, rowH - 2, hov ? theme.hover() : theme.surface(), theme.border());
			String num = (idx + 1) + ". ";
			String dur = t.live() ? Draw.tr("soundsync.label.live") : Formatters.formatDuration(t.durationSec());
			int bx = x + w - btnBlockW - 4;
			int textY = Draw.centerTextY(ry, rowH - 2);
			g.text(font, num + Draw.trimToWidth(font, t.title(), bx - x - font.width(dur) - 24), x + 6, textY,
					theme.textPrimary(), false);
			g.text(font, dur, bx - 6 - Draw.inkWidth(font, dur), textY, theme.textMuted(), false);

			Draw.drawButton(g, font, bx, ry + 2, playW, 16, Draw.tr("soundsync.action.play"), false, false,
					Draw.inRect(mx, my, bx, ry + 2, playW, 16), false, theme);
			int ux = bx + playW + 4;
			Draw.drawButton(g, font, ux, ry + 2, 22, 16, "^", false, false, Draw.inRect(mx, my, ux, ry + 2, 22, 16),
					idx == 0, theme);
			int dx = ux + 26;
			Draw.drawButton(g, font, dx, ry + 2, 22, 16, "v", false, false, Draw.inRect(mx, my, dx, ry + 2, 22, 16),
					idx == upcoming.size() - 1, theme);
			int rmx = dx + 26;
			Draw.drawButton(g, font, rmx, ry + 2, remW, 16, Draw.tr("soundsync.action.remove"), false, false,
					Draw.inRect(mx, my, rmx, ry + 2, remW, 16), false, theme);
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h) {
		List<Track> upcoming = controller.queue().upcoming();
		if (Draw.inRect(mx, my, x, y + 2, 60, 18) && upcoming.size() >= 2) {
			controller.queue().shuffle();
			return true;
		}
		if (Draw.inRect(mx, my, x + 64, y + 2, 96, 18) && controller.queue().current() != null) {
			List<Track> all = new ArrayList<>();
			all.add(controller.queue().current());
			all.addAll(upcoming);
			controller.library().createPlaylist(controller.queue().current().title(), all);
			controller.showToast(Draw.tr("soundsync.toast.saved"), 2500L);
			return true;
		}
		if (Draw.inRect(mx, my, x + w - 54, y + 2, 54, 18) && !upcoming.isEmpty()) {
			controller.queue().clearUpcoming();
			return true;
		}

		int playW = Math.max(36, font.width(Draw.tr("soundsync.action.play")) + 10);
		int remW = Math.max(46, font.width(Draw.tr("soundsync.action.remove")) + 10);
		int btnBlockW = playW + 22 + 22 + remW + 12;

		int listY = y + 28;
		int listH = h - 30;
		int rowH = 22;
		int visibleRows = Math.max(1, listH / rowH);
		for (int i = 0; i < visibleRows && scrollOffset + i < upcoming.size(); i++) {
			int idx = scrollOffset + i;
			int ry = listY + i * rowH;
			int bx = x + w - btnBlockW - 4;
			int ux = bx + playW + 4;
			int dx = ux + 26;
			int rmx = dx + 26;
			if (Draw.inRect(mx, my, bx, ry + 2, playW, 16)) {
				controller.jumpTo(idx);
				return true;
			}
			if (Draw.inRect(mx, my, ux, ry + 2, 22, 16) && idx > 0) {
				controller.queue().move(idx, idx - 1);
				return true;
			}
			if (Draw.inRect(mx, my, dx, ry + 2, 22, 16) && idx < upcoming.size() - 1) {
				controller.queue().move(idx, idx + 1);
				return true;
			}
			if (Draw.inRect(mx, my, rmx, ry + 2, remW, 16)) {
				controller.queue().removeAt(idx);
				return true;
			}
		}
		return false;
	}

	public boolean scroll(double delta) {
		scrollOffset = Math.max(0, scrollOffset - (int) Math.signum(delta));
		return true;
	}
}

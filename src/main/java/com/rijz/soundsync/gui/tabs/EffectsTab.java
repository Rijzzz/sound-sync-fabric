package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.audio.PcmPlayer;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.EqSettings;
import com.rijz.soundsync.core.FilterSpec;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.Locale;

public final class EffectsTab {
	private static final String[] PRESETS = {"flat", "bass", "treble", "vocal", "electronic", "rock", "acoustic"};
	private static final int TOP_H = 18;
	private static final int EQ_HEAD_H = 20;
	private static final int OPT_H = 18;
	private static final int DROP_COLS = 3;
	private static final int DROP_ROW_H = 20;

	private final MusicController controller;
	private final Font font;
	private int dragBand = -1;
	private boolean dropdownOpen;
	private List<String> devices = List.of();

	public EffectsTab(MusicController controller, Font font) {
		this.controller = controller;
		this.font = font;
	}

	public boolean closeDropdown() {
		if (!dropdownOpen) {
			return false;
		}
		dropdownOpen = false;
		return true;
	}

	public boolean isDropdownOpen() {
		return dropdownOpen;
	}

	public void setDropdownOpen(boolean open) {
		this.dropdownOpen = open;
	}

	private int clearBtnW() {
		return Math.max(46, Draw.inkWidth(font, Draw.tr("soundsync.action.clear")) + 14);
	}

	private int[] layout(int x, int y, int w, int h) {
		int rowY = y + h - OPT_H;
		int boxY = y + TOP_H + 6;
		int boxH = Math.max(64, rowY - 6 - boxY);
		int dbY = boxY + EQ_HEAD_H + 5;
		int freqY = boxY + boxH - 12;
		int barTop = dbY + 10;
		int barH = Math.max(18, freqY - 4 - barTop);
		int slotW = Math.max(18, (w - 12) / EqSettings.BAND_COUNT);
		int gridX = x + (w - slotW * EqSettings.BAND_COUNT) / 2;
		return new int[]{rowY, boxY, boxH, dbY, barTop, barH, freqY, gridX, slotW};
	}

	private int[] dropdownBounds(int x, int y, int w) {
		FilterSpec[] all = FilterSpec.values();
		int rows = (all.length + DROP_COLS - 1) / DROP_COLS;
		int dropY = y + TOP_H + 2;
		int dropH = rows * DROP_ROW_H + 5;
		return new int[]{x, dropY, w, dropH, rows};
	}

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, ThemeTokens theme) {
		Settings cfg = controller.configManager().get();
		int clearW = clearBtnW();
		int triggerW = Math.max(80, w - clearW - 6);
		boolean hasFilters = !cfg.activeFilters.isEmpty();
		boolean hovTrigger = Draw.inRect(mx, my, x, y, triggerW, TOP_H);

		int tBg = (hovTrigger || dropdownOpen) ? theme.hover() : theme.raised();
		int tBd = (hasFilters || dropdownOpen) ? theme.accent() : theme.border();
		Draw.fillCard(g, x, y, triggerW, TOP_H, tBg, tBd);

		String summary = filterSummary(cfg.activeFilters);
		String prefix = Draw.tr("soundsync.label.filters") + ": ";
		int textY = Draw.centerTextY(y, TOP_H);
		g.text(font, prefix, x + 7, textY, theme.textMuted(), false);
		int valX = x + 7 + font.width(prefix);
		int valMaxW = Math.max(16, triggerW - (valX - x) - 20);
		g.text(font, Draw.trimToWidth(font, summary, valMaxW), valX, textY,
				hasFilters ? theme.accent() : theme.textPrimary(), false);
		Draw.drawChevron(g, x + triggerW - 10, y + TOP_H / 2, dropdownOpen,
				(hasFilters || dropdownOpen) ? theme.accent() : theme.textMuted());

		Draw.drawButton(g, font, x + w - clearW, y, clearW, TOP_H, Draw.tr("soundsync.action.clear"), false, false,
				!dropdownOpen && Draw.inRect(mx, my, x + w - clearW, y, clearW, TOP_H), !hasFilters, theme);

		int[] m = layout(x, y, w, h);
		int rowY = m[0];
		int boxY = m[1];
		int boxH = m[2];
		int dbY = m[3];
		int barTop = m[4];
		int barH = m[5];
		int freqY = m[6];
		int gridX = m[7];
		int slotW = m[8];

		if (dropdownOpen) {
			renderDropdown(g, x, y, w, mx, my, cfg, theme);
		} else {
			// equalizer container card with presets right-aligned inside the header bar
			Draw.fillCard(g, x, boxY, w, boxH, theme.surface(), theme.border());
			g.fill(x + 1, boxY + EQ_HEAD_H, x + w - 1, boxY + EQ_HEAD_H + 1, theme.border());
			g.text(font, Draw.tr("soundsync.label.eq"), x + 7, Draw.centerTextY(boxY + 1, EQ_HEAD_H - 1),
					theme.textPrimary(), false);

			int presetsTotalW = 0;
			for (int i = 0; i < PRESETS.length; i++) {
				presetsTotalW += presetWidth(PRESETS[i]) + (i > 0 ? 3 : 0);
			}
			int minPresetsX = x + 7 + font.width(Draw.tr("soundsync.label.eq")) + 8;
			int px = Math.max(minPresetsX, x + w - 6 - presetsTotalW);
			for (String p : PRESETS) {
				int pw = presetWidth(p);
				if (px + pw > x + w - 4) {
					break;
				}
				boolean active = matchesPreset(cfg.eqGains, p);
				Draw.drawButton(g, font, px, boxY + 3, pw, EQ_HEAD_H - 6, p, false, active,
						Draw.inRect(mx, my, px, boxY + 3, pw, EQ_HEAD_H - 6), false, theme);
				px += pw + 3;
			}

			// horizontal 0 dB center guide spanning all 10 bands
			int midY = barTop + barH / 2;
			g.fill(gridX + 6, midY, gridX + slotW * EqSettings.BAND_COUNT - 6, midY + 1, theme.border());

			for (int i = 0; i < EqSettings.BAND_COUNT; i++) {
				int slotX = gridX + i * slotW;
				int cx = slotX + slotW / 2;
				double db = cfg.eqGains[i];
				String dbLbl = formatDb(db);
				g.text(font, dbLbl, Draw.centerTextX(font, slotX, slotW, dbLbl), dbY,
						Math.abs(db) >= 0.25 ? theme.accent() : theme.textMuted(), false);

				g.fill(cx - 1, barTop, cx + 1, barTop + barH, theme.raised());
				int knobY = barTop + (int) Math.round(((EqSettings.MAX_DB - db) / 24.0) * barH);
				g.fill(cx - 1, Math.min(midY, knobY), cx + 1, Math.max(midY, knobY), theme.accent());
				g.fill(cx - 5, knobY - 2, cx + 5, knobY + 2, theme.textPrimary());

				String fl = Formatters.formatBandFreq(EqSettings.FREQS[i]);
				g.text(font, fl, Draw.centerTextX(font, slotX, slotW, fl), freqY, theme.textSecondary(), false);
			}
		}

		int cw = Math.max(54, (w - 16) / 5);
		Draw.drawButton(g, font, x, rowY, cw, OPT_H,
				Draw.tr("soundsync.label.speed") + " " + String.format(Locale.ROOT, "%.1fx", cfg.speed), false,
				Math.abs(cfg.speed - 1.0) >= 0.05, !dropdownOpen && Draw.inRect(mx, my, x, rowY, cw, OPT_H), false,
				theme);
		Draw.drawButton(g, font, x + cw + 4, rowY, cw, OPT_H,
				Draw.tr("soundsync.label.pitch") + " " + String.format(Locale.ROOT, "%.1fx", cfg.pitch), false,
				Math.abs(cfg.pitch - 1.0) >= 0.05, !dropdownOpen && Draw.inRect(mx, my, x + cw + 4, rowY, cw, OPT_H),
				false, theme);
		Draw.drawButton(g, font, x + (cw + 4) * 2, rowY, cw, OPT_H,
				Draw.tr("soundsync.label.crossfade_short") + " " + cfg.crossfadeSeconds + "s", false,
				cfg.crossfadeSeconds > 0, !dropdownOpen && Draw.inRect(mx, my, x + (cw + 4) * 2, rowY, cw, OPT_H),
				false, theme);
		Draw.drawButton(g, font, x + (cw + 4) * 3, rowY, cw, OPT_H, Draw.tr("soundsync.label.loudnorm_short"), false,
				cfg.loudnessNorm, !dropdownOpen && Draw.inRect(mx, my, x + (cw + 4) * 3, rowY, cw, OPT_H), false,
				theme);
		String devLbl = cfg.audioDevice.isEmpty() ? Draw.tr("soundsync.label.default_device_short") : cfg.audioDevice;
		int devW = Math.max(54, w - (cw + 4) * 4);
		Draw.drawButton(g, font, x + (cw + 4) * 4, rowY, devW, OPT_H, devLbl, false, !cfg.audioDevice.isEmpty(),
				!dropdownOpen && Draw.inRect(mx, my, x + (cw + 4) * 4, rowY, devW, OPT_H), false, theme);
	}

	private void renderDropdown(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, Settings cfg,
			ThemeTokens theme) {
		g.nextStratum();
		int[] d = dropdownBounds(x, y, w);
		int dx = d[0];
		int dy = d[1];
		int dw = d[2];
		int dh = d[3];
		Draw.fillCard(g, dx, dy, dw, dh, theme.surface(), theme.borderStrong());

		FilterSpec[] all = FilterSpec.values();
		int gap = 4;
		int cellW = (dw - 8 - gap * (DROP_COLS - 1)) / DROP_COLS;
		int cellH = DROP_ROW_H - 3;
		for (int i = 0; i < all.length; i++) {
			FilterSpec spec = all[i];
			int col = i % DROP_COLS;
			int row = i / DROP_COLS;
			int cx = dx + 4 + col * (cellW + gap);
			int cy = dy + 4 + row * DROP_ROW_H;
			boolean active = cfg.activeFilters.contains(spec.id());
			boolean hov = Draw.inRect(mx, my, cx, cy, cellW, cellH);

			int bg = active ? theme.raised() : (hov ? theme.hover() : theme.canvas());
			int bd = active ? theme.accent() : (hov ? theme.borderStrong() : theme.border());
			int fg = active ? theme.accent() : (hov ? theme.textPrimary() : theme.textSecondary());
			Draw.fillCard(g, cx, cy, cellW, cellH, bg, bd);

			if (active) {
				int dotY = cy + (cellH - 3) / 2;
				g.fill(cx + 6, dotY, cx + 9, dotY + 3, theme.accent());
			}
			String lbl = Draw.tr(spec.langKey());
			int textX = active ? cx + 13 : cx + 6;
			g.text(font, Draw.trimToWidth(font, lbl, cellW - (textX - cx) - 4), textX, Draw.centerTextY(cy, cellH), fg,
					false);
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h) {
		Settings cfg = controller.configManager().get();
		int clearW = clearBtnW();
		int triggerW = Math.max(80, w - clearW - 6);

		if (Draw.inRect(mx, my, x, y, triggerW, TOP_H)) {
			dropdownOpen = !dropdownOpen;
			return true;
		}
		if (Draw.inRect(mx, my, x + w - clearW, y, clearW, TOP_H)) {
			controller.clearFilters();
			return true;
		}

		if (dropdownOpen) {
			int[] d = dropdownBounds(x, y, w);
			int dx = d[0];
			int dy = d[1];
			int dw = d[2];
			int dh = d[3];
			if (Draw.inRect(mx, my, dx, dy, dw, dh)) {
				FilterSpec[] all = FilterSpec.values();
				int gap = 4;
				int cellW = (dw - 8 - gap * (DROP_COLS - 1)) / DROP_COLS;
				int cellH = DROP_ROW_H - 3;
				for (int i = 0; i < all.length; i++) {
					int col = i % DROP_COLS;
					int row = i / DROP_COLS;
					int cx = dx + 4 + col * (cellW + gap);
					int cy = dy + 4 + row * DROP_ROW_H;
					if (Draw.inRect(mx, my, cx, cy, cellW, cellH)) {
						controller.toggleFilter(all[i].id());
						return true;
					}
				}
				return true;
			}
			dropdownOpen = false;
			return true;
		}

		int[] m = layout(x, y, w, h);
		int rowY = m[0];
		int boxY = m[1];
		int barTop = m[4];
		int barH = m[5];
		int gridX = m[7];
		int slotW = m[8];

		int presetsTotalW = 0;
		for (int i = 0; i < PRESETS.length; i++) {
			presetsTotalW += presetWidth(PRESETS[i]) + (i > 0 ? 3 : 0);
		}
		int minPresetsX = x + 7 + font.width(Draw.tr("soundsync.label.eq")) + 8;
		int px = Math.max(minPresetsX, x + w - 6 - presetsTotalW);
		for (String p : PRESETS) {
			int pw = presetWidth(p);
			if (px + pw > x + w - 4) {
				break;
			}
			if (Draw.inRect(mx, my, px, boxY + 3, pw, EQ_HEAD_H - 6)) {
				controller.applyEq(EqSettings.preset(p));
				return true;
			}
			px += pw + 3;
		}

		for (int i = 0; i < EqSettings.BAND_COUNT; i++) {
			if (Draw.inRect(mx, my, gridX + i * slotW, barTop - 4, slotW, barH + 8)) {
				dragBand = i;
				updateBand(i, my, barTop, barH);
				return true;
			}
		}

		int cw = Math.max(54, (w - 16) / 5);
		if (Draw.inRect(mx, my, x, rowY, cw, OPT_H)) {
			cfg.speed = cfg.speed >= 1.95 ? 0.5 : Math.round((cfg.speed + 0.1) * 10.0) / 10.0;
			controller.configManager().save();
			controller.applyAudioFxNow();
			return true;
		}
		if (Draw.inRect(mx, my, x + cw + 4, rowY, cw, OPT_H)) {
			cfg.pitch = cfg.pitch >= 1.95 ? 0.5 : Math.round((cfg.pitch + 0.1) * 10.0) / 10.0;
			controller.configManager().save();
			controller.applyAudioFxNow();
			return true;
		}
		if (Draw.inRect(mx, my, x + (cw + 4) * 2, rowY, cw, OPT_H)) {
			cfg.crossfadeSeconds = (cfg.crossfadeSeconds + 2) % 12;
			controller.configManager().save();
			return true;
		}
		if (Draw.inRect(mx, my, x + (cw + 4) * 3, rowY, cw, OPT_H)) {
			cfg.loudnessNorm = !cfg.loudnessNorm;
			controller.configManager().save();
			controller.applyAudioFxNow();
			return true;
		}
		if (Draw.inRect(mx, my, x + (cw + 4) * 4, rowY, Math.max(54, w - (cw + 4) * 4), OPT_H)) {
			cycleAudioDevice();
			return true;
		}
		return false;
	}

	public boolean mouseDragged(double mx, double my, int x, int y, int w, int h) {
		if (dragBand < 0 || dropdownOpen) {
			return false;
		}
		int[] m = layout(x, y, w, h);
		updateBand(dragBand, my, m[4], m[5]);
		return true;
	}

	public void mouseReleased() {
		if (dragBand >= 0) {
			dragBand = -1;
			controller.configManager().save();
			controller.applyAudioFxNow();
		}
	}

	private String filterSummary(List<String> active) {
		if (active.isEmpty()) {
			return Draw.tr("soundsync.filter.none");
		}
		if (active.size() == 1) {
			FilterSpec spec = FilterSpec.fromId(active.get(0));
			return spec != null ? Draw.tr(spec.langKey()) : active.get(0);
		}
		return Draw.tr("soundsync.label.filters_active", active.size());
	}

	private int presetWidth(String id) {
		return Draw.inkWidth(font, id) + 8;
	}

	private static boolean matchesPreset(double[] gains, String presetId) {
		EqSettings p = EqSettings.preset(presetId);
		for (int i = 0; i < EqSettings.BAND_COUNT; i++) {
			if (Math.abs(gains[i] - p.gain(i)) > 0.05) {
				return false;
			}
		}
		return true;
	}

	private static String formatDb(double db) {
		if (Math.abs(db) < 0.25) {
			return "0";
		}
		if (Math.abs(db - Math.rint(db)) < 0.05) {
			return String.format(Locale.ROOT, "%+.0f", db);
		}
		return String.format(Locale.ROOT, "%+.1f", db);
	}

	private void updateBand(int idx, double my, int barTop, int barH) {
		double ratio = Math.clamp((my - barTop) / Math.max(1, barH), 0.0, 1.0);
		double db = EqSettings.MAX_DB - ratio * 24.0;
		controller.configManager().get().eqGains[idx] = Math.round(db * 2.0) / 2.0;
	}

	private void cycleAudioDevice() {
		if (devices.isEmpty()) {
			devices = PcmPlayer.listOutputDevices();
		}
		Settings cfg = controller.configManager().get();
		if (devices.isEmpty()) {
			cfg.audioDevice = "";
			return;
		}
		int idx = cfg.audioDevice.isEmpty() ? -1 : devices.indexOf(cfg.audioDevice);
		if (idx + 1 >= devices.size()) {
			cfg.audioDevice = "";
		} else {
			cfg.audioDevice = devices.get(idx + 1);
		}
		controller.configManager().save();
		controller.applyAudioFxNow();
	}
}

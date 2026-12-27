package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.audio.PcmPlayer;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.EqSettings;
import com.rijz.soundsync.core.FilterSpec;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.gui.Dropdown;
import com.rijz.soundsync.playback.MusicPlayer;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EffectsTab {
	private static final String[] PRESETS = {"flat", "bass", "treble", "vocal", "electronic", "rock", "acoustic"};
	private static final int TOP_H = 18;
	private static final int EQ_HEAD_H = 20;
	private static final int OPT_H = 18;
	private static final int MENU_FILTERS = 1;
	private static final int MENU_PRESET = 2;
	private static final int MENU_DEVICE = 3;

	private final MusicPlayer player;
	private final Font font;
	private final Dropdown dropdown = new Dropdown();
	private int openMenu;
	private int dragBand = -1;

	public EffectsTab(MusicPlayer player, Font font) {
		this.player = player;
		this.font = font;
	}

	public boolean closeDropdown() {
		openMenu = 0;
		return dropdown.close();
	}

	public boolean scroll(double delta) {
		return dropdown.scroll(delta);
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

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, int screenW, int screenH,
			ThemeTokens theme) {
		Settings cfg = player.config().get();
		int clearW = clearBtnW();
		int triggerW = Math.max(80, w - clearW - 6);
		boolean hasFilters = !cfg.activeFilters.isEmpty();
		boolean filtersOpen = dropdown.isOpen() && openMenu == MENU_FILTERS;

		String prefix = Draw.tr("soundsync.label.filters") + ": ";
		String summary = prefix + filterSummary(cfg.activeFilters);
		Dropdown.drawTrigger(g, font, x, y, triggerW, TOP_H, summary, hasFilters || filtersOpen, filtersOpen,
				!dropdown.isOpen() && Draw.inRect(mx, my, x, y, triggerW, TOP_H), theme);
		Draw.drawButton(g, font, x + w - clearW, y, clearW, TOP_H, Draw.tr("soundsync.action.clear"), false, false,
				!dropdown.isOpen() && Draw.inRect(mx, my, x + w - clearW, y, clearW, TOP_H), !hasFilters, theme);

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

		if (!filtersOpen) {
			Draw.fillCard(g, x, boxY, w, boxH, theme.surface(), theme.border());
			g.fill(x + 1, boxY + EQ_HEAD_H, x + w - 1, boxY + EQ_HEAD_H + 1, theme.border());
			g.text(font, Draw.tr("soundsync.label.eq"), x + 7, Draw.centerTextY(boxY + 1, EQ_HEAD_H - 1),
					theme.textPrimary(), false);

			String presetLbl = Draw.tr("soundsync.label.preset") + ": " + activePresetLabel(cfg.eqGains);
			int presetW = Math.clamp(Draw.inkWidth(font, presetLbl) + 24, 84, 148);
			int presetX = x + w - presetW - 4;
			boolean presetOpen = dropdown.isOpen() && openMenu == MENU_PRESET;
			Dropdown.drawTrigger(g, font, presetX, boxY + 3, presetW, EQ_HEAD_H - 6, presetLbl, presetOpen, presetOpen,
					!dropdown.isOpen() && Draw.inRect(mx, my, presetX, boxY + 3, presetW, EQ_HEAD_H - 6), theme);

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
				Math.abs(cfg.speed - 1.0) >= 0.05, !dropdown.isOpen() && Draw.inRect(mx, my, x, rowY, cw, OPT_H), false,
				theme);
		Draw.drawButton(g, font, x + cw + 4, rowY, cw, OPT_H,
				Draw.tr("soundsync.label.pitch") + " " + String.format(Locale.ROOT, "%.1fx", cfg.pitch), false,
				Math.abs(cfg.pitch - 1.0) >= 0.05,
				!dropdown.isOpen() && Draw.inRect(mx, my, x + cw + 4, rowY, cw, OPT_H), false, theme);
		Draw.drawButton(g, font, x + (cw + 4) * 2, rowY, cw, OPT_H,
				Draw.tr("soundsync.label.crossfade_short") + " " + cfg.crossfadeSeconds + "s", false,
				cfg.crossfadeSeconds > 0, !dropdown.isOpen() && Draw.inRect(mx, my, x + (cw + 4) * 2, rowY, cw, OPT_H),
				false, theme);
		Draw.drawButton(g, font, x + (cw + 4) * 3, rowY, cw, OPT_H, Draw.tr("soundsync.label.loudnorm_short"), false,
				cfg.loudnessNorm, !dropdown.isOpen() && Draw.inRect(mx, my, x + (cw + 4) * 3, rowY, cw, OPT_H), false,
				theme);

		String devLbl = cfg.audioDevice.isEmpty() ? Draw.tr("soundsync.label.default_device_short") : cfg.audioDevice;
		int devX = x + (cw + 4) * 4;
		int devW = Math.max(54, w - (cw + 4) * 4);
		boolean devOpen = dropdown.isOpen() && openMenu == MENU_DEVICE;
		Dropdown.drawTrigger(g, font, devX, rowY, devW, OPT_H, devLbl, !cfg.audioDevice.isEmpty() || devOpen, devOpen,
				!dropdown.isOpen() && Draw.inRect(mx, my, devX, rowY, devW, OPT_H), theme);

		if (dropdown.isOpen()) {
			dropdown.render(g, font, mx, my, theme);
		}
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
		int clearW = clearBtnW();
		int triggerW = Math.max(80, w - clearW - 6);
		if (Draw.inRect(mx, my, x, y, triggerW, TOP_H)) {
			openFilters(x, y, w, screenW, screenH);
			return true;
		}
		if (Draw.inRect(mx, my, x + w - clearW, y, clearW, TOP_H)) {
			player.clearFilters();
			return true;
		}

		int[] m = layout(x, y, w, h);
		int rowY = m[0];
		int boxY = m[1];
		int barTop = m[4];
		int barH = m[5];
		int gridX = m[7];
		int slotW = m[8];

		String presetLbl = Draw.tr("soundsync.label.preset") + ": " + activePresetLabel(cfg.eqGains);
		int presetW = Math.clamp(Draw.inkWidth(font, presetLbl) + 24, 84, 148);
		int presetX = x + w - presetW - 4;
		if (Draw.inRect(mx, my, presetX, boxY + 3, presetW, EQ_HEAD_H - 6)) {
			openMenu = MENU_PRESET;
			List<Dropdown.Item> items = new ArrayList<>();
			for (String p : PRESETS) {
				items.add(new Dropdown.Item(p, p, "", matchesPreset(cfg.eqGains, p), false));
			}
			dropdown.openList(presetX, boxY + 3, Math.max(presetW, 108), EQ_HEAD_H - 6, screenW, screenH, 1, 7, false,
					items, id -> {
						player.applyEq(EqSettings.preset(id));
						openMenu = 0;
					});
			return true;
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
			player.config().save();
			player.applyAudioFxNow();
			return true;
		}
		if (Draw.inRect(mx, my, x + cw + 4, rowY, cw, OPT_H)) {
			cfg.pitch = cfg.pitch >= 1.95 ? 0.5 : Math.round((cfg.pitch + 0.1) * 10.0) / 10.0;
			player.config().save();
			player.applyAudioFxNow();
			return true;
		}
		if (Draw.inRect(mx, my, x + (cw + 4) * 2, rowY, cw, OPT_H)) {
			cfg.crossfadeSeconds = (cfg.crossfadeSeconds + 2) % 12;
			player.config().save();
			return true;
		}
		if (Draw.inRect(mx, my, x + (cw + 4) * 3, rowY, cw, OPT_H)) {
			cfg.loudnessNorm = !cfg.loudnessNorm;
			player.config().save();
			player.applyAudioFxNow();
			return true;
		}
		int devX = x + (cw + 4) * 4;
		int devW = Math.max(54, w - (cw + 4) * 4);
		if (Draw.inRect(mx, my, devX, rowY, devW, OPT_H)) {
			List<String> devices = PcmPlayer.listOutputDevices();
			openMenu = MENU_DEVICE;
			List<Dropdown.Item> items = new ArrayList<>();
			items.add(new Dropdown.Item("", Draw.tr("soundsync.label.default_device"), "", cfg.audioDevice.isEmpty(),
					false));
			for (String d : devices) {
				items.add(new Dropdown.Item(d, d, "", d.equals(cfg.audioDevice), false));
			}
			int dropW = Math.min(260, Math.max(devW, 180));
			dropdown.openList(devX + devW - dropW, rowY, dropW, OPT_H, screenW, screenH, 1, 7, false, items, id -> {
				cfg.audioDevice = id;
				player.config().save();
				player.applyAudioFxNow();
				openMenu = 0;
			});
			return true;
		}
		return false;
	}

	private void openFilters(int x, int y, int panelW, int screenW, int screenH) {
		openMenu = MENU_FILTERS;
		List<Dropdown.Item> items = buildFilterItems();
		dropdown.openList(x, y, panelW, TOP_H, screenW, screenH, 3, 6, true, items, id -> {
			player.toggleFilter(id);
			dropdown.updateItems(buildFilterItems(), screenW, screenH);
		});
	}

	private List<Dropdown.Item> buildFilterItems() {
		List<String> active = player.config().get().activeFilters;
		FilterSpec[] all = FilterSpec.values();
		List<Dropdown.Item> items = new ArrayList<>(all.length);
		for (FilterSpec spec : all) {
			items.add(new Dropdown.Item(spec.id(), Draw.tr(spec.langKey()), "", active.contains(spec.id()), false));
		}
		return items;
	}

	public boolean mouseDragged(double mx, double my, int x, int y, int w, int h) {
		if (dragBand < 0 || dropdown.isOpen()) {
			return false;
		}
		int[] m = layout(x, y, w, h);
		updateBand(dragBand, my, m[4], m[5]);
		return true;
	}

	public void mouseReleased() {
		if (dragBand >= 0) {
			dragBand = -1;
			player.config().save();
			player.applyAudioFxNow();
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

	private String activePresetLabel(double[] gains) {
		for (String p : PRESETS) {
			if (matchesPreset(gains, p)) {
				return p;
			}
		}
		return Draw.tr("soundsync.label.custom");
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
		player.config().get().eqGains[idx] = Math.round(db * 2.0) / 2.0;
	}
}

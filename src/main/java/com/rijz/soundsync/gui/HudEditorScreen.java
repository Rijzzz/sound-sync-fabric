package com.rijz.soundsync.gui;

import com.rijz.soundsync.config.HudAnchor;
import com.rijz.soundsync.config.HudLayout;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.playback.MusicController;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class HudEditorScreen extends Screen {
	private static final Track PREVIEW_TRACK = new Track("preview", "Midnight City", "M83", "", "", TrackSource.YOUTUBE,
			243L, false, null, false, null, null);

	private final MusicController controller;
	private final HudOverlay hud;
	private final Screen parent;
	private boolean dragging;
	private double dragOffX;
	private double dragOffY;

	public HudEditorScreen(MusicController controller, HudOverlay hud, Screen parent) {
		super(Component.translatable("soundsync.action.edit_hud"));
		this.controller = controller;
		this.hud = hud;
		this.parent = parent;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x70000000);
		Settings cfg = controller.configManager().get();
		HudLayout layout = cfg.hud;
		ThemeTokens theme = ThemeTokens.of(cfg.themePreset(), false, 0);

		int[] raw = hud.measure(layout);
		int sw = Math.round(raw[0] * (float) layout.scale);
		int sh = Math.round(raw[1] * (float) layout.scale);
		int hx = layout.resolveX(width, sw);
		int hy = layout.resolveY(height, sh);

		hud.renderWidget(g, font, width, height, layout, cfg,
				controller.queue().current() != null ? controller.queue().current() : PREVIEW_TRACK, null, true);
		Draw.drawOutline(g, hx - 1, hy - 1, sw + 2, sh + 2, theme.accent());

		String hint = Draw.tr("soundsync.label.hud_drag_hint");
		g.text(font, hint, (width - font.width(hint)) / 2, height - 48, theme.textPrimary(), true);

		String styleLbl = Draw.tr(layout.styleEnum().langKey());
		String resetLbl = Draw.tr("soundsync.action.reset");
		String doneLbl = Draw.tr("soundsync.action.done");
		int styleW = Math.max(76, font.width(styleLbl) + 14);
		int resetW = Math.max(58, font.width(resetLbl) + 14);
		int doneW = Math.max(58, font.width(doneLbl) + 14);
		int totalW = styleW + resetW + doneW + 8;
		int bx = (width - totalW) / 2;
		int by = height - 30;
		Draw.drawButton(g, font, bx, by, styleW, 20, styleLbl, false, false,
				Draw.inRect(mouseX, mouseY, bx, by, styleW, 20), false, theme);
		Draw.drawButton(g, font, bx + styleW + 4, by, resetW, 20, resetLbl, false, false,
				Draw.inRect(mouseX, mouseY, bx + styleW + 4, by, resetW, 20), false, theme);
		Draw.drawButton(g, font, bx + styleW + resetW + 8, by, doneW, 20, doneLbl, true, false,
				Draw.inRect(mouseX, mouseY, bx + styleW + resetW + 8, by, doneW, 20), false, theme);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		HudLayout layout = controller.configManager().get().hud;
		int styleW = Math.max(76, font.width(Draw.tr(layout.styleEnum().langKey())) + 14);
		int resetW = Math.max(58, font.width(Draw.tr("soundsync.action.reset")) + 14);
		int doneW = Math.max(58, font.width(Draw.tr("soundsync.action.done")) + 14);
		int totalW = styleW + resetW + doneW + 8;
		int bx = (width - totalW) / 2;
		int by = height - 30;
		if (Draw.inRect(mx, my, bx, by, styleW, 20)) {
			layout.style = layout.styleEnum().next().id();
			controller.configManager().save();
			return true;
		}
		if (Draw.inRect(mx, my, bx + styleW + 4, by, resetW, 20)) {
			layout.anchor = HudAnchor.TOP_LEFT.id();
			layout.xRatio = 0.015;
			layout.yRatio = 0.025;
			layout.scale = 1.0;
			controller.configManager().save();
			return true;
		}
		if (Draw.inRect(mx, my, bx + styleW + resetW + 8, by, doneW, 20)) {
			onClose();
			return true;
		}

		int[] raw = hud.measure(layout);
		int sw = Math.round(raw[0] * (float) layout.scale);
		int sh = Math.round(raw[1] * (float) layout.scale);
		int hx = layout.resolveX(width, sw);
		int hy = layout.resolveY(height, sh);
		if (Draw.inRect(mx, my, hx, hy, sw, sh)) {
			dragging = true;
			dragOffX = mx - hx;
			dragOffY = my - hy;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) {
			return super.mouseDragged(event, dx, dy);
		}
		HudLayout layout = controller.configManager().get().hud;
		int[] raw = hud.measure(layout);
		int sw = Math.round(raw[0] * (float) layout.scale);
		int sh = Math.round(raw[1] * (float) layout.scale);
		double nx = event.x() - dragOffX;
		double ny = event.y() - dragOffY;
		if (layout.snapToGrid) {
			nx = Math.round(nx / 8.0) * 8.0;
			ny = Math.round(ny / 8.0) * 8.0;
		}
		int maxX = Math.max(1, width - sw);
		int maxY = Math.max(1, height - sh);
		layout.anchor = HudAnchor.CUSTOM.id();
		layout.xRatio = Math.clamp(nx / maxX, 0.0, 1.0);
		layout.yRatio = Math.clamp(ny / maxY, 0.0, 1.0);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging) {
			dragging = false;
			controller.configManager().save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		HudLayout layout = controller.configManager().get().hud;
		layout.scale = Math.clamp(layout.scale + scrollY * 0.08, 0.5, 2.0);
		controller.configManager().save();
		return true;
	}

	@Override
	public void onClose() {
		controller.configManager().save();
		if (minecraft != null) {
			minecraft.gui.setScreen(parent);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

package com.rijz.soundsync.gui;

import com.rijz.soundsync.config.RenderCap;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.config.VideoFit;
import com.rijz.soundsync.config.VideoFps;
import com.rijz.soundsync.config.VideoLayout;
import com.rijz.soundsync.config.VideoMode;
import com.rijz.soundsync.config.VideoQuality;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.playback.MusicPlayer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

public final class VideoEditorScreen extends Screen {
	private static final int HANDLE = 7;

	private final MusicPlayer player;
	private final VideoOverlay overlay;
	private final Screen parent;
	private final Dropdown dropdown = new Dropdown();

	private boolean dragging;
	private int resizeMask;
	private int[] dragStartBox;
	private double dragStartMx;
	private double dragStartMy;
	private int openMenuId = -1;

	public VideoEditorScreen(MusicPlayer player, VideoOverlay overlay, Screen parent) {
		super(Component.translatable("soundsync.video.edit"));
		this.player = player;
		this.overlay = overlay;
		this.parent = parent;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x70000000);
		Settings cfg = player.config().get();
		VideoLayout vl = cfg.video;
		ThemeTokens theme = ThemeTokens.of(cfg.themePreset(), false, 0);

		double aspect = player.video().sourceAspect();
		int[] r = vl.resolveRect(width, height, aspect);
		overlay.renderBox(g, font, width, height, vl, cfg, player.queue().current(), player.video().currentFrame(),
				true);
		Draw.drawOutline(g, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, theme.accent());
		drawHandles(g, r, theme);

		String hint = r[2] + "x" + r[3] + "  |  " + Draw.tr("soundsync.video.drag_hint");
		int hintW = Math.min(width - 12, Draw.inkWidth(font, hint) + 16);
		int hintX = (width - hintW) / 2;
		String fitted = Draw.trimToWidth(font, hint, hintW - 12);
		Draw.fillCard(g, hintX, 8, hintW, 18, ThemeTokens.withAlpha(theme.surface(), 0.9f), theme.border());
		g.text(font, fitted, Draw.centerTextX(font, hintX, hintW, fitted), Draw.centerTextY(8, 18), theme.textPrimary(),
				false);

		drawToolbar(g, vl, mouseX, mouseY, theme);
		if (dropdown.isOpen()) {
			dropdown.render(g, font, mouseX, mouseY, theme);
		}
	}

	private void drawHandles(GuiGraphicsExtractor g, int[] r, ThemeTokens theme) {
		int x = r[0];
		int y = r[1];
		int w = r[2];
		int h = r[3];
		int s = 5;
		int[][] pts = {{x - 2, y - 2}, {x + w - 3, y - 2}, {x - 2, y + h - 3}, {x + w - 3, y + h - 3},
				{x + w / 2 - 2, y - 2}, {x + w / 2 - 2, y + h - 3}, {x - 2, y + h / 2 - 2}, {x + w - 3, y + h / 2 - 2}};
		for (int[] p : pts) {
			g.fill(p[0], p[1], p[0] + s, p[1] + s, theme.accent());
		}
	}

	private ToolBtn[] toolbarButtons(VideoLayout vl) {
		String[] labels = {Draw.tr(vl.modeEnum().langKey()), player.videoQualityReadout(),
				Draw.tr(vl.fpsEnum().langKey()), Draw.tr(vl.fitEnum().langKey()), Draw.tr(vl.renderCapEnum().langKey()),
				Draw.tr("soundsync.video.aspect_short") + ": "
						+ Draw.tr(vl.aspectLock ? "soundsync.action.on" : "soundsync.action.off"),
				Draw.tr("soundsync.video.border_short") + ": "
						+ Draw.tr(vl.showBorder ? "soundsync.action.on" : "soundsync.action.off"),
				Draw.tr("soundsync.action.center"), Draw.tr("soundsync.action.reset"),
				Draw.tr("soundsync.action.done")};
		int gap = 4;
		int[] ws = new int[labels.length];
		int total = 0;
		for (int i = 0; i < labels.length; i++) {
			boolean drop = i < 5;
			ws[i] = Math.max(40, Draw.inkWidth(font, labels[i]) + (drop ? 22 : 12));
			total += ws[i] + (i > 0 ? gap : 0);
		}
		int bx = Math.max(4, (width - total) / 2);
		int by = height - 28;
		ToolBtn[] out = new ToolBtn[labels.length];
		for (int i = 0; i < labels.length; i++) {
			out[i] = new ToolBtn(i, bx, by, ws[i], 20, labels[i], i < 5);
			bx += ws[i] + gap;
		}
		return out;
	}

	private void drawToolbar(GuiGraphicsExtractor g, VideoLayout vl, int mx, int my, ThemeTokens theme) {
		for (ToolBtn b : toolbarButtons(vl)) {
			if (b.isDrop) {
				Dropdown.drawTrigger(g, font, b.x, b.y, b.w, b.h, b.label, openMenuId == b.id && dropdown.isOpen(),
						openMenuId == b.id && dropdown.isOpen(), Draw.inRect(mx, my, b.x, b.y, b.w, b.h), theme);
			} else {
				boolean primary = b.id == 9;
				boolean active = (b.id == 5 && vl.aspectLock) || (b.id == 6 && vl.showBorder);
				Draw.drawButton(g, font, b.x, b.y, b.w, b.h, b.label, primary, active,
						Draw.inRect(mx, my, b.x, b.y, b.w, b.h), false, theme);
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (dropdown.isOpen()) {
			if (dropdown.mouseClicked(mx, my)) {
				if (!dropdown.isOpen()) {
					openMenuId = -1;
				}
				return true;
			}
			openMenuId = -1;
		}

		VideoLayout vl = player.config().get().video;
		for (ToolBtn b : toolbarButtons(vl)) {
			if (!Draw.inRect(mx, my, b.x, b.y, b.w, b.h)) {
				continue;
			}
			switch (b.id) {
				case 0 -> openMenu(b, VideoMenus.modeItems(vl), id -> player.setVideoMode(VideoMode.fromId(id)));
				case 1 -> openMenu(b, VideoMenus.qualityItems(vl, player), id -> {
					vl.quality = VideoQuality.fromId(id).id();
					player.config().save();
					player.reloadVideoNow();
				});
				case 2 -> openMenu(b, VideoMenus.fpsItems(vl, player), id -> {
					vl.fps = VideoFps.fromId(id).id();
					player.config().save();
					player.reloadVideoNow();
				});
				case 3 -> openMenu(b, VideoMenus.fitItems(vl), id -> {
					vl.fit = VideoFit.fromId(id).id();
					player.config().save();
				});
				case 4 -> openMenu(b, VideoMenus.capItems(vl), id -> {
					vl.renderCap = RenderCap.fromId(id).id();
					player.config().save();
					player.reloadVideoNow();
				});
				case 5 -> {
					vl.aspectLock = !vl.aspectLock;
					player.config().save();
				}
				case 6 -> {
					vl.showBorder = !vl.showBorder;
					player.config().save();
				}
				case 7 -> {
					vl.center(width, height, player.video().sourceAspect());
					player.config().save();
				}
				case 8 -> {
					vl.resetPlacement();
					player.config().save();
				}
				case 9 -> onClose();
				default -> {
				}
			}
			return true;
		}

		int[] r = vl.resolveRect(width, height, player.video().sourceAspect());
		int mask = hitHandles(mx, my, r);
		if (mask != 0) {
			resizeMask = mask;
			dragStartBox = r;
			dragStartMx = mx;
			dragStartMy = my;
			return true;
		}
		if (Draw.inRect(mx, my, r[0], r[1], r[2], r[3])) {
			dragging = true;
			dragStartBox = r;
			dragStartMx = mx;
			dragStartMy = my;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void openMenu(ToolBtn b, List<Dropdown.Item> items, Consumer<String> onPick) {
		openMenuId = b.id;
		int w = Math.max(b.w, b.id == 1 ? 156 : 112);
		dropdown.openList(b.x, b.y, w, b.h, width, height, 1, 8, false, items, id -> {
			onPick.accept(id);
			openMenuId = -1;
		});
	}

	private static int hitHandles(double mx, double my, int[] r) {
		int x = r[0];
		int y = r[1];
		int right = x + r[2];
		int bot = y + r[3];
		int mask = 0;
		if (Math.abs(mx - x) <= HANDLE && my >= y - HANDLE && my <= bot + HANDLE) {
			mask |= 1;
		} else if (Math.abs(mx - right) <= HANDLE && my >= y - HANDLE && my <= bot + HANDLE) {
			mask |= 2;
		}
		if (Math.abs(my - y) <= HANDLE && mx >= x - HANDLE && mx <= right + HANDLE) {
			mask |= 4;
		} else if (Math.abs(my - bot) <= HANDLE && mx >= x - HANDLE && mx <= right + HANDLE) {
			mask |= 8;
		}
		return mask;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		VideoLayout vl = player.config().get().video;
		if (resizeMask != 0 && dragStartBox != null) {
			int[] next = VideoLayout.resizeBox(dragStartBox, resizeMask, event.x() - dragStartMx,
					event.y() - dragStartMy, width, height, vl.aspectLock, player.video().sourceAspect());
			vl.setRect(next[0], next[1], next[2], next[3], width, height);
			return true;
		}
		if (dragging && dragStartBox != null) {
			double nx = dragStartBox[0] + (event.x() - dragStartMx);
			double ny = dragStartBox[1] + (event.y() - dragStartMy);
			if (vl.snapToGrid) {
				nx = Math.round(nx / 8.0) * 8.0;
				ny = Math.round(ny / 8.0) * 8.0;
			}
			vl.setRect((int) Math.round(nx), (int) Math.round(ny), dragStartBox[2], dragStartBox[3], width, height);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging || resizeMask != 0) {
			dragging = false;
			resizeMask = 0;
			dragStartBox = null;
			player.config().save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (dropdown.isOpen()) {
			return dropdown.scroll(scrollY);
		}
		VideoLayout vl = player.config().get().video;
		vl.wRatio = Math.clamp(vl.wRatio + scrollY * 0.03, 0.12, 0.98);
		if (!vl.aspectLock) {
			vl.hRatio = Math.clamp(vl.hRatio + scrollY * 0.03, 0.12, 0.98);
		}
		player.config().save();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == 256 && dropdown.close()) {
			openMenuId = -1;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		player.config().save();
		if (minecraft != null) {
			minecraft.gui.setScreen(parent);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private record ToolBtn(int id, int x, int y, int w, int h, String label, boolean isDrop) {
	}
}

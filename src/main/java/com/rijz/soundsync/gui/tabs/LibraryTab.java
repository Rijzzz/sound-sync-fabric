package com.rijz.soundsync.gui.tabs;

import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.gui.Draw;
import com.rijz.soundsync.playback.MusicController;
import com.rijz.soundsync.playback.Playlist;
import com.rijz.soundsync.source.LocalFiles;
import com.rijz.soundsync.source.PlaylistFiles;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;

public final class LibraryTab {
	private static final String[] SUB_KEYS = {"soundsync.label.favorites", "soundsync.label.history",
			"soundsync.label.playlists", "soundsync.label.radios", "soundsync.label.local"};

	private final MusicController controller;
	private final Font font;
	private final EditBox primaryBox;
	private final EditBox secondaryBox;
	private final int baseX;
	private final int baseY;
	private final int baseW;
	private int subTab;
	private int scrollOffset;
	private List<Track> localCache = List.of();

	public LibraryTab(MusicController controller, Font font, int x, int y, int w) {
		this.controller = controller;
		this.font = font;
		this.baseX = x;
		this.baseY = y;
		this.baseW = w;
		this.primaryBox = new EditBox(font, x, y + 26, Math.max(100, w - 88), 18,
				Component.translatable("soundsync.label.playlist_name_hint"));
		this.primaryBox.setMaxLength(300);
		this.secondaryBox = new EditBox(font, x + Math.max(100, w / 2 - 36), y + 26, Math.max(80, w / 2 - 42), 18,
				Component.translatable("soundsync.label.radio_url_hint"));
		this.secondaryBox.setMaxLength(500);
		updateHints();
	}

	private int actionBtnW() {
		String key = switch (subTab) {
			case 2 -> "soundsync.action.create_playlist";
			case 3 -> "soundsync.action.add_radio";
			default -> "soundsync.action.load_folder";
		};
		return Math.max(68, font.width(Draw.tr(key)) + 12);
	}

	private void layoutBoxes() {
		int btnW = actionBtnW();
		int usable = Math.max(100, baseW - btnW - 6);
		if (subTab == 3) {
			int leftW = Math.max(70, (usable - 6) * 2 / 5);
			int rightW = Math.max(70, usable - leftW - 6);
			primaryBox.setX(baseX);
			primaryBox.setY(baseY + 26);
			primaryBox.setWidth(leftW);
			secondaryBox.setX(baseX + leftW + 6);
			secondaryBox.setY(baseY + 26);
			secondaryBox.setWidth(rightW);
		} else {
			primaryBox.setX(baseX);
			primaryBox.setY(baseY + 26);
			primaryBox.setWidth(usable);
		}
	}

	public EditBox primaryBox() {
		return primaryBox;
	}

	public EditBox secondaryBox() {
		return secondaryBox;
	}

	public void setVisible(boolean visible) {
		boolean showPrimary = visible && (subTab == 2 || subTab == 3 || subTab == 4);
		boolean showSecondary = visible && subTab == 3;
		if (showPrimary) {
			layoutBoxes();
		}
		primaryBox.setVisible(showPrimary);
		primaryBox.active = showPrimary;
		secondaryBox.setVisible(showSecondary);
		secondaryBox.active = showSecondary;
	}

	public void render(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, float delta,
			ThemeTokens theme) {
		int sx = x;
		for (int i = 0; i < SUB_KEYS.length; i++) {
			String lbl = Draw.tr(SUB_KEYS[i]);
			int sw = font.width(lbl) + 12;
			Draw.drawButton(g, font, sx, y + 2, sw, 18, lbl, false, i == subTab, Draw.inRect(mx, my, sx, y + 2, sw, 18),
					false, theme);
			sx += sw + 4;
		}

		int listY = (subTab >= 2) ? y + 50 : y + 28;
		int btnW = actionBtnW();
		if (subTab == 2) {
			Draw.drawButton(g, font, x + w - btnW, y + 26, btnW, 18, Draw.tr("soundsync.action.create_playlist"), false,
					false, Draw.inRect(mx, my, x + w - btnW, y + 26, btnW, 18), false, theme);
		} else if (subTab == 3) {
			Draw.drawButton(g, font, x + w - btnW, y + 26, btnW, 18, Draw.tr("soundsync.action.add_radio"), false,
					false, Draw.inRect(mx, my, x + w - btnW, y + 26, btnW, 18), false, theme);
		} else if (subTab == 4) {
			Draw.drawButton(g, font, x + w - btnW, y + 26, btnW, 18, Draw.tr("soundsync.action.load_folder"), false,
					false, Draw.inRect(mx, my, x + w - btnW, y + 26, btnW, 18), false, theme);
		}

		int listH = h - (listY - y) - 2;
		int rowH = 22;
		int visibleRows = Math.max(1, listH / rowH);

		if (subTab == 2) {
			List<Playlist> pls = controller.library().playlists();
			if (pls.isEmpty()) {
				g.text(font, Draw.tr("soundsync.label.empty_list"), x + 2, listY + 6, theme.textMuted(), false);
				return;
			}
			int[] bw = playlistBtnWidths();
			int playW = bw[0];
			int addW = bw[1];
			int expW = bw[2];
			int delW = bw[3];
			int blockW = playW + addW + expW + delW + 12;
			Track cur = controller.queue().current();
			scrollOffset = Math.clamp(scrollOffset, 0, Math.max(0, pls.size() - visibleRows));
			for (int i = 0; i < visibleRows && scrollOffset + i < pls.size(); i++) {
				Playlist pl = pls.get(scrollOffset + i);
				int ry = listY + i * rowH;
				Draw.fillCard(g, x, ry, w, rowH - 2, theme.surface(), theme.border());
				int bx = x + w - blockW - 4;
				g.text(font, Draw.trimToWidth(font, pl.name() + " (" + pl.tracks().size() + ")", bx - x - 12), x + 6,
						ry + 6, theme.textPrimary(), false);
				Draw.drawButton(g, font, bx, ry + 2, playW, 16, Draw.tr("soundsync.action.play"), false, false,
						Draw.inRect(mx, my, bx, ry + 2, playW, 16), pl.tracks().isEmpty(), theme);
				int ax = bx + playW + 4;
				Draw.drawButton(g, font, ax, ry + 2, addW, 16, Draw.tr("soundsync.action.add_to_playlist"), false,
						false, Draw.inRect(mx, my, ax, ry + 2, addW, 16), cur == null, theme);
				int ex = ax + addW + 4;
				Draw.drawButton(g, font, ex, ry + 2, expW, 16, Draw.tr("soundsync.action.export_m3u"), false, false,
						Draw.inRect(mx, my, ex, ry + 2, expW, 16), false, theme);
				int dx = ex + expW + 4;
				Draw.drawButton(g, font, dx, ry + 2, delW, 16, Draw.tr("soundsync.action.delete"), false, false,
						Draw.inRect(mx, my, dx, ry + 2, delW, 16), false, theme);
			}
			return;
		}

		List<Track> items = switch (subTab) {
			case 0 -> controller.library().favorites();
			case 1 -> controller.library().history();
			case 3 -> controller.library().radios();
			default -> localCache;
		};
		if (items.isEmpty()) {
			g.text(font, Draw.tr("soundsync.label.empty_list"), x + 2, listY + 6, theme.textMuted(), false);
			return;
		}
		int[] bw = trackBtnWidths();
		int playW = bw[0];
		int qW = bw[1];
		int delW = bw[2];
		boolean showDel = subTab == 3;
		int blockW = showDel ? playW + qW + delW + 8 : playW + qW + 4;
		scrollOffset = Math.clamp(scrollOffset, 0, Math.max(0, items.size() - visibleRows));
		for (int i = 0; i < visibleRows && scrollOffset + i < items.size(); i++) {
			Track t = items.get(scrollOffset + i);
			int ry = listY + i * rowH;
			Draw.fillCard(g, x, ry, w, rowH - 2, theme.surface(), theme.border());
			int bx = x + w - blockW - 4;
			g.text(font, Draw.trimToWidth(font, t.title(), bx - x - 12), x + 6, ry + 6, theme.textPrimary(), false);
			Draw.drawButton(g, font, bx, ry + 2, playW, 16, Draw.tr("soundsync.action.play"), false, false,
					Draw.inRect(mx, my, bx, ry + 2, playW, 16), false, theme);
			int qx = bx + playW + 4;
			Draw.drawButton(g, font, qx, ry + 2, qW, 16, Draw.tr("soundsync.action.queue"), false, false,
					Draw.inRect(mx, my, qx, ry + 2, qW, 16), false, theme);
			if (showDel) {
				int dx = qx + qW + 4;
				Draw.drawButton(g, font, dx, ry + 2, delW, 16, Draw.tr("soundsync.action.delete"), false, false,
						Draw.inRect(mx, my, dx, ry + 2, delW, 16), false, theme);
			}
		}
	}

	public boolean mouseClicked(double mx, double my, int x, int y, int w, int h) {
		int sx = x;
		for (int i = 0; i < SUB_KEYS.length; i++) {
			int sw = font.width(Draw.tr(SUB_KEYS[i])) + 12;
			if (Draw.inRect(mx, my, sx, y + 2, sw, 18)) {
				subTab = i;
				scrollOffset = 0;
				updateHints();
				setVisible(true);
				if (subTab == 4 && localCache.isEmpty()) {
					String dir = controller.configManager().get().localMusicDir;
					if (!dir.isEmpty()) {
						primaryBox.setValue(dir);
						loadLocal(dir);
					}
				}
				return true;
			}
			sx += sw + 4;
		}

		int btnW = actionBtnW();
		if (subTab == 2 && Draw.inRect(mx, my, x + w - btnW, y + 26, btnW, 18)) {
			String name = primaryBox.getValue().trim();
			if (!name.isEmpty()) {
				controller.library().createPlaylist(name, List.of());
				primaryBox.setValue("");
			}
			return true;
		}
		if (subTab == 3 && Draw.inRect(mx, my, x + w - btnW, y + 26, btnW, 18)) {
			String name = primaryBox.getValue().trim();
			String url = secondaryBox.getValue().trim();
			if (!url.isEmpty()) {
				controller.library().addRadio(name, url);
				primaryBox.setValue("");
				secondaryBox.setValue("");
			}
			return true;
		}
		if (subTab == 4 && Draw.inRect(mx, my, x + w - btnW, y + 26, btnW, 18)) {
			loadLocal(primaryBox.getValue().trim());
			return true;
		}

		int listY = (subTab >= 2) ? y + 50 : y + 28;
		int listH = h - (listY - y) - 2;
		int rowH = 22;
		int visibleRows = Math.max(1, listH / rowH);
		if (subTab == 2) {
			List<Playlist> pls = controller.library().playlists();
			int[] bw = playlistBtnWidths();
			int playW = bw[0];
			int addW = bw[1];
			int expW = bw[2];
			int delW = bw[3];
			int blockW = playW + addW + expW + delW + 12;
			Track cur = controller.queue().current();
			for (int i = 0; i < visibleRows && scrollOffset + i < pls.size(); i++) {
				Playlist pl = pls.get(scrollOffset + i);
				int ry = listY + i * rowH;
				int bx = x + w - blockW - 4;
				int ax = bx + playW + 4;
				int ex = ax + addW + 4;
				int dx = ex + expW + 4;
				if (Draw.inRect(mx, my, bx, ry + 2, playW, 16) && !pl.tracks().isEmpty()) {
					controller.playTrackNow(pl.tracks().get(0));
					if (pl.tracks().size() > 1) {
						controller.queue().enqueue(pl.tracks().subList(1, pl.tracks().size()), true,
								controller.configManager().get().maxQueueSize);
					}
					return true;
				}
				if (cur != null && Draw.inRect(mx, my, ax, ry + 2, addW, 16)) {
					controller.library().addToPlaylist(pl.id(), cur);
					controller.showToast(Draw.tr("soundsync.toast.queued", cur.title()), 2500L);
					return true;
				}
				if (Draw.inRect(mx, my, ex, ry + 2, expW, 16)) {
					exportPlaylist(pl);
					return true;
				}
				if (Draw.inRect(mx, my, dx, ry + 2, delW, 16)) {
					controller.library().removePlaylist(pl.id());
					return true;
				}
			}
			return false;
		}

		List<Track> items = switch (subTab) {
			case 0 -> controller.library().favorites();
			case 1 -> controller.library().history();
			case 3 -> controller.library().radios();
			default -> localCache;
		};
		int[] bw = trackBtnWidths();
		int playW = bw[0];
		int qW = bw[1];
		int delW = bw[2];
		boolean showDel = subTab == 3;
		int blockW = showDel ? playW + qW + delW + 8 : playW + qW + 4;
		for (int i = 0; i < visibleRows && scrollOffset + i < items.size(); i++) {
			Track t = items.get(scrollOffset + i);
			int ry = listY + i * rowH;
			int bx = x + w - blockW - 4;
			int qx = bx + playW + 4;
			if (Draw.inRect(mx, my, bx, ry + 2, playW, 16)) {
				controller.playTrackNow(t);
				return true;
			}
			if (Draw.inRect(mx, my, qx, ry + 2, qW, 16)) {
				controller.enqueueTrack(t, false);
				return true;
			}
			if (showDel && Draw.inRect(mx, my, qx + qW + 4, ry + 2, delW, 16)) {
				controller.library().removeRadio(scrollOffset + i);
				return true;
			}
		}
		return false;
	}

	private int[] playlistBtnWidths() {
		return new int[]{Math.max(36, font.width(Draw.tr("soundsync.action.play")) + 10),
				Math.max(34, font.width(Draw.tr("soundsync.action.add_to_playlist")) + 10),
				Math.max(54, font.width(Draw.tr("soundsync.action.export_m3u")) + 10),
				Math.max(42, font.width(Draw.tr("soundsync.action.delete")) + 10)};
	}

	private int[] trackBtnWidths() {
		return new int[]{Math.max(36, font.width(Draw.tr("soundsync.action.play")) + 10),
				Math.max(40, font.width(Draw.tr("soundsync.action.queue")) + 10),
				Math.max(42, font.width(Draw.tr("soundsync.action.delete")) + 10)};
	}

	public boolean scroll(double delta) {
		scrollOffset = Math.max(0, scrollOffset - (int) Math.signum(delta));
		return true;
	}

	private void updateHints() {
		if (subTab == 2) {
			primaryBox.setHint(Component.translatable("soundsync.label.playlist_name_hint"));
		} else if (subTab == 3) {
			primaryBox.setHint(Component.translatable("soundsync.label.radio_name_hint"));
			secondaryBox.setHint(Component.translatable("soundsync.label.radio_url_hint"));
		} else if (subTab == 4) {
			primaryBox.setHint(Component.translatable("soundsync.label.folder_hint"));
		}
	}

	private void loadLocal(String pathStr) {
		if (pathStr.isEmpty()) {
			return;
		}
		Path p;
		try {
			p = Path.of(pathStr);
		} catch (InvalidPathException ex) {
			localCache = List.of();
			return;
		}
		if (pathStr.toLowerCase().endsWith(".m3u") || pathStr.toLowerCase().endsWith(".m3u8")) {
			try {
				localCache = PlaylistFiles.parseM3u(p);
				controller.showToast(Draw.tr("soundsync.toast.imported", localCache.size()), 3000L);
			} catch (IOException ex) {
				localCache = List.of();
			}
			return;
		}
		controller.configManager().get().localMusicDir = pathStr;
		controller.configManager().save();
		localCache = LocalFiles.load(p);
	}

	private void exportPlaylist(Playlist pl) {
		try {
			String m3u = PlaylistFiles.toM3u(pl.name(), pl.tracks());
			Path out = Path.of(System.getProperty("user.home"), pl.name().replaceAll("[^A-Za-z0-9_-]", "_") + ".m3u");
			Files.writeString(out, m3u, StandardCharsets.UTF_8);
			controller.showToast(Draw.tr("soundsync.toast.exported", out.getFileName().toString()), 3500L);
		} catch (IOException ignored) {
		}
	}
}

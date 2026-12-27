package com.rijz.soundsync.gui;

import com.rijz.soundsync.config.ThemeTokens;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.function.Consumer;

public final class Dropdown {
	public static final int ROW_H = 18;
	public static final int GRID_ROW_H = 20;

	private boolean open;
	private int scroll;
	private int cols = 1;
	private int maxVisibleRows = 7;
	private int anchorX;
	private int anchorY;
	private int anchorW;
	private int anchorH;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private boolean multi;
	private List<Item> items = List.of();
	private Consumer<String> onSelect;

	public boolean isOpen() {
		return open;
	}

	public boolean close() {
		if (!open) {
			return false;
		}
		open = false;
		items = List.of();
		onSelect = null;
		return true;
	}

	public void openList(int x, int y, int w, int h, int screenW, int screenH, int cols, int maxVisible, boolean multi,
			List<Item> items, Consumer<String> onSelect) {
		this.anchorX = x;
		this.anchorY = y;
		this.anchorW = Math.max(60, w);
		this.anchorH = h;
		this.cols = Math.max(1, cols);
		this.maxVisibleRows = Math.max(1, maxVisible);
		this.multi = multi;
		this.items = items == null ? List.of() : items;
		this.onSelect = onSelect;
		this.scroll = 0;
		this.open = !this.items.isEmpty();
		if (this.open) {
			place(screenW, screenH);
		}
	}

	public void updateItems(List<Item> nextItems, int screenW, int screenH) {
		if (!open) {
			return;
		}
		this.items = nextItems == null ? List.of() : nextItems;
		if (this.items.isEmpty()) {
			close();
			return;
		}
		place(screenW, screenH);
	}

	public void render(GuiGraphicsExtractor g, Font font, int mx, int my, ThemeTokens theme) {
		if (!open || items.isEmpty()) {
			return;
		}
		g.nextStratum();
		Draw.fillCard(g, panelX, panelY, panelW, panelH, theme.surface(), theme.borderStrong());

		int totalRows = totalRows();
		int visRows = Math.min(totalRows, maxVisibleRows);
		scroll = Math.clamp(scroll, 0, Math.max(0, totalRows - visRows));
		boolean overflow = totalRows > visRows;
		int rowStep = cols > 1 ? GRID_ROW_H : ROW_H;
		int cellH = rowStep - (cols > 1 ? 3 : 2);
		int innerW = panelW - 8 - (overflow ? 6 : 0);
		int gap = 4;
		int cellW = cols > 1 ? Math.max(24, (innerW - gap * (cols - 1)) / cols) : innerW;

		int startIdx = scroll * cols;
		int endIdx = Math.min(items.size(), (scroll + visRows) * cols);
		for (int i = startIdx; i < endIdx; i++) {
			Item item = items.get(i);
			int rel = i - startIdx;
			int col = rel % cols;
			int row = rel / cols;
			int cx = panelX + 4 + col * (cellW + gap);
			int cy = panelY + 4 + row * rowStep;
			boolean hov = !item.disabled && Draw.inRect(mx, my, cx, cy, cellW, cellH);

			int bg = item.selected ? theme.raised() : (hov ? theme.hover() : theme.canvas());
			int bd = item.selected ? theme.accent() : (hov ? theme.borderStrong() : theme.border());
			int fg = item.disabled
					? theme.textMuted()
					: (item.selected ? theme.accent() : (hov ? theme.textPrimary() : theme.textSecondary()));
			Draw.fillCard(g, cx, cy, cellW, cellH, bg, bd);

			int textX = cx + 6;
			if (item.selected) {
				int dotY = cy + (cellH - 3) / 2;
				g.fill(cx + 6, dotY, cx + 9, dotY + 3, theme.accent());
				textX = cx + 13;
			}
			int badgeW = 0;
			if (item.badge != null && !item.badge.isEmpty()) {
				badgeW = Draw.inkWidth(font, item.badge) + 8;
				g.text(font, item.badge, cx + cellW - 5 - Draw.inkWidth(font, item.badge), Draw.centerTextY(cy, cellH),
						theme.textMuted(), false);
			}
			int maxLabelW = Math.max(8, cellW - (textX - cx) - 5 - badgeW);
			g.text(font, Draw.trimToWidth(font, item.label, maxLabelW), textX, Draw.centerTextY(cy, cellH), fg, false);
		}

		if (overflow) {
			int trackH = Math.max(12, panelH - 8);
			int thumbH = Math.max(14, trackH * visRows / totalRows);
			int thumbY = panelY + 4 + (trackH - thumbH) * scroll / Math.max(1, totalRows - visRows);
			g.fill(panelX + panelW - 6, panelY + 4, panelX + panelW - 4, panelY + 4 + trackH, theme.raised());
			g.fill(panelX + panelW - 6, thumbY, panelX + panelW - 4, thumbY + thumbH, theme.borderStrong());
		}
	}

	public boolean mouseClicked(double mx, double my) {
		if (!open) {
			return false;
		}
		if (!Draw.inRect(mx, my, panelX, panelY, panelW, panelH)) {
			close();
			return true;
		}
		int totalRows = totalRows();
		int visRows = Math.min(totalRows, maxVisibleRows);
		boolean overflow = totalRows > visRows;
		int rowStep = cols > 1 ? GRID_ROW_H : ROW_H;
		int cellH = rowStep - (cols > 1 ? 3 : 2);
		int innerW = panelW - 8 - (overflow ? 6 : 0);
		int gap = 4;
		int cellW = cols > 1 ? Math.max(24, (innerW - gap * (cols - 1)) / cols) : innerW;

		int startIdx = scroll * cols;
		int endIdx = Math.min(items.size(), (scroll + visRows) * cols);
		for (int i = startIdx; i < endIdx; i++) {
			Item item = items.get(i);
			int rel = i - startIdx;
			int col = rel % cols;
			int row = rel / cols;
			int cx = panelX + 4 + col * (cellW + gap);
			int cy = panelY + 4 + row * rowStep;
			if (!item.disabled && Draw.inRect(mx, my, cx, cy, cellW, cellH)) {
				Consumer<String> cb = onSelect;
				if (cb != null) {
					cb.accept(item.id);
				}
				if (!multi) {
					close();
				}
				return true;
			}
		}
		return true;
	}

	public boolean scroll(double delta) {
		if (!open) {
			return false;
		}
		int maxScroll = Math.max(0, totalRows() - Math.min(totalRows(), maxVisibleRows));
		if (maxScroll <= 0) {
			return true;
		}
		scroll = Math.clamp(scroll - (int) Math.signum(delta), 0, maxScroll);
		return true;
	}

	private int totalRows() {
		return (items.size() + cols - 1) / cols;
	}

	private void place(int screenW, int screenH) {
		int[] box = computePanelBounds(anchorX, anchorY, anchorW, anchorH, screenW, screenH, totalRows(),
				maxVisibleRows, cols > 1 ? GRID_ROW_H : ROW_H);
		panelX = box[0];
		panelY = box[1];
		panelW = box[2];
		panelH = box[3];
	}

	// flip up if tight below
	public static int[] computePanelBounds(int ax, int ay, int aw, int ah, int screenW, int screenH, int totalRows,
			int maxVisibleRows, int rowStep) {
		int visRows = Math.max(1, Math.min(totalRows, maxVisibleRows));
		int ph = visRows * rowStep + 5;
		int pw = Math.min(Math.max(84, aw), Math.max(84, screenW - 8));
		int px = Math.clamp(ax, 4, Math.max(4, screenW - pw - 4));
		int below = screenH - (ay + ah + 2) - 4;
		int above = ay - 6;
		int py;
		if (below >= ph || below >= above) {
			py = ay + ah + 2;
			if (py + ph > screenH - 4) {
				py = Math.max(4, screenH - ph - 4);
			}
		} else {
			py = Math.max(4, ay - ph - 2);
		}
		return new int[]{px, py, pw, ph};
	}

	public static void drawTrigger(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label,
			boolean highlighted, boolean isOpen, boolean hovered, ThemeTokens theme) {
		int bg = (hovered || isOpen) ? theme.hover() : theme.raised();
		int bd = (highlighted || isOpen) ? theme.accent() : theme.border();
		int fg = (highlighted || isOpen) ? theme.accent() : (hovered ? theme.textPrimary() : theme.textSecondary());
		Draw.fillCard(g, x, y, w, h, bg, bd);
		int maxW = Math.max(12, w - 20);
		String fit = Draw.trimToWidth(font, label, maxW);
		g.text(font, fit, x + 6, Draw.centerTextY(y, h), fg, false);
		Draw.drawChevron(g, x + w - 9, y + h / 2, isOpen, (highlighted || isOpen) ? theme.accent() : theme.textMuted());
	}

	public record Item(String id, String label, String badge, boolean selected, boolean disabled) {
	}
}

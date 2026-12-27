package com.rijz.soundsync.gui;

import com.rijz.soundsync.config.ThemeTokens;
import com.rijz.soundsync.config.VideoFit;
import com.rijz.soundsync.config.VideoLayout;
import com.rijz.soundsync.core.SponsorSegment;
import com.rijz.soundsync.enrich.AlbumArt;
import com.rijz.soundsync.video.VideoFrame;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class Draw {
	private Draw() {
	}

	public static void fillCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg, int border) {
		if (w <= 0 || h <= 0) {
			return;
		}
		g.fill(x, y, x + w, y + h, bg);
		if ((border >>> 24) > 0) {
			drawOutline(g, x, y, w, h, border);
		}
	}

	public static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + 1, color);
		g.fill(x, y + h - 1, x + w, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	public static void drawArt(GuiGraphicsExtractor g, AlbumArt.ArtEntry art, int x, int y, int size,
			ThemeTokens theme) {
		if (art != null && art.textureId() != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, art.textureId(), x, y, 0.0f, 0.0f, size, size, size, size);
			// thin border keeps dark art readable
			drawOutline(g, x + 1, y + 1, size - 2, size - 2, theme.imageOutline());
		} else {
			fillCard(g, x, y, size, size, theme.raised(), theme.border());
			drawWaveformGlyph(g, x + size / 2, y + size / 2, Math.max(8, size / 3), theme.textMuted());
		}
	}

	public static void drawVideoFrame(GuiGraphicsExtractor g, VideoFrame frame, int x, int y, int w, int h,
			VideoFit fit, double opacity, boolean border, ThemeTokens theme) {
		if (w <= 0 || h <= 0) {
			return;
		}
		int alpha = Math.clamp((int) Math.round(opacity * 255.0), 32, 255);
		int bg = (alpha << 24);
		g.fill(x, y, x + w, y + h, bg);
		if (frame != null && frame.textureId() != null && frame.texW() > 0 && frame.texH() > 0) {
			float[] r = VideoLayout.computeBlit(x, y, w, h, frame.texW(), frame.texH(), fit);
			int tint = (alpha << 24) | 0x00FFFFFF;
			g.blit(RenderPipelines.GUI_TEXTURED, frame.textureId(), Math.round(r[0]), Math.round(r[1]), r[4], r[5],
					Math.round(r[2]), Math.round(r[3]), Math.max(1, Math.round(r[6])), Math.max(1, Math.round(r[7])),
					frame.texW(), frame.texH(), tint);
		}
		if (border) {
			drawOutline(g, x, y, w, h, ThemeTokens.withAlpha(theme.borderStrong(), (float) opacity));
		}
	}

	public static void drawWaveformGlyph(GuiGraphicsExtractor g, int cx, int cy, int span, int color) {
		int[] heights = {4, 9, 13, 8, 5};
		int bw = Math.max(1, span / 10);
		int gap = Math.max(1, bw);
		int totalW = heights.length * bw + (heights.length - 1) * gap;
		int startX = cx - totalW / 2;
		for (int i = 0; i < heights.length; i++) {
			int bh = Math.max(2, heights[i] * span / 16);
			int bx = startX + i * (bw + gap);
			g.fill(bx, cy - bh / 2, bx + bw, cy + (bh + 1) / 2, color);
		}
	}

	public static void drawSpectrum(GuiGraphicsExtractor g, float[] bars, int x, int y, int w, int h, int color,
			int idleColor) {
		if (bars == null || bars.length == 0 || w <= 0 || h <= 0) {
			return;
		}
		int n = bars.length;
		int gap = 2;
		int bw = Math.max(1, (w - (n - 1) * gap) / n);
		int used = n * bw + (n - 1) * gap;
		int sx = x + Math.max(0, (w - used) / 2);
		for (int i = 0; i < n; i++) {
			float v = Math.clamp(bars[i], 0.0f, 1.0f);
			int bh = Math.max(2, Math.round(v * h));
			int bx = sx + i * (bw + gap);
			g.fill(bx, y + h - bh, bx + bw, y + h, v > 0.08f ? color : idleColor);
		}
	}

	public static void drawSeekBar(GuiGraphicsExtractor g, int x, int y, int w, int h, double posSec, double durSec,
			List<SponsorSegment> segments, ThemeTokens theme, boolean hovered) {
		int trackY = y + h / 2 - 1;
		g.fill(x, trackY, x + w, trackY + 2, theme.raised());
		if (durSec > 0.0 && segments != null) {
			for (SponsorSegment seg : segments) {
				int sx = x + (int) Math.round(Math.clamp(seg.startSec() / durSec, 0.0, 1.0) * w);
				int ex = x + (int) Math.round(Math.clamp(seg.endSec() / durSec, 0.0, 1.0) * w);
				if (ex > sx) {
					g.fill(sx, trackY, ex, trackY + 2, 0xFF7FA6D6);
				}
			}
		}
		double ratio = durSec > 0.0 ? Math.clamp(posSec / durSec, 0.0, 1.0) : 0.0;
		int fillW = (int) Math.round(ratio * w);
		if (fillW > 0) {
			g.fill(x, trackY, x + fillW, trackY + 2, theme.accent());
		}
		if (hovered && durSec > 0.0) {
			int kx = Math.clamp(x + fillW - 3, x, x + w - 6);
			g.fill(kx, y + h / 2 - 3, kx + 6, y + h / 2 + 3, theme.textPrimary());
		}
	}

	public static void drawButton(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label,
			boolean primary, boolean active, boolean hovered, boolean disabled, ThemeTokens theme) {
		int bg;
		int fg;
		int border = theme.border();
		if (disabled) {
			bg = theme.surface();
			fg = theme.textMuted();
		} else if (primary) {
			bg = hovered ? 0xFFFFFFFF : theme.primaryFill();
			fg = theme.primaryInk();
			border = 0;
		} else if (active) {
			bg = hovered ? theme.hover() : theme.raised();
			fg = theme.accent();
			border = theme.accent();
		} else {
			bg = hovered ? theme.hover() : theme.raised();
			fg = hovered ? theme.textPrimary() : theme.textSecondary();
		}
		fillCard(g, x, y, w, h, bg, border);
		String fit = trimToWidth(font, label, Math.max(4, w - 6));
		int tx = centerTextX(font, x, w, fit);
		int ty = centerTextY(y, h);
		g.text(font, fit, tx, ty, fg, false);
	}

	public static int inkWidth(Font font, String text) {
		return text == null || text.isEmpty() ? 0 : Math.max(0, font.width(text) - 1);
	}

	public static int centerTextX(Font font, int x, int w, String text) {
		return x + (w - inkWidth(font, text)) / 2;
	}

	public static int centerTextY(int y, int h) {
		// MC bitmap caps and digits fill rows 0..6 (7px), not lineHeight (9px)
		return y + (h - 7) / 2;
	}

	public static void drawChevron(GuiGraphicsExtractor g, int cx, int cy, boolean up, int color) {
		if (up) {
			g.fill(cx, cy - 2, cx + 1, cy - 1, color);
			g.fill(cx - 1, cy - 1, cx + 2, cy, color);
			g.fill(cx - 2, cy, cx - 1, cy + 1, color);
			g.fill(cx + 2, cy, cx + 3, cy + 1, color);
		} else {
			g.fill(cx - 2, cy - 1, cx - 1, cy, color);
			g.fill(cx + 2, cy - 1, cx + 3, cy, color);
			g.fill(cx - 1, cy, cx + 2, cy + 1, color);
			g.fill(cx, cy + 1, cx + 1, cy + 2, color);
		}
	}

	public static String trimToWidth(Font font, String text, int maxW) {
		if (text == null || maxW <= 0) {
			return "";
		}
		if (font.width(text) <= maxW) {
			return text;
		}
		String ellipsis = "\u2026";
		int ew = font.width(ellipsis);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (font.width(sb.toString() + c) + ew > maxW) {
				break;
			}
			sb.append(c);
		}
		return sb.append(ellipsis).toString();
	}

	public static String marqueeText(Font font, String text, int maxW, boolean enabled) {
		if (text == null || font.width(text) <= maxW) {
			return text == null ? "" : text;
		}
		if (!enabled) {
			return trimToWidth(font, text, maxW);
		}
		// pause before scrolling
		String padded = text + "   \u2022   ";
		int holdSteps = 14;
		int total = padded.length() + holdSteps;
		int phase = (int) ((System.currentTimeMillis() / 240L) % total);
		int step = phase < holdSteps ? 0 : phase - holdSteps;
		if (step == 0) {
			return trimToWidth(font, text, maxW);
		}
		String rotated = padded.substring(step) + padded.substring(0, step);
		return trimToWidth(font, rotated, maxW);
	}

	public static boolean inRect(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	public static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}
}

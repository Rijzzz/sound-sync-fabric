package com.rijz.soundsync.config;

public record ThemeTokens(int canvas, int surface, int raised, int hover, int border, int borderStrong, int textPrimary,
		int textSecondary, int textMuted, int accent, int primaryFill, int primaryInk, int success, int warning,
		int danger, int imageOutline) {

	public static final ThemeTokens GRAPHITE = new ThemeTokens(0xF00F1012, 0xFF16171A, 0xFF1E2024, 0xFF272A30,
			0x18FFFFFF, 0x38FFFFFF, 0xFFF2F3F5, 0xFFA6A9B0, 0xFF72767F, 0xFFD4A15F, 0xFFF2F3F5, 0xFF0F1012, 0xFF5CA87E,
			0xFFD4A15F, 0xFFD06A6A, 0x1AFFFFFF);

	public static final ThemeTokens OBSIDIAN = new ThemeTokens(0xF408090B, 0xFF101114, 0xFF17191D, 0xFF202329,
			0x14FFFFFF, 0x30FFFFFF, 0xFFF0F1F3, 0xFF9EA2AA, 0xFF696D75, 0xFF7FA6D6, 0xFFF0F1F3, 0xFF08090B, 0xFF5CA87E,
			0xFFD4A15F, 0xFFD06A6A, 0x1AFFFFFF);

	public static final ThemeTokens HIGH_CONTRAST = new ThemeTokens(0xFA000000, 0xFF0E0E10, 0xFF1B1B1E, 0xFF2A2A2F,
			0x66FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFD4D4D8, 0xFFA1A1AA, 0xFFF4C562, 0xFFFFFFFF, 0xFF000000, 0xFF74D69B,
			0xFFF4C562, 0xFFFF7A7A, 0x40FFFFFF);

	public static final ThemeTokens VANILLA = new ThemeTokens(0xEA1D1D1D, 0xFF2A2A2A, 0xFF383838, 0xFF474747,
			0xFF5E5E5E, 0xFFA0A0A0, 0xFFFFFFFF, 0xFFC8C8C8, 0xFF8F8F8F, 0xFF6BB35A, 0xFFEDEDED, 0xFF1D1D1D, 0xFF6BB35A,
			0xFFE0B454, 0xFFD86868, 0x22FFFFFF);

	public static ThemeTokens of(ThemePreset preset, boolean dynamicAccent, int extractedAccent) {
		ThemeTokens base = switch (preset == null ? ThemePreset.GRAPHITE : preset) {
			case GRAPHITE -> GRAPHITE;
			case OBSIDIAN -> OBSIDIAN;
			case HIGH_CONTRAST -> HIGH_CONTRAST;
			case VANILLA -> VANILLA;
		};
		if (!dynamicAccent || extractedAccent == 0) {
			return base;
		}
		return new ThemeTokens(base.canvas, base.surface, base.raised, base.hover, base.border, base.borderStrong,
				base.textPrimary, base.textSecondary, base.textMuted,
				ensureReadableAccent(extractedAccent, base.surface), base.primaryFill, base.primaryInk, base.success,
				base.warning, base.danger, base.imageOutline);
	}

	public static int withAlpha(int argb, float opacity) {
		int a = Math.round(((argb >>> 24) & 0xFF) * Math.clamp(opacity, 0.0f, 1.0f));
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	public static double contrastRatio(int c1, int c2) {
		double l1 = relativeLuminance(c1);
		double l2 = relativeLuminance(c2);
		double bright = Math.max(l1, l2);
		double dark = Math.min(l1, l2);
		return (bright + 0.05) / (dark + 0.05);
	}

	private static double relativeLuminance(int argb) {
		double r = channelLinear((argb >> 16) & 0xFF);
		double g = channelLinear((argb >> 8) & 0xFF);
		double b = channelLinear(argb & 0xFF);
		return 0.2126 * r + 0.7152 * g + 0.0722 * b;
	}

	private static double channelLinear(int val) {
		double s = val / 255.0;
		return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
	}

	// lighten dark cover colors so text/bars stay readable on dark surfaces
	private static int ensureReadableAccent(int rgb, int bg) {
		int color = 0xFF000000 | (rgb & 0x00FFFFFF);
		int tries = 0;
		while (contrastRatio(color, bg) < 4.5 && tries < 12) {
			int r = Math.min(255, ((color >> 16) & 0xFF) + 16);
			int g = Math.min(255, ((color >> 8) & 0xFF) + 16);
			int b = Math.min(255, (color & 0xFF) + 16);
			color = 0xFF000000 | (r << 16) | (g << 8) | b;
			tries++;
		}
		return color;
	}
}

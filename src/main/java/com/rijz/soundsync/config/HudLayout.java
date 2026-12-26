package com.rijz.soundsync.config;

public final class HudLayout {
	public boolean enabled = true;
	public String style = HudStyle.COMPACT_PILL.id();
	public String anchor = HudAnchor.TOP_LEFT.id();
	public double xRatio = 0.015;
	public double yRatio = 0.025;
	public double scale = 1.0;
	public double opacity = 0.92;
	public boolean showArt = true;
	public boolean showProgress = true;
	public boolean showVisualizer = true;
	public boolean showNextTrack = true;
	public boolean showOnlyWhenPlaying = true;
	public boolean showToasts = true;
	public boolean marquee = true;
	public boolean snapToGrid = true;

	public HudStyle styleEnum() {
		return HudStyle.fromId(style);
	}

	public HudAnchor anchorEnum() {
		return HudAnchor.fromId(anchor);
	}

	public void clamp() {
		xRatio = clampDouble(xRatio, 0.0, 1.0, 0.015);
		yRatio = clampDouble(yRatio, 0.0, 1.0, 0.025);
		scale = clampDouble(scale, 0.5, 2.0, 1.0);
		opacity = clampDouble(opacity, 0.2, 1.0, 0.92);
		style = HudStyle.fromId(style).id();
		anchor = HudAnchor.fromId(anchor).id();
	}

	public int resolveX(int screenW, int widgetW) {
		int margin = 8;
		int maxX = Math.max(0, screenW - widgetW);
		return switch (anchorEnum()) {
			case TOP_LEFT, BOTTOM_LEFT -> Math.min(margin, maxX);
			case TOP_RIGHT, BOTTOM_RIGHT -> Math.max(0, screenW - widgetW - margin);
			case TOP_CENTER -> Math.max(0, (screenW - widgetW) / 2);
			case CUSTOM -> Math.round((float) (xRatio * maxX));
		};
	}

	public int resolveY(int screenH, int widgetH) {
		int margin = 8;
		int maxY = Math.max(0, screenH - widgetH);
		return switch (anchorEnum()) {
			case TOP_LEFT, TOP_RIGHT, TOP_CENTER -> Math.min(margin, maxY);
			case BOTTOM_LEFT, BOTTOM_RIGHT -> Math.max(0, screenH - widgetH - margin);
			case CUSTOM -> Math.round((float) (yRatio * maxY));
		};
	}

	private static double clampDouble(double val, double min, double max, double fallback) {
		if (!Double.isFinite(val)) {
			return fallback;
		}
		return Math.clamp(val, min, max);
	}
}

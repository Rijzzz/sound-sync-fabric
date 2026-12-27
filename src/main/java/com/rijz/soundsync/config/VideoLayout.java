package com.rijz.soundsync.config;

public final class VideoLayout {
	public static final int MIN_W = 96;
	public static final int MIN_H = 54;

	public String mode = VideoMode.OFF.id();
	public String quality = VideoQuality.AUTO.id();
	public String fps = VideoFps.SOURCE.id();
	public String renderCap = RenderCap.WINDOW.id();
	public String fit = VideoFit.FIT.id();
	public boolean aspectLock = true;
	public double xRatio = 0.98;
	public double yRatio = 0.96;
	public double wRatio = 0.34;
	public double hRatio = 0.34;
	public double opacity = 0.96;
	public boolean showBorder = true;
	public boolean showTitle = true;
	public boolean showOverMenus = false;
	public boolean popOutOnClose = true;
	public boolean snapToGrid = false;

	public VideoMode modeEnum() {
		return VideoMode.fromId(mode);
	}

	public VideoQuality qualityEnum() {
		return VideoQuality.fromId(quality);
	}

	public VideoFps fpsEnum() {
		return VideoFps.fromId(fps);
	}

	public RenderCap renderCapEnum() {
		return RenderCap.fromId(renderCap);
	}

	public VideoFit fitEnum() {
		return VideoFit.fromId(fit);
	}

	public void clamp() {
		mode = VideoMode.fromId(mode).id();
		quality = VideoQuality.fromId(quality).id();
		fps = VideoFps.fromId(fps).id();
		renderCap = RenderCap.fromId(renderCap).id();
		fit = VideoFit.fromId(fit).id();
		xRatio = clampDouble(xRatio, 0.0, 1.0, 0.98);
		yRatio = clampDouble(yRatio, 0.0, 1.0, 0.96);
		wRatio = clampDouble(wRatio, 0.12, 0.98, 0.34);
		hRatio = clampDouble(hRatio, 0.12, 0.98, 0.34);
		opacity = clampDouble(opacity, 0.2, 1.0, 0.96);
	}

	public void resetPlacement() {
		xRatio = 0.98;
		yRatio = 0.96;
		wRatio = 0.34;
		hRatio = 0.34;
		opacity = 0.96;
		aspectLock = true;
		fit = VideoFit.FIT.id();
	}

	public void center(int screenW, int screenH, double aspect) {
		int[] r = resolveRect(screenW, screenH, aspect);
		int maxX = Math.max(1, screenW - r[2]);
		int maxY = Math.max(1, screenH - r[3]);
		xRatio = Math.clamp((screenW - r[2]) * 0.5 / maxX, 0.0, 1.0);
		yRatio = Math.clamp((screenH - r[3]) * 0.5 / maxY, 0.0, 1.0);
	}

	public int[] resolveRect(int screenW, int screenH, double srcAspect) {
		int safeW = Math.max(MIN_W, screenW);
		int safeH = Math.max(MIN_H, screenH);
		double aspect = Double.isFinite(srcAspect) && srcAspect > 0.2 && srcAspect < 5.0 ? srcAspect : (16.0 / 9.0);
		int w = Math.clamp((int) Math.round(safeW * wRatio), MIN_W, safeW);
		int h;
		if (aspectLock) {
			h = (int) Math.round(w / aspect);
			if (h > safeH) {
				h = safeH;
				w = Math.clamp((int) Math.round(h * aspect), MIN_W, safeW);
			}
			if (h < MIN_H) {
				h = Math.min(MIN_H, safeH);
				w = Math.clamp((int) Math.round(h * aspect), MIN_W, safeW);
			}
		} else {
			h = Math.clamp((int) Math.round(safeH * hRatio), MIN_H, safeH);
		}
		int maxX = Math.max(0, safeW - w);
		int maxY = Math.max(0, safeH - h);
		int x = (int) Math.round(xRatio * maxX);
		int y = (int) Math.round(yRatio * maxY);
		return new int[]{x, y, w, h};
	}

	public void setRect(int x, int y, int w, int h, int screenW, int screenH) {
		int safeW = Math.max(MIN_W, screenW);
		int safeH = Math.max(MIN_H, screenH);
		int cw = Math.clamp(w, MIN_W, safeW);
		int ch = Math.clamp(h, MIN_H, safeH);
		int maxX = Math.max(1, safeW - cw);
		int maxY = Math.max(1, safeH - ch);
		wRatio = Math.clamp(cw / (double) safeW, 0.12, 0.98);
		hRatio = Math.clamp(ch / (double) safeH, 0.12, 0.98);
		xRatio = Math.clamp(x / (double) maxX, 0.0, 1.0);
		yRatio = Math.clamp(y / (double) maxY, 0.0, 1.0);
	}

	public static int[] resizeBox(int[] start, int handleMask, double dx, double dy, int screenW, int screenH,
			boolean aspectLock, double aspect) {
		int left = start[0];
		int top = start[1];
		int right = start[0] + start[2];
		int bottom = start[1] + start[3];
		double safeAspect = Double.isFinite(aspect) && aspect > 0.2 && aspect < 5.0 ? aspect : (16.0 / 9.0);

		boolean mvL = (handleMask & 1) != 0;
		boolean mvR = (handleMask & 2) != 0;
		boolean mvT = (handleMask & 4) != 0;
		boolean mvB = (handleMask & 8) != 0;

		if (mvL) {
			left = (int) Math.round(Math.clamp(left + dx, 0, right - MIN_W));
		}
		if (mvR) {
			right = (int) Math.round(Math.clamp(right + dx, left + MIN_W, screenW));
		}
		if (mvT) {
			top = (int) Math.round(Math.clamp(top + dy, 0, bottom - MIN_H));
		}
		if (mvB) {
			bottom = (int) Math.round(Math.clamp(bottom + dy, top + MIN_H, screenH));
		}

		int w = right - left;
		int h = bottom - top;
		if (aspectLock) {
			if (mvL || mvR) {
				h = Math.clamp((int) Math.round(w / safeAspect), MIN_H, screenH);
				w = Math.clamp((int) Math.round(h * safeAspect), MIN_W, screenW);
			} else {
				w = Math.clamp((int) Math.round(h * safeAspect), MIN_W, screenW);
				h = Math.clamp((int) Math.round(w / safeAspect), MIN_H, screenH);
			}
			if (mvL) {
				left = Math.clamp(right - w, 0, screenW - w);
			} else {
				left = Math.clamp(left, 0, screenW - w);
			}
			if (mvT) {
				top = Math.clamp(bottom - h, 0, screenH - h);
			} else {
				top = Math.clamp(top, 0, screenH - h);
			}
		}
		return new int[]{left, top, w, h};
	}

	// {dstX, dstY, dstW, dstH, u, v, regW, regH}
	public static float[] computeBlit(int boxX, int boxY, int boxW, int boxH, int texW, int texH, VideoFit fit) {
		if (boxW <= 0 || boxH <= 0 || texW <= 0 || texH <= 0) {
			return new float[]{boxX, boxY, boxW, boxH, 0.0f, 0.0f, texW, texH};
		}
		double boxAspect = boxW / (double) boxH;
		double texAspect = texW / (double) texH;
		if (fit == VideoFit.STRETCH || Math.abs(boxAspect - texAspect) < 0.01) {
			return new float[]{boxX, boxY, boxW, boxH, 0.0f, 0.0f, texW, texH};
		}
		if (fit == VideoFit.FIT) {
			int dw;
			int dh;
			if (texAspect > boxAspect) {
				dw = boxW;
				dh = Math.max(1, (int) Math.round(boxW / texAspect));
			} else {
				dh = boxH;
				dw = Math.max(1, (int) Math.round(boxH * texAspect));
			}
			int dx = boxX + (boxW - dw) / 2;
			int dy = boxY + (boxH - dh) / 2;
			return new float[]{dx, dy, dw, dh, 0.0f, 0.0f, texW, texH};
		}
		float u = 0.0f;
		float v = 0.0f;
		float rw = texW;
		float rh = texH;
		if (texAspect > boxAspect) {
			rw = (float) (texH * boxAspect);
			u = (texW - rw) * 0.5f;
		} else {
			rh = (float) (texW / boxAspect);
			v = (texH - rh) * 0.5f;
		}
		return new float[]{boxX, boxY, boxW, boxH, u, v, rw, rh};
	}

	private static double clampDouble(double val, double min, double max, double fallback) {
		if (!Double.isFinite(val)) {
			return fallback;
		}
		return Math.clamp(val, min, max);
	}
}

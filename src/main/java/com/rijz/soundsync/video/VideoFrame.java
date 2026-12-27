package com.rijz.soundsync.video;

import net.minecraft.resources.Identifier;

public record VideoFrame(Identifier textureId, int texW, int texH, int srcW, int srcH, int srcFps) {
	public double aspect() {
		return srcH > 0 ? srcW / (double) srcH : (16.0 / 9.0);
	}
}

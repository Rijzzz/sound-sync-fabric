package com.rijz.soundsync.audio;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

public final class VanillaMusicDucker {
	private Float savedVolume;

	public void update(boolean shouldDuck) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.options == null) {
			return;
		}
		if (shouldDuck) {
			if (savedVolume == null) {
				savedVolume = mc.options.getSoundSourceVolume(SoundSource.MUSIC);
				if (savedVolume > 0.0f) {
					mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
				}
			}
		} else {
			restore();
		}
	}

	public void restore() {
		if (savedVolume == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.options != null) {
			mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(savedVolume.doubleValue());
		}
		savedVolume = null;
	}
}

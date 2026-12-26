package com.rijz.soundsync.platform;

import net.minecraft.client.KeyMapping;

import com.mojang.blaze3d.platform.InputConstants;

public final class KeyInput {
	private KeyInput() {
	}

	// isolated so 26.3 SDL migration (KEYSYM -> KEYBOARD) only touches this helper
	public static KeyMapping createUnboundKey(String translationKey, KeyMapping.Category cat) {
		return new KeyMapping(translationKey, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), cat);
	}
}

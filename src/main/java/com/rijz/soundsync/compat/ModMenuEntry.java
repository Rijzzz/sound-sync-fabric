package com.rijz.soundsync.compat;

import com.rijz.soundsync.ClientMain;
import com.rijz.soundsync.gui.MusicScreen;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public final class ModMenuEntry implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return parent -> new MusicScreen(ClientMain.player(), ClientMain.hudRenderer(), ClientMain.videoOverlay(), 6);
	}
}

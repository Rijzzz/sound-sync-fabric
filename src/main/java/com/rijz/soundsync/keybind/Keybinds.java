package com.rijz.soundsync.keybind;

import com.rijz.soundsync.config.HudLayout;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.gui.MiniBarScreen;
import com.rijz.soundsync.gui.MusicScreen;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.platform.KeyInput;
import com.rijz.soundsync.playback.MusicController;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class Keybinds {
	private static KeyMapping openGui;
	private static KeyMapping quickBar;
	private static KeyMapping playPause;
	private static KeyMapping skip;
	private static KeyMapping previous;
	private static KeyMapping volUp;
	private static KeyMapping volDown;
	private static KeyMapping toggleHud;
	private static KeyMapping toggleLyrics;
	private static KeyMapping favorite;

	private Keybinds() {
	}

	public static void register() {
		KeyMapping.Category cat = KeyMapping.Category
				.register(Identifier.fromNamespaceAndPath("soundsync", "controls"));
		// every keybind starts unbound so players pick their own keys
		openGui = reg("key.soundsync.open_gui", cat);
		quickBar = reg("key.soundsync.quick_bar", cat);
		playPause = reg("key.soundsync.play_pause", cat);
		skip = reg("key.soundsync.skip", cat);
		previous = reg("key.soundsync.previous", cat);
		volUp = reg("key.soundsync.volume_up", cat);
		volDown = reg("key.soundsync.volume_down", cat);
		toggleHud = reg("key.soundsync.toggle_hud", cat);
		toggleLyrics = reg("key.soundsync.toggle_lyrics", cat);
		favorite = reg("key.soundsync.favorite", cat);
	}

	public static void handleTicks(Minecraft mc, MusicController controller, HudOverlay hud) {
		if (mc == null) {
			return;
		}
		while (openGui.consumeClick()) {
			mc.gui.setScreen(new MusicScreen(controller, hud, 0));
		}
		while (quickBar.consumeClick()) {
			mc.gui.setScreen(new MiniBarScreen(controller, hud));
		}
		while (playPause.consumeClick()) {
			controller.togglePause();
		}
		while (skip.consumeClick()) {
			controller.skip();
		}
		while (previous.consumeClick()) {
			controller.previous();
		}
		while (volUp.consumeClick()) {
			controller.adjustVolume(5);
		}
		while (volDown.consumeClick()) {
			controller.adjustVolume(-5);
		}
		while (toggleHud.consumeClick()) {
			HudLayout layout = controller.configManager().get().hud;
			layout.enabled = !layout.enabled;
			controller.configManager().save();
		}
		while (toggleLyrics.consumeClick()) {
			HudLayout layout = controller.configManager().get().hud;
			if ("lyrics_strip".equals(layout.style)) {
				layout.style = "compact_pill";
			} else {
				layout.style = "lyrics_strip";
			}
			controller.configManager().save();
		}
		while (favorite.consumeClick()) {
			Track cur = controller.queue().current();
			if (cur != null) {
				boolean added = controller.library().toggleFavorite(cur);
				controller.showToast(Component
						.translatable(added ? "soundsync.toast.fav_added" : "soundsync.toast.fav_removed").getString(),
						2500L);
			}
		}
	}

	private static KeyMapping reg(String key, KeyMapping.Category cat) {
		return KeyMappingHelper.registerKeyMapping(KeyInput.createUnboundKey(key, cat));
	}
}

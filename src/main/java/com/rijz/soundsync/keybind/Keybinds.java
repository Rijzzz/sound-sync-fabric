package com.rijz.soundsync.keybind;

import com.rijz.soundsync.config.HudLayout;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.gui.MiniBarScreen;
import com.rijz.soundsync.gui.MusicScreen;
import com.rijz.soundsync.gui.VideoEditorScreen;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.platform.KeyInput;
import com.rijz.soundsync.playback.MusicPlayer;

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
	private static KeyMapping toggleVideo;
	private static KeyMapping popOutVideo;
	private static KeyMapping editVideo;

	private Keybinds() {
	}

	public static void register() {
		KeyMapping.Category cat = KeyMapping.Category
				.register(Identifier.fromNamespaceAndPath("soundsync", "controls"));
		// start unbound so nothing clashes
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
		toggleVideo = reg("key.soundsync.toggle_video", cat);
		popOutVideo = reg("key.soundsync.pop_out_video", cat);
		editVideo = reg("key.soundsync.edit_video", cat);
	}

	public static void handleTicks(Minecraft mc, MusicPlayer player, HudOverlay hud, VideoOverlay videoOverlay) {
		if (mc == null) {
			return;
		}
		while (openGui.consumeClick()) {
			mc.gui.setScreen(new MusicScreen(player, hud, videoOverlay, 0));
		}
		while (quickBar.consumeClick()) {
			mc.gui.setScreen(new MiniBarScreen(player, hud, videoOverlay));
		}
		while (playPause.consumeClick()) {
			player.togglePause();
		}
		while (skip.consumeClick()) {
			player.skip();
		}
		while (previous.consumeClick()) {
			player.previous();
		}
		while (volUp.consumeClick()) {
			player.adjustVolume(5);
		}
		while (volDown.consumeClick()) {
			player.adjustVolume(-5);
		}
		while (toggleHud.consumeClick()) {
			HudLayout layout = player.config().get().hud;
			layout.enabled = !layout.enabled;
			player.config().save();
		}
		while (toggleLyrics.consumeClick()) {
			HudLayout layout = player.config().get().hud;
			if ("lyrics_strip".equals(layout.style)) {
				layout.style = "compact_pill";
			} else {
				layout.style = "lyrics_strip";
			}
			player.config().save();
		}
		while (favorite.consumeClick()) {
			Track cur = player.queue().current();
			if (cur != null) {
				boolean added = player.library().toggleFavorite(cur);
				player.showToast(Component
						.translatable(added ? "soundsync.toast.fav_added" : "soundsync.toast.fav_removed").getString(),
						2500L);
			}
		}
		while (toggleVideo.consumeClick()) {
			player.toggleVideoMode();
		}
		while (popOutVideo.consumeClick()) {
			player.popOutVideo();
		}
		while (editVideo.consumeClick()) {
			mc.gui.setScreen(new VideoEditorScreen(player, videoOverlay, mc.gui.screen()));
		}
	}

	private static KeyMapping reg(String key, KeyMapping.Category cat) {
		return KeyMappingHelper.registerKeyMapping(KeyInput.createUnboundKey(key, cat));
	}
}

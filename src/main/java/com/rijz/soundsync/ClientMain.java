package com.rijz.soundsync;

import com.rijz.soundsync.command.Commands;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.keybind.Keybinds;
import com.rijz.soundsync.playback.MusicPlayer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class ClientMain implements ClientModInitializer {
	public static final String MOD_ID = "soundsync";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static MusicPlayer player;
	private static HudOverlay hudRenderer;
	private static VideoOverlay videoOverlay;

	@Override
	public void onInitializeClient() {
		Path cfgDir = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
		player = new MusicPlayer(cfgDir);
		hudRenderer = new HudOverlay(player);
		videoOverlay = new VideoOverlay(player);

		Keybinds.register();
		Commands.register(player, hudRenderer, videoOverlay);

		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
				Identifier.fromNamespaceAndPath(MOD_ID, "video_hud"), videoOverlay::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
				Identifier.fromNamespaceAndPath(MOD_ID, "player_hud"), hudRenderer::render);

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			player.tick();
			Keybinds.handleTicks(mc, player, hudRenderer, videoOverlay);
		});

		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> player.shutdown());
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			if (player != null) {
				player.shutdown();
			}
		}, "sound-sync-shutdown"));

		player.startupAsync();
		LOGGER.info("Sound Sync client initialized");
	}

	public static MusicPlayer player() {
		return player;
	}

	public static HudOverlay hudRenderer() {
		return hudRenderer;
	}

	public static VideoOverlay videoOverlay() {
		return videoOverlay;
	}
}

package com.rijz.soundsync;

import com.rijz.soundsync.command.Commands;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.keybind.Keybinds;
import com.rijz.soundsync.playback.MusicController;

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

	private static MusicController controller;
	private static HudOverlay hudRenderer;

	@Override
	public void onInitializeClient() {
		Path cfgDir = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
		controller = new MusicController(cfgDir);
		hudRenderer = new HudOverlay(controller);

		Keybinds.register();
		Commands.register(controller, hudRenderer);

		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
				Identifier.fromNamespaceAndPath(MOD_ID, "player_hud"), hudRenderer::render);

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			controller.tick();
			Keybinds.handleTicks(mc, controller, hudRenderer);
		});

		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> controller.shutdown());
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			if (controller != null) {
				controller.shutdown();
			}
		}, "sound-sync-shutdown"));

		controller.startupAsync();
		LOGGER.info("Sound Sync client initialized");
	}

	public static MusicController controller() {
		return controller;
	}

	public static HudOverlay hudRenderer() {
		return hudRenderer;
	}
}

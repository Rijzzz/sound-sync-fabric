package com.rijz.soundsync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rijz.soundsync.config.HudAnchor;
import com.rijz.soundsync.config.HudStyle;
import com.rijz.soundsync.config.ThemePreset;
import com.rijz.soundsync.core.FilterSpec;
import com.rijz.soundsync.core.RepeatMode;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

class SafetyTests {
	private static final List<String> FORBIDDEN = List.of("ServerPlayNetworking", "ClientPlayNetworking",
			"PayloadTypeRegistry", "org.lwjgl.glfw", "org.spongepowered.asm.mixin", "sendChat(", "sendCommand(",
			"minecraft:brand");

	@Test
	void strictlyClientSideZeroServerPacketsOrMixins() throws IOException {
		Path src = Path.of("src/main/java");
		try (Stream<Path> files = Files.walk(src)) {
			List<Path> javas = files.filter(p -> p.toString().endsWith(".java")).toList();
			assertFalse(javas.isEmpty());
			for (Path file : javas) {
				String body = Files.readString(file, StandardCharsets.UTF_8);
				for (String bad : FORBIDDEN) {
					assertFalse(body.contains(bad), "Forbidden token '" + bad + "' found in " + file);
				}
			}
		}

		JsonObject mod = JsonParser
				.parseString(Files.readString(Path.of("src/main/resources/fabric.mod.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();
		assertEquals("client", mod.get("environment").getAsString());
		assertFalse(mod.has("mixins"));
		JsonObject eps = mod.getAsJsonObject("entrypoints");
		assertFalse(eps.has("main"));
		assertFalse(eps.has("server"));
		assertTrue(eps.has("client"));
	}

	@Test
	void englishOnlyLangFileCoversCodeKeys() throws IOException {
		Path langDir = Path.of("src/main/resources/assets/soundsync/lang");
		try (Stream<Path> s = Files.list(langDir)) {
			List<Path> files = s.filter(p -> p.toString().endsWith(".json")).toList();
			assertEquals(List.of(langDir.resolve("en_us.json")), files);
		}
		JsonObject en = JsonParser.parseString(Files.readString(langDir.resolve("en_us.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();
		Set<String> enKeys = en.keySet();
		assertFalse(enKeys.isEmpty());
		for (String k : enKeys) {
			assertFalse(k.startsWith("soundsync.bot."), "Unused bot key left in en_us.json: " + k);
		}
		assertTrue(enKeys.contains("key.category.soundsync.controls"));
		assertFalse(enKeys.contains("category.soundsync.controls"));

		StringBuilder javaSrc = new StringBuilder();
		try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
			for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
				javaSrc.append(Files.readString(file, StandardCharsets.UTF_8)).append('\n');
			}
		}
		String allCode = javaSrc.toString();

		// check exact literals and dynamic enum keys referenced by code
		Pattern keyLit = Pattern.compile("\"(soundsync\\.[a-z0-9_.]+|key\\.soundsync\\.[a-z0-9_.]+)\"");
		Matcher m = keyLit.matcher(allCode);
		Set<String> checked = new HashSet<>();
		while (m.find()) {
			String key = m.group(1);
			if (key.endsWith(".")) {
				continue;
			}
			checked.add(key);
			assertTrue(enKeys.contains(key), "Missing key in en_us.json: " + key);
		}
		for (HudAnchor anchor : HudAnchor.values()) {
			assertTrue(enKeys.contains(anchor.langKey()), "Missing anchor key: " + anchor.langKey());
		}
		for (HudStyle style : HudStyle.values()) {
			assertTrue(enKeys.contains(style.langKey()), "Missing style key: " + style.langKey());
		}
		for (ThemePreset preset : ThemePreset.values()) {
			assertTrue(enKeys.contains(preset.langKey()), "Missing theme key: " + preset.langKey());
		}
		for (FilterSpec spec : FilterSpec.values()) {
			assertTrue(enKeys.contains(spec.langKey()), "Missing filter key: " + spec.langKey());
		}
		for (RepeatMode mode : RepeatMode.values()) {
			assertTrue(enKeys.contains("soundsync.loop." + mode.id()), "Missing loop key: " + mode.id());
		}
		assertFalse(checked.isEmpty());
	}
}

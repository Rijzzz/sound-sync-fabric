package com.rijz.soundsync.command;

import com.rijz.soundsync.config.RenderCap;
import com.rijz.soundsync.config.VideoFit;
import com.rijz.soundsync.config.VideoFps;
import com.rijz.soundsync.config.VideoMode;
import com.rijz.soundsync.config.VideoQuality;
import com.rijz.soundsync.core.FilterSpec;
import com.rijz.soundsync.core.Formatters;
import com.rijz.soundsync.core.Lyrics;
import com.rijz.soundsync.core.RepeatMode;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.gui.MusicScreen;
import com.rijz.soundsync.gui.VideoEditorScreen;
import com.rijz.soundsync.hud.HudOverlay;
import com.rijz.soundsync.hud.VideoOverlay;
import com.rijz.soundsync.playback.MusicPlayer;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import java.util.List;

public final class Commands {
	private Commands() {
	}

	public static void register(MusicPlayer player, HudOverlay hud, VideoOverlay videoOverlay) {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			registerTree(dispatcher, "soundsync", player, hud, videoOverlay);
			if (player.config().get().enableMusicAlias) {
				registerTree(dispatcher, "music", player, hud, videoOverlay);
			}
		});
	}

	private static void registerTree(CommandDispatcher<FabricClientCommandSource> dispatcher, String rootName,
			MusicPlayer c, HudOverlay hud, VideoOverlay videoOverlay) {
		LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal(rootName).executes(ctx -> {
			Minecraft mc = ctx.getSource().getClient();
			mc.execute(() -> mc.gui.setScreen(new MusicScreen(c, hud, videoOverlay, 0)));
			return 1;
		}).then(ClientCommands.literal("help").executes(ctx -> {
			reply(ctx.getSource(), "soundsync.cmd.help");
			return 1;
		})).then(ClientCommands.literal("play")
				.then(ClientCommands.argument("query", StringArgumentType.greedyString()).executes(ctx -> {
					c.playQueryAsync(StringArgumentType.getString(ctx, "query"), false);
					return 1;
				}))).then(ClientCommands.literal("playnext")
						.then(ClientCommands.argument("query", StringArgumentType.greedyString()).executes(ctx -> {
							c.playQueryAsync(StringArgumentType.getString(ctx, "query"), true);
							return 1;
						})))
				.then(ClientCommands.literal("pause").executes(ctx -> {
					c.pause();
					return 1;
				})).then(ClientCommands.literal("resume").executes(ctx -> {
					c.resume();
					return 1;
				})).then(ClientCommands.literal("skip").executes(ctx -> {
					c.skip();
					return 1;
				})).then(ClientCommands.literal("prev").executes(ctx -> {
					c.previous();
					return 1;
				})).then(ClientCommands.literal("stop").executes(ctx -> {
					c.stop();
					return 1;
				})).then(ClientCommands.literal("seek")
						.then(ClientCommands.argument("time", StringArgumentType.greedyString()).executes(ctx -> {
							Long sec = Formatters.parseTime(StringArgumentType.getString(ctx, "time"));
							if (sec == null) {
								ctx.getSource().sendError(Component.translatable("soundsync.cmd.seek_bad"));
								return 0;
							}
							c.seek(sec);
							reply(ctx.getSource(), "soundsync.cmd.seek", Formatters.formatDuration(sec));
							return 1;
						})))
				.then(ClientCommands.literal("volume")
						.then(ClientCommands.argument("level", IntegerArgumentType.integer(0, 200)).executes(ctx -> {
							int lvl = IntegerArgumentType.getInteger(ctx, "level");
							c.setVolume(lvl);
							reply(ctx.getSource(), "soundsync.cmd.volume", c.config().get().volume);
							return 1;
						})))
				.then(ClientCommands.literal("loop")
						.then(ClientCommands.argument("mode", StringArgumentType.word()).executes(ctx -> {
							RepeatMode mode = RepeatMode.fromId(StringArgumentType.getString(ctx, "mode"));
							c.setLoop(mode);
							reply(ctx.getSource(), "soundsync.cmd.loop", mode.id());
							return 1;
						})))
				.then(ClientCommands.literal("autoplay").executes(ctx -> {
					c.toggleAutoplay();
					reply(ctx.getSource(), "soundsync.cmd.autoplay",
							c.config().get().autoplay
									? Component.translatable("soundsync.action.on")
									: Component.translatable("soundsync.action.off"));
					return 1;
				})).then(ClientCommands.literal("filter")
						.then(ClientCommands.argument("name", StringArgumentType.word()).executes(ctx -> {
							String name = StringArgumentType.getString(ctx, "name");
							if ("clear".equalsIgnoreCase(name) || "none".equalsIgnoreCase(name)) {
								c.clearFilters();
								reply(ctx.getSource(), "soundsync.cmd.filter_set",
										Component.translatable("soundsync.action.off"));
								return 1;
							}
							FilterSpec spec = FilterSpec.fromId(name);
							if (spec != null) {
								c.toggleFilter(spec.id());
								boolean on = c.config().get().activeFilters.contains(spec.id());
								String state = Component
										.translatable(on ? "soundsync.action.on" : "soundsync.action.off").getString();
								reply(ctx.getSource(), "soundsync.cmd.filter_set",
										Component.translatable(spec.langKey()).getString() + " (" + state + ")");
								return 1;
							}
							ctx.getSource().sendError(Component.translatable("soundsync.cmd.filter_bad"));
							return 0;
						})))
				.then(ClientCommands.literal("queue").executes(ctx -> {
					Track cur = c.queue().current();
					if (cur == null) {
						reply(ctx.getSource(), "soundsync.cmd.queue_empty");
					} else {
						reply(ctx.getSource(), "soundsync.cmd.queue_head", cur.title(), c.queue().upcoming().size());
					}
					return 1;
				})).then(ClientCommands.literal("remove")
						.then(ClientCommands.argument("pos", IntegerArgumentType.integer(1)).executes(ctx -> {
							int pos = IntegerArgumentType.getInteger(ctx, "pos");
							if (!c.queue().removeAt(pos - 1)) {
								ctx.getSource().sendError(Component.translatable("soundsync.cmd.bad_pos"));
								return 0;
							}
							reply(ctx.getSource(), "soundsync.cmd.removed", pos);
							return 1;
						})))
				.then(ClientCommands.literal("move")
						.then(ClientCommands.argument("from", IntegerArgumentType.integer(1))
								.then(ClientCommands.argument("to", IntegerArgumentType.integer(1)).executes(ctx -> {
									int f = IntegerArgumentType.getInteger(ctx, "from");
									int t = IntegerArgumentType.getInteger(ctx, "to");
									if (!c.queue().move(f - 1, t - 1)) {
										ctx.getSource().sendError(Component.translatable("soundsync.cmd.bad_pos"));
										return 0;
									}
									reply(ctx.getSource(), "soundsync.cmd.moved", f, t);
									return 1;
								}))))
				.then(ClientCommands.literal("jump")
						.then(ClientCommands.argument("pos", IntegerArgumentType.integer(1)).executes(ctx -> {
							int pos = IntegerArgumentType.getInteger(ctx, "pos");
							if (pos < 1 || pos > c.queue().upcoming().size()) {
								ctx.getSource().sendError(Component.translatable("soundsync.cmd.bad_pos"));
								return 0;
							}
							c.jumpTo(pos - 1);
							return 1;
						})))
				.then(ClientCommands.literal("clear").executes(ctx -> {
					int n = c.queue().clearUpcoming();
					reply(ctx.getSource(), "soundsync.cmd.cleared", n);
					return 1;
				})).then(ClientCommands.literal("shuffle").executes(ctx -> {
					int n = c.queue().shuffle();
					reply(ctx.getSource(), "soundsync.cmd.shuffled", n);
					return 1;
				})).then(ClientCommands.literal("lyrics").executes(ctx -> {
					Lyrics lr = c.currentLyrics();
					if (lr == null || (!lr.hasSynced() && lr.plainLyrics().isBlank())) {
						reply(ctx.getSource(), "soundsync.cmd.lyrics_none");
						return 0;
					}
					if (lr.hasSynced()) {
						int idx = lr.activeIndex((long) (c.audio().positionSec() * 1000.0));
						if (idx >= 0) {
							reply(ctx.getSource(), "soundsync.cmd.lyrics_line", lr.syncedLines().get(idx).text());
							return 1;
						}
					}
					List<String> lines = List.of(lr.plainLyrics().split("\\r?\\n"));
					reply(ctx.getSource(), "soundsync.cmd.lyrics_line", lines.isEmpty() ? "" : lines.get(0));
					return 1;
				})).then(ClientCommands.literal("hud").executes(ctx -> {
					boolean next = !c.config().get().hud.enabled;
					c.config().get().hud.enabled = next;
					c.config().save();
					reply(ctx.getSource(), "soundsync.cmd.hud_toggle",
							next
									? Component.translatable("soundsync.action.on")
									: Component.translatable("soundsync.action.off"));
					return 1;
				})).then(ClientCommands.literal("sleep")
						.then(ClientCommands.argument("value", StringArgumentType.word()).executes(ctx -> {
							String v = StringArgumentType.getString(ctx, "value").toLowerCase();
							if ("off".equals(v) || "0".equals(v)) {
								c.sleepTimer().cancel();
								reply(ctx.getSource(), "soundsync.cmd.sleep_set",
										Component.translatable("soundsync.label.sleep_off"));
							} else if ("track".equals(v)) {
								c.sleepTimer().setEndOfTrack();
								reply(ctx.getSource(), "soundsync.cmd.sleep_set",
										Component.translatable("soundsync.label.sleep_track"));
							} else {
								try {
									int mins = Integer.parseInt(v);
									if (mins <= 0) {
										ctx.getSource().sendError(Component.translatable("soundsync.cmd.bad_pos"));
										return 0;
									}
									c.sleepTimer().setMinutes(mins);
									reply(ctx.getSource(), "soundsync.cmd.sleep_set", mins + "m");
								} catch (NumberFormatException ex) {
									ctx.getSource().sendError(Component.translatable("soundsync.cmd.bad_pos"));
									return 0;
								}
							}
							return 1;
						})))
				.then(ClientCommands.literal("fav").executes(ctx -> {
					Track cur = c.queue().current();
					if (cur != null) {
						boolean added = c.library().toggleFavorite(cur);
						reply(ctx.getSource(), added ? "soundsync.toast.fav_added" : "soundsync.toast.fav_removed");
					}
					return 1;
				})).then(ClientCommands.literal("offline").executes(ctx -> {
					boolean next = !c.config().get().offlineMode;
					c.config().get().offlineMode = next;
					c.config().save();
					reply(ctx.getSource(), "soundsync.cmd.offline",
							next
									? Component.translatable("soundsync.action.on")
									: Component.translatable("soundsync.action.off"));
					return 1;
				})).then(ClientCommands.literal("video").executes(ctx -> {
					c.toggleVideoMode();
					reply(ctx.getSource(), "soundsync.cmd.video",
							Component.translatable(c.config().get().video.modeEnum().langKey()));
					return 1;
				}).then(ClientCommands.literal("on").executes(ctx -> {
					c.setVideoMode(VideoMode.BOTH);
					reply(ctx.getSource(), "soundsync.cmd.video", Component.translatable(VideoMode.BOTH.langKey()));
					return 1;
				})).then(ClientCommands.literal("off").executes(ctx -> {
					c.setVideoMode(VideoMode.OFF);
					reply(ctx.getSource(), "soundsync.cmd.video", Component.translatable(VideoMode.OFF.langKey()));
					return 1;
				})).then(ClientCommands.literal("hud").executes(ctx -> {
					c.setVideoMode(VideoMode.HUD);
					reply(ctx.getSource(), "soundsync.cmd.video", Component.translatable(VideoMode.HUD.langKey()));
					return 1;
				})).then(ClientCommands.literal("gui").executes(ctx -> {
					c.setVideoMode(VideoMode.GUI);
					reply(ctx.getSource(), "soundsync.cmd.video", Component.translatable(VideoMode.GUI.langKey()));
					return 1;
				})).then(ClientCommands.literal("both").executes(ctx -> {
					c.setVideoMode(VideoMode.BOTH);
					reply(ctx.getSource(), "soundsync.cmd.video", Component.translatable(VideoMode.BOTH.langKey()));
					return 1;
				})).then(ClientCommands.literal("toggle").executes(ctx -> {
					c.toggleVideoMode();
					reply(ctx.getSource(), "soundsync.cmd.video",
							Component.translatable(c.config().get().video.modeEnum().langKey()));
					return 1;
				})).then(ClientCommands.literal("edit").executes(ctx -> {
					Minecraft mc = ctx.getSource().getClient();
					mc.execute(() -> mc.gui.setScreen(new VideoEditorScreen(c, videoOverlay, mc.gui.screen())));
					return 1;
				})).then(ClientCommands.literal("quality")
						.then(ClientCommands.argument("value", StringArgumentType.word()).executes(ctx -> {
							String raw = StringArgumentType.getString(ctx, "value");
							VideoQuality q = VideoQuality.fromId(raw);
							c.config().get().video.quality = q.id();
							c.config().save();
							c.reloadVideoNow();
							reply(ctx.getSource(), "soundsync.cmd.video_quality", Component.translatable(q.langKey()));
							return 1;
						}))).then(ClientCommands.literal("fps")
								.then(ClientCommands.argument("value", StringArgumentType.word()).executes(ctx -> {
									String raw = StringArgumentType.getString(ctx, "value");
									VideoFps f = VideoFps.fromId(raw);
									c.config().get().video.fps = f.id();
									c.config().save();
									c.reloadVideoNow();
									reply(ctx.getSource(), "soundsync.cmd.video_fps",
											Component.translatable(f.langKey()));
									return 1;
								})))
						.then(ClientCommands.literal("cap")
								.then(ClientCommands.argument("value", StringArgumentType.word()).executes(ctx -> {
									String raw = StringArgumentType.getString(ctx, "value");
									RenderCap cap = RenderCap.fromId(raw);
									c.config().get().video.renderCap = cap.id();
									c.config().save();
									c.reloadVideoNow();
									reply(ctx.getSource(), "soundsync.cmd.video_cap",
											Component.translatable(cap.langKey()));
									return 1;
								})))
						.then(ClientCommands.literal("fit")
								.then(ClientCommands.argument("value", StringArgumentType.word()).executes(ctx -> {
									VideoFit fit = VideoFit.fromId(StringArgumentType.getString(ctx, "value"));
									c.config().get().video.fit = fit.id();
									c.config().save();
									reply(ctx.getSource(), "soundsync.cmd.video_fit",
											Component.translatable(fit.langKey()));
									return 1;
								})))
						.then(ClientCommands.literal("opacity").then(
								ClientCommands.argument("value", IntegerArgumentType.integer(20, 100)).executes(ctx -> {
									int pct = IntegerArgumentType.getInteger(ctx, "value");
									c.config().get().video.opacity = pct / 100.0;
									c.config().save();
									reply(ctx.getSource(), "soundsync.cmd.video_opacity", pct);
									return 1;
								}))))
				.then(ClientCommands.literal("status").executes(ctx -> {
					reply(ctx.getSource(), "soundsync.cmd.status", c.status().name(), c.tracksPlayed(),
							Component.translatable(c.binaries().statusKey()));
					return 1;
				}));

		dispatcher.register(root);
	}

	private static void reply(FabricClientCommandSource src, String key, Object... args) {
		src.sendFeedback(Component.translatable(key, args));
	}
}

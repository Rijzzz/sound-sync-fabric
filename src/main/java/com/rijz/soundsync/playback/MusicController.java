package com.rijz.soundsync.playback;

import com.rijz.soundsync.audio.StreamPlayer;
import com.rijz.soundsync.audio.VanillaMusicDucker;
import com.rijz.soundsync.config.ConfigStore;
import com.rijz.soundsync.config.Settings;
import com.rijz.soundsync.core.EqSettings;
import com.rijz.soundsync.core.ErrorClassifier;
import com.rijz.soundsync.core.FilterSpec;
import com.rijz.soundsync.core.Lyrics;
import com.rijz.soundsync.core.PlaybackStatus;
import com.rijz.soundsync.core.RepeatMode;
import com.rijz.soundsync.core.SponsorSegment;
import com.rijz.soundsync.core.Track;
import com.rijz.soundsync.core.TrackSource;
import com.rijz.soundsync.enrich.AlbumArt;
import com.rijz.soundsync.enrich.LyricsClient;
import com.rijz.soundsync.enrich.SponsorBlockClient;
import com.rijz.soundsync.platform.Binaries;
import com.rijz.soundsync.platform.ProxyHttpClient;
import com.rijz.soundsync.platform.YtDlpRunner;
import com.rijz.soundsync.source.SearchSuggestClient;
import com.rijz.soundsync.source.TrackResolver;

import net.minecraft.network.chat.Component;

import com.google.gson.JsonObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public final class MusicController {
	private static final Logger LOGGER = LoggerFactory.getLogger("soundsync");
	private static final long SESSION_SAVE_MS = 15_000L;

	private final ConfigStore configManager;
	private final ProxyHttpClient http;
	private final Binaries binaries;
	private final YtDlpRunner ytDlp;
	private final StreamPlayer audio;
	private final TrackResolver resolver;
	private final SearchSuggestClient suggest;
	private final LyricsClient lyricsClient;
	private final SponsorBlockClient sponsorClient;
	private final AlbumArt artManager;
	private final TrackQueue queue = new TrackQueue();
	private final LibraryStore library;
	private final SessionStore sessionStore;
	private final SleepTimer sleepTimer = new SleepTimer();
	private final VanillaMusicDucker ducker = new VanillaMusicDucker();

	private final Set<String> skippedSegments = new HashSet<>();
	private final AtomicInteger playGeneration = new AtomicInteger();

	private volatile PlaybackStatus status = PlaybackStatus.STOPPED;
	private volatile String lastErrorKey;
	private volatile Lyrics currentLyrics;
	private volatile List<SponsorSegment> currentSegments = List.of();
	private volatile String currentStreamInput;
	private volatile double lastSkipFromSec = -1.0;
	private volatile String toastText;
	private volatile long toastUntilMs;
	private volatile long lastSessionSaveMs;
	private volatile int tracksPlayed;

	public MusicController(Path configDir) {
		this.configManager = new ConfigStore(configDir);
		this.http = new ProxyHttpClient(configManager);
		this.binaries = new Binaries(configDir, configManager, http);
		this.ytDlp = new YtDlpRunner(configManager, binaries);
		this.audio = new StreamPlayer(configDir, configManager, binaries, ytDlp);
		this.resolver = new TrackResolver(configManager, ytDlp, http);
		this.suggest = new SearchSuggestClient(configManager, http);
		this.lyricsClient = new LyricsClient(configManager, http);
		this.sponsorClient = new SponsorBlockClient(configManager, http);
		this.artManager = new AlbumArt(configManager, http);
		this.library = new LibraryStore(configDir);
		this.sessionStore = new SessionStore(configDir);
	}

	public void startupAsync() {
		Thread.ofVirtual().name("sound-sync-init").start(() -> {
			binaries.refresh(true, false);
			if (configManager.get().restoreSessionOnLaunch) {
				SessionStore.SavedSession snap = sessionStore.loadFresh();
				if (snap != null) {
					queue.restore(snap.current(), snap.upcoming(), RepeatMode.fromId(snap.repeatMode()));
					status = PlaybackStatus.PAUSED;
					showToast(
							Component.translatable("soundsync.toast.session_ready", snap.current().title()).getString(),
							6000L);
				}
			}
		});
	}

	public void refreshBinariesAsync(boolean allowDownload, boolean forceUpdate) {
		Thread.ofVirtual().name("sound-sync-bin-check").start(() -> binaries.refresh(allowDownload, forceUpdate));
	}

	public void tick() {
		long now = System.currentTimeMillis();
		if (sleepTimer.pollExpired(now)) {
			stop();
			showToast(Component.translatable("soundsync.toast.sleep_ended").getString(), 4000L);
			return;
		}
		boolean shouldDuck = configManager.get().duckVanillaMusic && status == PlaybackStatus.PLAYING;
		ducker.update(shouldDuck);

		if (status == PlaybackStatus.PLAYING && configManager.get().enableSponsorBlock && !currentSegments.isEmpty()) {
			double pos = audio.positionSec();
			for (SponsorSegment seg : currentSegments) {
				if (seg.contains(pos) && skippedSegments.add(seg.uuid() + ":" + seg.startSec())) {
					lastSkipFromSec = pos;
					seek(seg.endSec());
					showToast(Component.translatable("soundsync.toast.sponsor_skipped", seg.category()).getString(),
							4000L);
					break;
				}
			}
		}

		if (status == PlaybackStatus.PLAYING || status == PlaybackStatus.PAUSED) {
			if (now - lastSessionSaveMs >= SESSION_SAVE_MS) {
				lastSessionSaveMs = now;
				sessionStore.save(queue.current(), queue.upcoming(), audio.positionSec(), queue.repeatMode(),
						status == PlaybackStatus.PAUSED);
			}
		}
	}

	public void playQueryAsync(String query, boolean next) {
		if (query == null || query.isBlank()) {
			return;
		}
		status = PlaybackStatus.LOADING;
		lastErrorKey = null;
		Thread.ofVirtual().name("sound-sync-resolve").start(() -> {
			try {
				TrackResolver.ResolveResult res = resolver.resolve(query, true);
				boolean startNow = queue.enqueue(res.tracks(), next, configManager.get().maxQueueSize);
				if (startNow) {
					startTrackAsync(queue.current(), 0.0);
				} else {
					if (status == PlaybackStatus.LOADING) {
						status = audio.isActive()
								? (audio.isPaused() ? PlaybackStatus.PAUSED : PlaybackStatus.PLAYING)
								: (queue.current() != null ? PlaybackStatus.PAUSED : PlaybackStatus.STOPPED);
					}
					String msg = res.tracks().size() > 1
							? Component.translatable("soundsync.toast.playlist_added", res.tracks().size()).getString()
							: Component.translatable("soundsync.toast.queued", res.tracks().get(0).title()).getString();
					showToast(msg, 3500L);
					prefetchNext();
				}
			} catch (Exception ex) {
				setError(ex);
			}
		});
	}

	public void playTrackNow(Track track) {
		if (track == null) {
			return;
		}
		queue.playNow(track);
		startTrackAsync(track, 0.0);
	}

	public void enqueueTrack(Track track, boolean next) {
		if (track == null) {
			return;
		}
		boolean startNow = queue.enqueue(List.of(track), next, configManager.get().maxQueueSize);
		if (startNow) {
			startTrackAsync(track, 0.0);
		} else {
			showToast(Component.translatable("soundsync.toast.queued", track.title()).getString(), 3000L);
			prefetchNext();
		}
	}

	public void togglePause() {
		if (status == PlaybackStatus.PLAYING) {
			audio.setPaused(true);
			status = PlaybackStatus.PAUSED;
		} else if (status == PlaybackStatus.PAUSED) {
			if (audio.isActive()) {
				audio.setPaused(false);
				status = PlaybackStatus.PLAYING;
			} else if (queue.current() != null) {
				SessionStore.SavedSession snap = sessionStore.loadFresh();
				double pos = snap != null && snap.current().uniqueKey().equals(queue.current().uniqueKey())
						? snap.positionSec()
						: 0.0;
				startTrackAsync(queue.current(), pos);
			}
		}
	}

	public void pause() {
		if (status == PlaybackStatus.PLAYING) {
			audio.setPaused(true);
			status = PlaybackStatus.PAUSED;
		}
	}

	public void resume() {
		if (status == PlaybackStatus.PAUSED) {
			togglePause();
		}
	}

	public void skip() {
		Track next = queue.advance(true);
		if (next != null) {
			startTrackAsync(next, 0.0);
		} else if (configManager.get().autoplay && queue.previous().size() > 0) {
			tryAutoplay(queue.previous().get(queue.previous().size() - 1));
		} else {
			stop();
		}
	}

	public void previous() {
		if (audio.positionSec() > 5.0 && queue.current() != null) {
			seek(0.0);
			return;
		}
		Track prev = queue.stepPrevious();
		if (prev != null) {
			startTrackAsync(prev, 0.0);
		}
	}

	public void jumpTo(int idx) {
		Track target = queue.jumpTo(idx);
		if (target != null) {
			startTrackAsync(target, 0.0);
		}
	}

	public void stop() {
		playGeneration.incrementAndGet();
		audio.stop();
		queue.clearAll();
		sleepTimer.cancel();
		currentStreamInput = null;
		currentLyrics = null;
		currentSegments = List.of();
		skippedSegments.clear();
		status = PlaybackStatus.STOPPED;
		sessionStore.clear();
		ducker.restore();
	}

	public void seek(double seconds) {
		if (currentStreamInput == null || queue.current() == null || !queue.current().isSeekable()) {
			return;
		}
		double target = Math.clamp(seconds, 0.0, Math.max(0.0, queue.current().durationSec() - 1));
		int gen = playGeneration.get();
		try {
			audio.startStream(currentStreamInput, target, () -> onTrackEnded(gen), ex -> onStreamError(gen, ex));
			status = PlaybackStatus.PLAYING;
		} catch (Exception ex) {
			setError(ex);
		}
	}

	public void undoLastSkip() {
		if (lastSkipFromSec >= 0.0) {
			double pos = Math.max(0.0, lastSkipFromSec - 1.0);
			lastSkipFromSec = -1.0;
			seek(pos);
		}
	}

	public void setVolume(int vol) {
		Settings cfg = configManager.get();
		cfg.volume = Math.clamp(vol, 0, cfg.maxVolume);
		configManager.save();
	}

	public void adjustVolume(int delta) {
		setVolume(configManager.get().volume + delta);
	}

	public void cycleLoop() {
		queue.cycleRepeatMode();
	}

	public void setLoop(RepeatMode mode) {
		queue.setRepeatMode(mode);
	}

	public void toggleAutoplay() {
		Settings cfg = configManager.get();
		cfg.autoplay = !cfg.autoplay;
		configManager.save();
	}

	public void toggleFilter(String filterId) {
		Settings cfg = configManager.get();
		if (filterId == null || filterId.equals("none") || filterId.equals("clear")) {
			cfg.activeFilters.clear();
		} else if (FilterSpec.fromId(filterId) != null) {
			if (cfg.activeFilters.contains(filterId)) {
				cfg.activeFilters.remove(filterId);
			} else {
				cfg.activeFilters.add(filterId);
			}
		}
		configManager.save();
		applyAudioFxNow();
	}

	public void clearFilters() {
		configManager.get().activeFilters.clear();
		configManager.save();
		applyAudioFxNow();
	}

	public void applyEq(EqSettings eq) {
		configManager.get().eqGains = eq.gainsCopy();
		configManager.save();
		applyAudioFxNow();
	}

	public void applyAudioFxNow() {
		int gen = playGeneration.get();
		if (audio.isActive()) {
			audio.reloadFiltersAtCurrentPos(() -> onTrackEnded(gen), ex -> onStreamError(gen, ex));
		}
	}

	public void shutdown() {
		if (queue.current() != null) {
			sessionStore.save(queue.current(), queue.upcoming(), audio.positionSec(), queue.repeatMode(),
					status == PlaybackStatus.PAUSED);
		}
		audio.close();
		ducker.restore();
		artManager.clear();
	}

	private void startTrackAsync(Track track, double startSec) {
		if (track == null) {
			stop();
			return;
		}
		int gen = playGeneration.incrementAndGet();
		status = PlaybackStatus.LOADING;
		lastErrorKey = null;
		currentLyrics = null;
		currentSegments = List.of();
		skippedSegments.clear();
		lastSkipFromSec = -1.0;

		Thread.ofVirtual().name("sound-sync-play").start(() -> {
			try {
				String input;
				if (track.isLocal()) {
					input = track.localPath();
				} else {
					JsonObject info = resolver.streamInfo(track, true);
					if (gen != playGeneration.get()) {
						return;
					}
					if (info != null && info.has("soundsync_fallback")) {
						queue.playNow(track.withFallbackFrom(TrackSource.YOUTUBE));
					}
					input = prepareRelayWithFallback(gen, track, info);
				}
				if (gen != playGeneration.get()) {
					return;
				}
				currentStreamInput = input;
				audio.startStream(input, startSec, () -> onTrackEnded(gen), ex -> onStreamError(gen, ex));
				status = PlaybackStatus.PLAYING;
				tracksPlayed++;
				library.recordHistory(track);
				showToast(track.title(), 3500L);
				enrichAsync(gen, track);
				prefetchNext();
			} catch (Exception ex) {
				if (gen == playGeneration.get()) {
					setError(ex);
				}
			}
		});
	}

	private String prepareRelayWithFallback(int gen, Track track, JsonObject firstInfo) throws Exception {
		try {
			return audio.prepareRelay(firstInfo, track.url());
		} catch (Exception firstErr) {
			if (gen != playGeneration.get() || track.source() != TrackSource.YOUTUBE
					|| (firstInfo != null && firstInfo.has("soundsync_fallback"))) {
				throw firstErr;
			}
			// evict stale/403 cached format URL and retry via HLS audio before falling back
			// to SoundCloud
			resolver.evictStream(track);
			LOGGER.info("YouTube stream failed ({}), retrying with HLS audio", firstErr.getMessage());
			try {
				JsonObject hlsInfo = resolver.streamInfoHls(track, true);
				if (gen != playGeneration.get()) {
					throw firstErr;
				}
				return audio.prepareRelay(hlsInfo, track.url());
			} catch (Exception hlsErr) {
				if (gen != playGeneration.get() || !configManager.get().youtubeFallback) {
					throw hlsErr;
				}
				LOGGER.warn("HLS retry failed ({}), trying SoundCloud fallback", hlsErr.getMessage());
				JsonObject scInfo = resolver.fallbackForYouTube(track, true);
				if (gen != playGeneration.get()) {
					throw hlsErr;
				}
				queue.playNow(track.withFallbackFrom(TrackSource.YOUTUBE));
				return audio.prepareRelay(scInfo, track.url());
			}
		}
	}

	private void enrichAsync(int gen, Track track) {
		if (track.thumbnailUrl() != null) {
			artManager.get(track.thumbnailUrl());
		}
		Thread.ofVirtual().name("sound-sync-lyrics").start(() -> {
			Lyrics found = lyricsClient.find(track);
			if (gen == playGeneration.get()) {
				currentLyrics = found;
			}
		});
		Thread.ofVirtual().name("sound-sync-sb").start(() -> {
			List<SponsorSegment> segs = sponsorClient.fetch(track);
			if (gen == playGeneration.get()) {
				currentSegments = segs;
			}
		});
	}

	private void prefetchNext() {
		if (queue.repeatMode() == RepeatMode.TRACK) {
			return;
		}
		List<Track> next = queue.upcoming();
		if (!next.isEmpty()) {
			resolver.prefetch(next.get(0));
		}
	}

	private void onTrackEnded(int gen) {
		if (gen != playGeneration.get()) {
			return;
		}
		if (sleepTimer.consumeEndOfTrack()) {
			stop();
			showToast(Component.translatable("soundsync.toast.sleep_ended").getString(), 4000L);
			return;
		}
		Track finished = queue.current();
		Track next = queue.advance(false);
		if (next != null) {
			startTrackAsync(next, 0.0);
		} else if (configManager.get().autoplay && finished != null) {
			tryAutoplay(finished);
		} else {
			status = PlaybackStatus.STOPPED;
			currentStreamInput = null;
			sessionStore.clear();
		}
	}

	private void tryAutoplay(Track seed) {
		status = PlaybackStatus.LOADING;
		Thread.ofVirtual().name("sound-sync-auto").start(() -> {
			List<Track> rel = resolver.relatedFor(seed);
			if (!rel.isEmpty()) {
				Track pick = rel.get(0);
				queue.playNow(pick);
				startTrackAsync(pick, 0.0);
			} else {
				status = PlaybackStatus.STOPPED;
				showToast(Component.translatable("soundsync.error.no_related").getString(), 4000L);
			}
		});
	}

	private void onStreamError(int gen, Throwable ex) {
		if (gen != playGeneration.get()) {
			return;
		}
		String relayErr = audio.relayErrorFor(currentStreamInput);
		if (relayErr != null) {
			setError(new RuntimeException(relayErr, ex));
		} else {
			setError(ex);
		}
	}

	private void setError(Throwable ex) {
		String key = ErrorClassifier.classify(ex);
		String detail = ex == null || ex.getMessage() == null ? "" : ex.getMessage();
		lastErrorKey = key;
		status = PlaybackStatus.ERROR;
		LOGGER.warn("Playback error ({}): {}", key, detail);
		showToast(Component.translatable(key).getString(), 5000L);
	}

	public void showToast(String msg, long durationMs) {
		if (!configManager.get().hud.showToasts || msg == null || msg.isBlank()) {
			return;
		}
		toastText = msg;
		toastUntilMs = System.currentTimeMillis() + Math.max(1000L, durationMs);
	}

	public String activeToast() {
		if (toastText != null && System.currentTimeMillis() < toastUntilMs) {
			return toastText;
		}
		return null;
	}

	public ConfigStore configManager() {
		return configManager;
	}

	public ProxyHttpClient http() {
		return http;
	}

	public Binaries binaries() {
		return binaries;
	}

	public StreamPlayer audio() {
		return audio;
	}

	public TrackResolver resolver() {
		return resolver;
	}

	public SearchSuggestClient suggest() {
		return suggest;
	}

	public LyricsClient lyricsClient() {
		return lyricsClient;
	}

	public AlbumArt artManager() {
		return artManager;
	}

	public TrackQueue queue() {
		return queue;
	}

	public LibraryStore library() {
		return library;
	}

	public SleepTimer sleepTimer() {
		return sleepTimer;
	}

	public PlaybackStatus status() {
		return status;
	}

	public String lastErrorKey() {
		return lastErrorKey;
	}

	public Lyrics currentLyrics() {
		return currentLyrics;
	}

	public List<SponsorSegment> currentSegments() {
		return currentSegments;
	}

	public boolean canUndoSkip() {
		return lastSkipFromSec >= 0.0;
	}

	public int tracksPlayed() {
		return tracksPlayed;
	}
}

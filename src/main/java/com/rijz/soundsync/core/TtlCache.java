package com.rijz.soundsync.core;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class TtlCache<K, V> {
	private final long defaultTtlMs;
	private final int maxSize;
	private final Map<K, Entry<V>> entries = new LinkedHashMap<>();
	private final Map<K, CompletableFuture<V>> pending = new ConcurrentHashMap<>();

	public TtlCache(long defaultTtlMs, int maxSize) {
		this.defaultTtlMs = Math.max(1L, defaultTtlMs);
		this.maxSize = Math.max(1, maxSize);
	}

	public synchronized V get(K key) {
		Entry<V> entry = entries.get(key);
		if (entry == null) {
			return null;
		}
		if (entry.expiresAt <= System.currentTimeMillis()) {
			entries.remove(key);
			return null;
		}
		return entry.value;
	}

	public synchronized void put(K key, V value) {
		put(key, value, defaultTtlMs);
	}

	public synchronized void put(K key, V value, long ttlMs) {
		if (key == null || value == null) {
			return;
		}
		entries.remove(key);
		entries.put(key, new Entry<>(value, System.currentTimeMillis() + Math.max(1L, ttlMs)));
		while (entries.size() > maxSize) {
			Iterator<K> it = entries.keySet().iterator();
			it.next();
			it.remove();
		}
	}

	public synchronized void remove(K key) {
		entries.remove(key);
	}

	public synchronized void clear() {
		entries.clear();
		pending.clear();
	}

	public V getOrLoad(K key, Supplier<V> loader) {
		return getOrLoad(key, loader, defaultTtlMs);
	}

	public V getOrLoad(K key, Supplier<V> loader, long ttlMs) {
		V cached = get(key);
		if (cached != null) {
			return cached;
		}
		CompletableFuture<V> mine = new CompletableFuture<>();
		CompletableFuture<V> existing = pending.putIfAbsent(key, mine);
		if (existing != null) {
			return existing.join();
		}
		try {
			V val = loader.get();
			if (val != null) {
				put(key, val, ttlMs);
			}
			mine.complete(val);
			return val;
		} catch (RuntimeException ex) {
			mine.completeExceptionally(ex);
			throw ex;
		} finally {
			pending.remove(key, mine);
		}
	}

	private record Entry<V>(V value, long expiresAt) {
	}
}

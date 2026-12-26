package com.rijz.soundsync.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public final class PrioritySemaphore {
	private final int limit;
	private final ReentrantLock lock = new ReentrantLock();
	private final Deque<Waiter> high = new ArrayDeque<>();
	private final Deque<Waiter> low = new ArrayDeque<>();
	private int active;

	public PrioritySemaphore(int limit) {
		this.limit = Math.max(1, limit);
	}

	public void acquire(boolean highPriority) throws InterruptedException {
		lock.lock();
		try {
			if (active < limit && high.isEmpty() && low.isEmpty()) {
				active++;
				return;
			}
			Waiter w = new Waiter(lock.newCondition());
			if (highPriority) {
				high.addLast(w);
			} else {
				low.addLast(w);
			}
			try {
				while (!w.granted) {
					w.cond.await();
				}
			} catch (InterruptedException ex) {
				if (w.granted) {
					releaseLocked();
				} else {
					high.remove(w);
					low.remove(w);
				}
				throw ex;
			}
		} finally {
			lock.unlock();
		}
	}

	public void release() {
		lock.lock();
		try {
			releaseLocked();
		} finally {
			lock.unlock();
		}
	}

	private void releaseLocked() {
		Waiter next = high.pollFirst();
		if (next == null) {
			next = low.pollFirst();
		}
		if (next != null) {
			next.granted = true;
			next.cond.signal();
		} else {
			active = Math.max(0, active - 1);
		}
	}

	private static final class Waiter {
		final Condition cond;
		boolean granted;

		Waiter(Condition cond) {
			this.cond = cond;
		}
	}
}

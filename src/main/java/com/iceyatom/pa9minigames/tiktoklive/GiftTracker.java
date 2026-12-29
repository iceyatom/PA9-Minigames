package com.iceyatom.pa9minigames.tiktoklive;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Turns TikTok's gift messages into "N more gifts" and "combo finished". During a combo TikTok sends
 * a message for each step with the running total, then a finishing message, which it may repeat or
 * never send at all.
 */
public final class GiftTracker {
	/** A combo with no messages for this long counts as finished. */
	static final long IDLE_MS = 15_000;
	/** How long a finished combo is remembered, so repeated messages aren't counted twice. */
	static final long KEEP_MS = 300_000;

	/**
	 * One message from TikTok.
	 *
	 * @param key      identifies the combo (or the single gift)
	 * @param handle   the sender's @username
	 * @param name     the sender's display name
	 * @param total    gifts in the combo so far
	 * @param finished whether this message ends the combo
	 */
	public record Message(String key, String handle, String name, String gift, int total, boolean finished) {
	}

	/**
	 * @param added    gifts not reported before; can be 0 when the combo just finished
	 * @param finished true exactly once per combo
	 */
	public record Update(String key, String handle, String name, String gift, int total, int added, boolean finished) {
	}

	private static final class Combo {
		Message last;
		int total;
		boolean finished;
		long updatedAt;
	}

	private final Map<String, Combo> combos = new HashMap<>();

	/** Returns what is new in this message, or null if it is a repeat. */
	public Update accept(Message message, long now) {
		Combo combo = combos.computeIfAbsent(message.key(), k -> new Combo());
		int total = Math.max(combo.total, Math.max(1, message.total()));
		int added = total - combo.total;
		boolean finishedNow = message.finished() && !combo.finished;
		combo.total = total;
		combo.finished |= message.finished();
		combo.last = message;
		combo.updatedAt = now;
		return added > 0 || finishedNow ? update(message, total, added, finishedNow) : null;
	}

	/** Finishes combos that went quiet and forgets old ones. */
	public List<Update> expire(long now) {
		List<Update> updates = new ArrayList<>();
		for (Iterator<Combo> it = combos.values().iterator(); it.hasNext(); ) {
			Combo combo = it.next();
			long idle = now - combo.updatedAt;
			if (!combo.finished && idle >= IDLE_MS) {
				combo.finished = true;
				updates.add(update(combo.last, combo.total, 0, true));
			} else if (combo.finished && idle >= KEEP_MS) {
				it.remove();
			}
		}
		return updates;
	}

	public void clear() {
		combos.clear();
	}

	private static Update update(Message m, int total, int added, boolean finished) {
		return new Update(m.key(), m.handle(), m.name(), m.gift(), total, added, finished);
	}
}

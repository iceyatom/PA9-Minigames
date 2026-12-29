package com.iceyatom.pa9minigames.tiktoklive;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Commands, screen effects and nukes waiting to run, in the order their gifts arrived, with one cooldown shared by all of them. */
public final class GiftQueue {
	/**
	 * An action that is due now.
	 *
	 * @param command       the command to run; unused for screen effects
	 * @param effectSeconds how long a screen effect lasts; unused for commands
	 * @param killEveryone  whether a nuke kills every player or only the host
	 * @param description   what the gift does, for the notification; may be empty
	 * @param announce      false for the repeats of a combo already announced
	 */
	public record Run(ActionType type, String command, double effectSeconds, String name, String gift, int count,
			boolean killEveryone, String description, boolean announce) {
	}

	private static final class Entry {
		final GiftAction action;
		final ActionType type;
		final String command;
		final double effectSeconds;
		final boolean killEveryone;
		final String description;
		final boolean notify;
		GiftTracker.Update update;
		int remaining;
		boolean announced;

		Entry(GiftAction action, GiftTracker.Update update, int runs) {
			this.action = action;
			this.type = action.type;
			this.command = action.command;
			this.effectSeconds = action.effectSeconds;
			this.killEveryone = action.killEveryone;
			this.description = action.description.trim();
			this.notify = action.notify;
			this.update = update;
			this.remaining = runs;
		}
	}

	private final Deque<Entry> entries = new ArrayDeque<>();
	private long nextRunAt = Long.MIN_VALUE;

	/** Queues every line that reacts to this gift. Returns whether there was one. */
	public boolean add(GiftTracker.Update update, List<GiftAction> actions) {
		boolean matched = false;
		for (GiftAction action : actions) {
			if (!action.matches(update.gift())) {
				continue;
			}
			matched = true;
			int runs = action.perGift ? update.added() : update.finished() ? 1 : 0;
			if (runs > 0) {
				addRuns(action, update, runs);
			}
		}
		return matched;
	}

	private void addRuns(GiftAction action, GiftTracker.Update update, int runs) {
		for (Entry entry : entries) {
			if (entry.action == action && entry.update.key().equals(update.key())) {
				entry.update = update;
				entry.remaining += runs;
				return;
			}
		}
		entries.add(new Entry(action, update, runs));
	}

	/** Returns the next action if the cooldown has passed, or null. */
	public Run poll(long now, long cooldownMs) {
		Entry entry = entries.peek();
		if (entry == null || now < nextRunAt) {
			return null;
		}
		nextRunAt = now + cooldownMs;
		if (--entry.remaining <= 0) {
			entries.remove();
		}
		boolean notify = entry.notify && !entry.announced;
		entry.announced = true;
		GiftTracker.Update u = entry.update;
		return new Run(entry.type, GiftText.fillCommand(entry.command, u.handle(), u.gift(), u.total()), entry.effectSeconds,
				GiftText.displaySafe(u.name()), GiftText.displaySafe(u.gift()), u.total(),
				entry.killEveryone, entry.description, notify);
	}

	/** Number of actions still to run. */
	public long size() {
		return entries.stream().mapToLong(e -> e.remaining).sum();
	}

	public void clear() {
		entries.clear();
	}
}

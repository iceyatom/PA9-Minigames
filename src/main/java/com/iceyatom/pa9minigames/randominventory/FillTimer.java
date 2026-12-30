package com.iceyatom.pa9minigames.randominventory;

/** Counts server ticks to the next fill. Plain Java, so it can be unit-tested without the game. */
final class FillTimer {
	static final int TICKS_PER_SECOND = 20;
	/** How long before a fill the countdown starts. Must be less than the shortest interval. */
	static final int COUNTDOWN_SECONDS = 5;

	/** {@link #tick} result: nothing to do. */
	static final int NOTHING = -1;
	/** {@link #tick} result: fill inventories now. */
	static final int FILL = 0;

	private int ticksLeft;

	/** Starts a full interval from now. */
	void restart(int intervalSeconds) {
		ticksLeft = intervalSeconds * TICKS_PER_SECOND;
	}

	/** @return {@link #FILL}, the seconds left when a countdown number is due, or {@link #NOTHING} */
	int tick(int intervalSeconds) {
		ticksLeft--;
		if (ticksLeft <= 0) {
			restart(intervalSeconds);
			return FILL;
		}
		boolean wholeSecond = ticksLeft % TICKS_PER_SECOND == 0;
		int seconds = ticksLeft / TICKS_PER_SECOND;
		return wholeSecond && seconds <= COUNTDOWN_SECONDS ? seconds : NOTHING;
	}
}

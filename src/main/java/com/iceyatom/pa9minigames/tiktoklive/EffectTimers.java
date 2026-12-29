package com.iceyatom.pa9minigames.tiktoklive;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** The screen effects that are on, and how many ticks each has left. Different effects can overlap. */
public final class EffectTimers {
	private final Map<ActionType, Long> ticksLeft = new EnumMap<>(ActionType.class);

	/** Starts an effect, or adds the time to it if it is already on. */
	public void add(ActionType effect, double seconds) {
		ticksLeft.merge(effect, Math.max(1, Math.round(seconds * 20)), Long::sum);
	}

	public void tick() {
		ticksLeft.replaceAll((effect, ticks) -> ticks - 1);
		ticksLeft.values().removeIf(ticks -> ticks <= 0);
	}

	public Set<ActionType> active() {
		return ticksLeft.keySet();
	}

	public void clear() {
		ticksLeft.clear();
	}
}

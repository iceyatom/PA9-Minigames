package com.iceyatom.pa9minigames.randominventory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RandomInventoryTest {
	private static InventorySettings settings(int interval, int min, int max) {
		return new InventorySettings(true, interval, min, max, true, true, true, true);
	}

	/** Every "tick:event" in the given number of ticks. */
	private static List<String> events(FillTimer timer, int interval, int ticks) {
		List<String> events = new ArrayList<>();
		for (int tick = 1; tick <= ticks; tick++) {
			int due = timer.tick(interval);
			if (due != FillTimer.NOTHING) {
				events.add(tick + ":" + due);
			}
		}
		return events;
	}

	@Test
	void countsDownFromFiveThenFillsAndRepeats() {
		FillTimer timer = new FillTimer();
		timer.restart(10);
		List<String> expected = List.of("100:5", "120:4", "140:3", "160:2", "180:1", "200:0");
		assertEquals(expected, events(timer, 10, 200));
		assertEquals(expected, events(timer, 10, 200));
	}

	@Test
	void restartGivesAFullInterval() {
		FillTimer timer = new FillTimer();
		timer.restart(10);
		events(timer, 10, 150);
		timer.restart(60);
		assertEquals(List.of(), events(timer, 60, 1099));
		assertEquals(List.of("1:5"), events(timer, 60, 1));
	}

	@Test
	void countdownFitsInTheShortestInterval() {
		assertTrue(FillTimer.COUNTDOWN_SECONDS < InventorySettings.INTERVAL_MIN);
	}

	@Test
	void rejectsValuesOutOfRange() {
		assertTrue(InventorySettings.DEFAULT.isValid());
		assertFalse(InventorySettings.DEFAULT.enabled(), "a fill destroys items, so new worlds start OFF");
		assertTrue(settings(10, 1, 1).isValid());
		assertTrue(settings(3600, 64, 64).isValid());
		assertFalse(settings(9, 1, 64).isValid());
		assertFalse(settings(3601, 1, 64).isValid());
		assertFalse(settings(60, 0, 64).isValid());
		assertFalse(settings(60, 1, 65).isValid());
		assertFalse(settings(60, 20, 10).isValid());
	}

	@Test
	void amountsKeepToTheStackLimit() {
		InventorySettings settings = settings(60, 20, 50);
		assertEquals(20, settings.minFor(64));
		assertEquals(50, settings.maxFor(64));
		assertEquals(16, settings.minFor(16));
		assertEquals(16, settings.maxFor(16));
		assertEquals(1, settings.minFor(1));
		assertEquals(1, settings.maxFor(1));
	}
}

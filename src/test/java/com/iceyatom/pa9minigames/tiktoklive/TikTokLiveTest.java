package com.iceyatom.pa9minigames.tiktoklive;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TikTokLiveTest {
	private static GiftTracker.Message rose(int total, boolean finished) {
		return new GiftTracker.Message("combo1", "some.user", "Some User", "Rose", total, finished);
	}

	private static GiftTracker.Update update(String key, String gift, int total, int added, boolean finished) {
		return new GiftTracker.Update(key, "some.user", "Some User", gift, total, added, finished);
	}

	@Test
	void usernames() {
		assertEquals("some.user", GiftText.parseUsername(" @some.user "));
		assertEquals("some_user1", GiftText.parseUsername("some_user1"));
		assertEquals("abc", GiftText.parseUsername("https://www.tiktok.com/@abc/live?x=1"));
		assertNull(GiftText.parseUsername(""));
		assertNull(GiftText.parseUsername("two words"));
	}

	@Test
	void secondsText() {
		assertEquals(0.5, GiftText.parseSeconds("0.5", 0, 3600));
		assertEquals(0.5, GiftText.parseSeconds("0,5", 0, 3600));
		assertEquals(0.0, GiftText.parseSeconds("0", 0, 3600));
		assertNull(GiftText.parseSeconds("-1", 0, 3600));
		assertNull(GiftText.parseSeconds("3601", 0, 3600));
		assertNull(GiftText.parseSeconds("NaN", 0, 3600));
		assertNull(GiftText.parseSeconds("", 0, 3600));
		assertNull(GiftText.parseSeconds("0", 0.1, 3600));
		assertEquals("10", GiftText.formatSeconds(10));
		assertEquals("2.5", GiftText.formatSeconds(2.5));
	}

	@Test
	void placeholdersCannotInjectCommandSyntax() {
		assertEquals("say some.user sent Rose x3", GiftText.fillCommand("/say {user} sent {gift} x{count}", "some.user", "Rose", 3));
		assertEquals("kill a", GiftText.fillCommand("kill {user}", "@a", "Rose", 1));
		assertEquals("say atypecow", GiftText.fillCommand("say {user}", "\"}]@a[type=cow]\n", "Rose", 1).replace(" ", " "));
		assertEquals("say someone", GiftText.fillCommand("say {user}", "@@", "Rose", 1));
	}

	@Test
	void displayNamesAreCleaned() {
		assertEquals("Red", GiftText.displaySafe("§cRed\n"));
		assertEquals(35, GiftText.displaySafe("x".repeat(100)).length());
	}

	@Test
	void comboReportsOnlyNewGiftsAndFinishesOnce() {
		GiftTracker tracker = new GiftTracker();
		assertEquals(1, tracker.accept(rose(1, false), 0).added());
		assertNull(tracker.accept(rose(1, false), 10));
		assertEquals(4, tracker.accept(rose(5, false), 20).added());
		GiftTracker.Update end = tracker.accept(rose(5, true), 30);
		assertEquals(0, end.added());
		assertTrue(end.finished());
		assertNull(tracker.accept(rose(5, true), 40));
		assertTrue(tracker.expire(50_000).isEmpty());
	}

	@Test
	void comboWithoutFinishingMessageTimesOut() {
		GiftTracker tracker = new GiftTracker();
		tracker.accept(rose(3, false), 0);
		assertTrue(tracker.expire(GiftTracker.IDLE_MS - 1).isEmpty());
		List<GiftTracker.Update> done = tracker.expire(GiftTracker.IDLE_MS);
		assertEquals(1, done.size());
		assertTrue(done.getFirst().finished());
		assertEquals(3, done.getFirst().total());
		// More gifts after the timeout still count, but the combo doesn't finish twice.
		GiftTracker.Update late = tracker.accept(rose(4, true), GiftTracker.IDLE_MS + 1);
		assertEquals(1, late.added());
		assertFalse(late.finished());
	}

	@Test
	void perGiftRunsOncePerGiftAndAnnouncesOnce() {
		GiftQueue queue = new GiftQueue();
		List<GiftAction> actions = List.of(new GiftAction(" rose ", "/say {count}", true, true));
		assertTrue(queue.add(update("a", "Rose", 2, 2, false), actions));
		assertTrue(queue.add(update("a", "Rose", 3, 1, true), actions));
		assertEquals(3, queue.size());
		GiftQueue.Run first = queue.poll(0, 0);
		assertEquals("say 3", first.command());
		assertTrue(first.announce());
		assertFalse(queue.poll(0, 0).announce());
		assertNotNull(queue.poll(0, 0));
		assertNull(queue.poll(0, 0));
	}

	@Test
	void perComboRunsOnceAtTheEnd() {
		GiftQueue queue = new GiftQueue();
		List<GiftAction> actions = List.of(new GiftAction("Rose", "say {count}", false, false));
		queue.add(update("a", "Rose", 9, 9, false), actions);
		assertEquals(0, queue.size());
		queue.add(update("a", "Rose", 10, 1, true), actions);
		assertEquals(1, queue.size());
		GiftQueue.Run run = queue.poll(0, 0);
		assertEquals("say 10", run.command());
		assertFalse(run.announce());
	}

	@Test
	void cooldownSpacesCommandsInOrder() {
		GiftQueue queue = new GiftQueue();
		List<GiftAction> actions = List.of(new GiftAction("Rose", "say rose", true, true), new GiftAction("GG", "say gg", true, true));
		queue.add(update("a", "Rose", 1, 1, true), actions);
		queue.add(update("b", "GG", 1, 1, true), actions);
		assertEquals("say rose", queue.poll(1000, 500).command());
		assertNull(queue.poll(1499, 500));
		assertEquals("say gg", queue.poll(1500, 500).command());
	}

	@Test
	void effectsNeedNoCommandAndCarryTheirDuration() {
		GiftQueue queue = new GiftQueue();
		queue.add(update("a", "Rose", 1, 1, true), List.of(GiftAction.effect("Rose", ActionType.STRETCH, 2.5, true, true)));
		GiftQueue.Run run = queue.poll(0, 0);
		assertEquals(ActionType.STRETCH, run.type());
		assertEquals(2.5, run.effectSeconds());
	}

	@Test
	void nukeNeedsNoCommandAndCarriesItsVictims() {
		GiftAction action = new GiftAction("Rose", "", true, false);
		action.type = ActionType.NUKE;
		action.killEveryone = true;
		assertFalse(action.type.isEffect());
		GiftQueue queue = new GiftQueue();
		queue.add(update("a", "Rose", 1, 1, true), List.of(action));
		GiftQueue.Run run = queue.poll(0, 0);
		assertEquals(ActionType.NUKE, run.type());
		assertTrue(run.killEveryone());
	}

	@Test
	void nukeTimelineFallsThenFadesAtEachSwitch() {
		assertEquals(NukeTimeline.DROP_HEIGHT, NukeTimeline.height(0));
		assertEquals(0, NukeTimeline.height(NukeTimeline.IMPACT));
		for (int t = NukeTimeline.CINEMATIC_START; t < NukeTimeline.IMPACT; t++) {
			assertTrue(NukeTimeline.height(t + 1) < NukeTimeline.height(t));
		}
		assertEquals(0, NukeTimeline.blackness(0));
		assertEquals(1, NukeTimeline.blackness(NukeTimeline.CINEMATIC_START));
		assertEquals(0, NukeTimeline.blackness(NukeTimeline.IMPACT));
		assertEquals(1, NukeTimeline.blackness(NukeTimeline.CINEMATIC_END));
		assertEquals(0, NukeTimeline.blackness(NukeTimeline.KILL));
		assertFalse(NukeTimeline.isCinematic(NukeTimeline.CINEMATIC_END));
		assertTrue(NukeTimeline.KILL > NukeTimeline.CINEMATIC_END);
	}

	@Test
	void descriptionReachesTheNotification() {
		GiftAction action = new GiftAction("Rose", "summon creeper", true, true);
		GiftQueue queue = new GiftQueue();
		queue.add(update("a", "Rose", 1, 1, true), List.of(action));
		assertEquals("", queue.poll(0, 0).description());
		action.description = " to spawn a creeper ";
		queue.add(update("b", "Rose", 1, 1, true), List.of(action));
		assertEquals("to spawn a creeper", queue.poll(0, 0).description());
	}

	@Test
	void effectTimeAddsUpAndEffectsOverlap() {
		EffectTimers timers = new EffectTimers();
		timers.add(ActionType.STRETCH, 0.1);
		timers.add(ActionType.STRETCH, 0.1);
		timers.add(ActionType.FLIP_VERTICAL, 0.05);
		assertEquals(Set.of(ActionType.STRETCH, ActionType.FLIP_VERTICAL), timers.active());
		timers.tick();
		assertEquals(Set.of(ActionType.STRETCH), timers.active());
		timers.tick();
		timers.tick();
		assertFalse(timers.active().isEmpty());
		timers.tick();
		assertTrue(timers.active().isEmpty());
	}

	@Test
	void unlistedAndIncompleteLinesAreIgnored() {
		GiftQueue queue = new GiftQueue();
		assertFalse(queue.add(update("a", "Rose", 1, 1, true), List.of(new GiftAction("GG", "say hi", true, true),
				new GiftAction("Rose", " / ", true, true))));
		assertEquals(0, queue.size());
	}

	@Test
	void settingsRoundTripAndBadFiles(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("config").resolve(TikTokLiveSettings.FILE_NAME);
		TikTokLiveSettings settings = TikTokLiveSettings.load(file);
		settings.username = "abc";
		settings.cooldownSeconds = 2.5;
		settings.gifts.add(new GiftAction("Rose", "say \"hi\" <b>", false, false));
		settings.gifts.add(GiftAction.effect("GG", ActionType.FLIP_HORIZONTAL, 7, true, true));
		settings.save(file);
		TikTokLiveSettings loaded = TikTokLiveSettings.load(file);
		assertEquals("abc", loaded.username);
		assertEquals(2500, loaded.cooldownMs());
		assertEquals("say \"hi\" <b>", loaded.gifts.getFirst().command);
		assertFalse(loaded.gifts.getFirst().notify);
		assertEquals(ActionType.FLIP_HORIZONTAL, loaded.gifts.getLast().type);
		assertEquals(7, loaded.gifts.getLast().effectSeconds);
		assertTrue(Files.readString(file).contains("\"flip_horizontal\""));

		// Files from before effects existed, and unknown effects, are commands.
		Files.writeString(file, "{\"gifts\": [{\"gift\": \"A\", \"command\": \"say a\"}, {\"gift\": \"B\", \"type\": \"nope\", \"effectSeconds\": -1}]}");
		loaded = TikTokLiveSettings.load(file);
		assertEquals(ActionType.COMMAND, loaded.gifts.getFirst().type);
		assertEquals("", loaded.gifts.getFirst().description);
		assertEquals(ActionType.COMMAND, loaded.gifts.getLast().type);
		assertEquals(10, loaded.gifts.getLast().effectSeconds);

		Files.writeString(file, "{\"cooldownSeconds\": -4, \"gifts\": [null, {\"gift\": \"GG\"}]}");
		loaded = TikTokLiveSettings.load(file);
		assertEquals(1, loaded.cooldownSeconds);
		assertEquals(1, loaded.gifts.size());
		assertTrue(loaded.gifts.getFirst().notify);

		Files.writeString(file, "{not json");
		assertTrue(TikTokLiveSettings.load(file).gifts.isEmpty());
		assertTrue(Files.exists(file.resolveSibling(TikTokLiveSettings.FILE_NAME + ".broken")));
	}
}

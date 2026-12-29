package com.iceyatom.pa9minigames.tiktoklive;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text handling for usernames, placeholders and names that come from TikTok. */
public final class GiftText {
	private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_.]{1,32}");
	private static final Pattern PROFILE_URL = Pattern.compile("tiktok\\.com/@([A-Za-z0-9_.]+)", Pattern.CASE_INSENSITIVE);
	private static final int MAX_DISPLAY_LENGTH = 32;

	private GiftText() {
	}

	/** Accepts "name", "@name" or a tiktok.com/@name link. Returns null if it can't be a username. */
	public static String parseUsername(String input) {
		String text = input.trim();
		Matcher url = PROFILE_URL.matcher(text);
		if (url.find()) {
			return url.group(1);
		}
		if (text.startsWith("@")) {
			text = text.substring(1);
		}
		return USERNAME.matcher(text).matches() ? text : null;
	}

	/** Returns a cooldown in seconds, or null if the text isn't a number from 0 to the maximum. */
	public static Double parseCooldown(String input) {
		try {
			double value = Double.parseDouble(input.trim().replace(',', '.'));
			return value >= 0 && value <= TikTokLiveSettings.MAX_COOLDOWN_SECONDS ? value : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public static String stripSlash(String command) {
		String text = command.trim();
		return text.startsWith("/") ? text.substring(1).trim() : text;
	}

	/**
	 * Fills in {user}, {gift} and {count}. Viewers choose their own names, so anything that has a
	 * meaning in commands (quotes, @, brackets...) is removed: a gift can't change what a command does.
	 */
	public static String fillCommand(String command, String handle, String gift, int count) {
		return stripSlash(command)
				.replace("{user}", commandSafe(handle))
				.replace("{gift}", commandSafe(gift))
				.replace("{count}", Integer.toString(count));
	}

	private static String commandSafe(String text) {
		String safe = text.replaceAll("[^\\p{L}\\p{N}_. -]", "").trim();
		return safe.isEmpty() ? "someone" : safe;
	}

	/** A name for the screen: no formatting codes or control characters, and not too long. */
	public static String displaySafe(String text) {
		String safe = text.replaceAll("§.?", "").replaceAll("[\\p{Cntrl}\\p{Cf}]", "").trim();
		if (safe.codePointCount(0, safe.length()) > MAX_DISPLAY_LENGTH) {
			safe = safe.substring(0, safe.offsetByCodePoints(0, MAX_DISPLAY_LENGTH)) + "...";
		}
		return safe;
	}
}

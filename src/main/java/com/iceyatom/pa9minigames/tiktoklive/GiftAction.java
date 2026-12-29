package com.iceyatom.pa9minigames.tiktoklive;

/** One line of the gift list: which gift to react to, and what to do. Edited in place by the screen. */
public final class GiftAction {
	/** Gift name as TikTok shows it, e.g. "Rose". Case and surrounding spaces are ignored. */
	public String gift = "";
	public ActionType type = ActionType.COMMAND;
	/** For {@link ActionType#COMMAND}: a Minecraft command, with or without the leading slash. May contain {user}, {gift} and {count}. */
	public String command = "";
	/** For screen effects: how long one run lasts. */
	public double effectSeconds = 10;
	/** For {@link ActionType#NUKE}: whether it kills every player in the world, or only the host. */
	public boolean killEveryone = false;
	/** Optional text under the on-screen notification, saying what the gift does. */
	public String description = "";
	/** Whether the on-screen notification and ding play. */
	public boolean notify = true;
	/** true: a combo of 10 runs the action 10 times. false: once, when the combo ends. */
	public boolean perGift = true;

	public GiftAction() {
	}

	public GiftAction(String gift, String command, boolean notify, boolean perGift) {
		this.gift = gift;
		this.command = command;
		this.notify = notify;
		this.perGift = perGift;
	}

	public static GiftAction effect(String gift, ActionType type, double seconds, boolean notify, boolean perGift) {
		GiftAction action = new GiftAction(gift, "", notify, perGift);
		action.type = type;
		action.effectSeconds = seconds;
		return action;
	}

	/** Unfinished lines are kept in the list but never run. */
	public boolean isComplete() {
		return !gift.isBlank() && (type != ActionType.COMMAND || !GiftText.stripSlash(command).isEmpty());
	}

	public boolean matches(String giftName) {
		return isComplete() && gift.trim().equalsIgnoreCase(giftName.trim());
	}
}

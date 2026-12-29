package com.iceyatom.pa9minigames.tiktoklive;

/** One line of the gift list: which gift to react to, and what to do. Edited in place by the screen. */
public final class GiftAction {
	/** Gift name as TikTok shows it, e.g. "Rose". Case and surrounding spaces are ignored. */
	public String gift = "";
	/** Minecraft command, with or without the leading slash. May contain {user}, {gift} and {count}. */
	public String command = "";
	/** Whether the on-screen notification and ding play. */
	public boolean notify = true;
	/** true: a combo of 10 runs the command 10 times. false: once, when the combo ends. */
	public boolean perGift = true;

	public GiftAction() {
	}

	public GiftAction(String gift, String command, boolean notify, boolean perGift) {
		this.gift = gift;
		this.command = command;
		this.notify = notify;
		this.perGift = perGift;
	}

	/** Blank lines are kept in the list but never run. */
	public boolean isComplete() {
		return !gift.isBlank() && !GiftText.stripSlash(command).isEmpty();
	}

	public boolean matches(String giftName) {
		return isComplete() && gift.trim().equalsIgnoreCase(giftName.trim());
	}
}

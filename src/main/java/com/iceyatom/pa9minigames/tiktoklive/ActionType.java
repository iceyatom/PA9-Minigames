package com.iceyatom.pa9minigames.tiktoklive;

import com.google.gson.annotations.SerializedName;

import java.util.Locale;

/** What a gift does: run a command, or change how the world is drawn for a while. */
public enum ActionType {
	@SerializedName("command") COMMAND,
	@SerializedName("flip_horizontal") FLIP_HORIZONTAL,
	@SerializedName("flip_vertical") FLIP_VERTICAL,
	@SerializedName("stretch") STRETCH;

	/** Used for language keys and, for screen effects, the name of the file in {@code post_effect}. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public boolean isEffect() {
		return this != COMMAND;
	}
}

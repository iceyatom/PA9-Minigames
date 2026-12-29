package com.iceyatom.pa9minigames.tiktoklive;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.iceyatom.pa9minigames.PA9Minigames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** The TikTok Live settings, shared by every world and stored in {@code config/pa9-tiktok-live.json}. */
public final class TikTokLiveSettings {
	public static final String FILE_NAME = "pa9-tiktok-live.json";
	public static final double MAX_COOLDOWN_SECONDS = 3600;
	public static final double MIN_EFFECT_SECONDS = 0.1;
	public static final double MAX_EFFECT_SECONDS = 3600;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	public String username = "";
	public double cooldownSeconds = 1;
	public List<GiftAction> gifts = new ArrayList<>();

	public long cooldownMs() {
		return Math.round(cooldownSeconds * 1000);
	}

	/** Loads the file. A missing file gives the defaults; an unreadable one is kept as a .broken copy. */
	public static TikTokLiveSettings load(Path path) {
		if (Files.exists(path)) {
			try {
				TikTokLiveSettings settings = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), TikTokLiveSettings.class);
				if (settings != null) {
					settings.sanitize();
					return settings;
				}
			} catch (IOException | JsonParseException e) {
				PA9Minigames.LOGGER.warn("Could not read {}, using defaults: {}", path, e.toString());
				try {
					Files.copy(path, path.resolveSibling(path.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException copyError) {
					PA9Minigames.LOGGER.warn("Could not back up {}: {}", path, copyError.toString());
				}
			}
		}
		return new TikTokLiveSettings();
	}

	public void save(Path path) {
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			Files.writeString(temp, GSON.toJson(this), StandardCharsets.UTF_8);
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			PA9Minigames.LOGGER.warn("Could not write {}: {}", path, e.toString());
		}
	}

	/** Hand-edited files can leave out fields or hold values out of range. */
	private void sanitize() {
		if (username == null) {
			username = "";
		}
		if (!(cooldownSeconds >= 0 && cooldownSeconds <= MAX_COOLDOWN_SECONDS)) {
			cooldownSeconds = 1;
		}
		gifts = gifts == null ? new ArrayList<>() : new ArrayList<>(gifts);
		gifts.removeIf(java.util.Objects::isNull);
		for (GiftAction action : gifts) {
			if (action.gift == null) {
				action.gift = "";
			}
			if (action.command == null) {
				action.command = "";
			}
			if (action.description == null) {
				action.description = "";
			}
			if (action.type == null) {
				action.type = ActionType.COMMAND;
			}
			if (!(action.effectSeconds >= MIN_EFFECT_SECONDS && action.effectSeconds <= MAX_EFFECT_SECONDS)) {
				action.effectSeconds = 10;
			}
		}
	}
}

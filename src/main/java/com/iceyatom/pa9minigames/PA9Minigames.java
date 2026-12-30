package com.iceyatom.pa9minigames;

import com.iceyatom.pa9minigames.randominventory.RandomInventory;
import com.iceyatom.pa9minigames.surprisedrops.SurpriseDrops;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entrypoint. Starts the server side of every minigame in the mod. */
public class PA9Minigames implements ModInitializer {
	public static final String MOD_ID = "pa9minigames";
	public static final String NAME = "PA9 Minigames";
	public static final Logger LOGGER = LoggerFactory.getLogger(NAME);

	@Override
	public void onInitialize() {
		SurpriseDrops.init();
		RandomInventory.init();
		LOGGER.info("{} initialised", NAME);
	}
}

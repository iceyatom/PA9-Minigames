package com.iceyatom.pa9minigames.client.mixin;

import com.iceyatom.pa9minigames.client.tiktoklive.TikTokLiveController;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Adds the gift effects to the screen effects vanilla asks for each frame. They are drawn after the
 * world and the player's hand, and before the HUD and menus, which stay readable.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private List<Identifier> requestedPostEffects;

	@Inject(method = "update", at = @At("TAIL"))
	private void pa9minigames$addGiftEffects(DeltaTracker deltaTracker, CallbackInfo ci) {
		TikTokLiveController.addScreenEffects(requestedPostEffects);
	}
}

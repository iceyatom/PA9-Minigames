package com.iceyatom.pa9minigames.client.mixin;

import com.iceyatom.pa9minigames.client.tiktoklive.NukeCutscene;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the HUD during the nuke cutscene, and draws the fades before and after it. */
@Mixin(Hud.class)
abstract class HudMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void pa9minigames$replaceHud(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (NukeCutscene.extractInsteadOfHud(graphics)) {
			ci.cancel();
		}
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void pa9minigames$fade(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		graphics.nextStratum();
		NukeCutscene.extractFade(graphics);
	}
}

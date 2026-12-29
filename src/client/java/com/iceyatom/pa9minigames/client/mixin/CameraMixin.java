package com.iceyatom.pa9minigames.client.mixin;

import com.iceyatom.pa9minigames.client.tiktoklive.NukeCutscene;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Moves the camera to the nuke cutscene's view while it plays. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void pa9minigames$useCutsceneView(float partialTicks, CallbackInfo ci) {
		NukeCutscene.View view = NukeCutscene.view(partialTicks);
		if (view != null) {
			setRotation(view.yaw(), view.pitch());
			setPosition(view.position());
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void pa9minigames$useCutsceneFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(NukeCutscene.fov(partialTicks, cir.getReturnValueF()));
	}
}

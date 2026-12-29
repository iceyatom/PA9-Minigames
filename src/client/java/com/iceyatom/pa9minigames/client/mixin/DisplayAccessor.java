package com.iceyatom.pa9minigames.client.mixin;

import com.mojang.math.Transformation;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the nuke cutscene set up its client-only display entity. */
@Mixin(Display.class)
public interface DisplayAccessor {
	@Invoker("setTransformation")
	void pa9minigames$setTransformation(Transformation transformation);

	@Invoker("setViewRange")
	void pa9minigames$setViewRange(float range);
}

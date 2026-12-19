package dev.cubism.compat.sable.mixin;

import org.spongepowered.asm.mixin.injection.Coerce;
import dev.cubism.compat.sable.SableSeamCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves a Sable sub-level into the next face when its center crosses an edge of the cube, before the pose of the tick
 * is read. Without it the body keeps the straight gravity of the old face and slides off the planet.
 */
@Mixin(targets = "dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem")
public abstract class SubLevelPhysicsSystemMixin {
	@Inject(method = "updatePose", at = @At("HEAD"))
	private void cubism$crossSubLevelSeam(@Coerce Object subLevel, CallbackInfo ci) {
		SableSeamCompat.crossSubLevel(subLevel, this);
	}
}

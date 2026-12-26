package dev.cubism.compat.sable.mixin;

import dev.cubism.compat.sable.SableTrackingCompat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sable tracks a sub-level to players within {@code sub_level_tracking_range} of its storage position. On the cube a
 * sub-level of a neighbor face is stored hundreds of blocks away from a player standing on another face, even though
 * the seam rendering shows it next to the player. Measure that distance with the player moved into the face region of
 * the sub-level, as {@code ChunkMapTrackedEntityMixin} does for entities, so the sub-level is sent and can be drawn
 * across the seam.
 */
@Mixin(targets = "dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem")
public abstract class SubLevelTrackingSystemMixin {
	@Shadow
	@Final
	private ServerLevel level;

	@Inject(method = "shouldLoad", at = @At("HEAD"), cancellable = true)
	private void cubism$foldedTrackingRange(Player player, Vector3dc position, CallbackInfoReturnable<Boolean> cir) {
		double distanceSqr = SableTrackingCompat.foldedDistanceSqr(
			this.level, position.x(), position.y(), position.z(), player
		);
		if (Double.isNaN(distanceSqr)) {
			return;
		}
		double range = SableTrackingCompat.trackingRange();
		if (Double.isNaN(range)) {
			return;
		}
		cir.setReturnValue(distanceSqr < range * range);
	}
}

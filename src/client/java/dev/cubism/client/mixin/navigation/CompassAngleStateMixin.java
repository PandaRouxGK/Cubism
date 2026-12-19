package dev.cubism.client.mixin.navigation;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.cubism.client.SeamClient;
import dev.cubism.cube.SeamLayout;
import dev.cubism.cube.SeamPaths;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A compass points the way over the edges to a target on another face, as the straight line in the unfolded plane. */
@Mixin(CompassAngleState.class)
public abstract class CompassAngleStateMixin {
	// The return value is adjusted instead of the target local: Sable rewrites getAngleFromEntityToPos without a local
	// variable table, where a ModifyVariable on a STORE slot cannot find its target.
	@ModifyReturnValue(method = "getAngleFromEntityToPos", at = @At("RETURN"))
	private static double cubism$unfoldTarget(double angle, ItemOwner owner, BlockPos pos) {
		SeamLayout layout = SeamClient.layout;
		if (layout == null) {
			return angle;
		}
		Vec3 from = owner.position();
		Vec3 target = Vec3.atCenterOf(pos);
		Vec3 aim = SeamPaths.aim(layout, from, target);
		// Same face: aim returns the target itself, so keep the angle of the game (also the one of Sable on a sub-level).
		if (aim == target) {
			return angle;
		}
		return Math.atan2(aim.z - from.z, aim.x - from.x) / (double) ((float) (Math.PI * 2.0));
	}
}

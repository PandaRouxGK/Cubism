package dev.cubism.mixin.worldgen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cubism.cube.SeamLayout;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.SurfaceExtensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The icebergs of a frozen ocean and the hoodoos of eroded badlands fill the air of a column from a height down to the
 * ground. The space outside the wedge is cleared before the surface is built, so past an edge they filled that air, and
 * the part above the diagonal stood in the sky with no ground under it. They now grow only on ground of their own face,
 * and only inside the wedge.
 *
 * <p>Their height also goes down to nothing toward an edge. Each face grows them up along its own up, so a shape that
 * reached the edge ended in a flat cut there, and a shape cannot bend over the edge: noise read on the cube surface
 * stretched a tall hoodoo into a wall over the edge. With the taper, a shape near an edge slopes down and ends whole on
 * its own face.
 */
@Mixin(SurfaceExtensions.class)
public abstract class MaterialSystemMixin {
	/** Blocks in from an edge over which the height of an iceberg or a hoodoo goes from nothing to its vanilla value. */
	@Unique
	private static final double TAPER = 16.0;

	@WrapOperation(
		method = "extendErodedBadlands",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseColumn;setSolid(I)V")
	)
	private void cubism$hoodoosOnOwnGround(
		NoiseColumn column, int y, Operation<Void> original,
		@Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int z
	) {
		SeamLayout layout = SeamLayout.active();
		if (layout == null || layout.insideWedge(x, y, z)) {
			original.call(column, y);
		}
	}

	@WrapOperation(
		method = "extendFrozenOcean",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/BlockColumn;setBlock(ILnet/minecraft/world/level/block/state/BlockState;)V")
	)
	private void cubism$icebergsOnOwnGround(
		BlockColumn column, int y, BlockState state, Operation<Void> original,
		@Local(argsOnly = true, ordinal = 1) int x, @Local(argsOnly = true, ordinal = 2) int z
	) {
		SeamLayout layout = SeamLayout.active();
		if (layout == null || layout.insideWedge(x, y, z)) {
			original.call(column, y, state);
		}
	}

	/** The second Math.min of each extension is the height of the shape: over Y 64 for a hoodoo, over the sea for an iceberg. */
	@WrapOperation(method = "extendErodedBadlands", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D", ordinal = 1))
	private double cubism$taperHoodoo(
		double a, double b, Operation<Double> original,
		@Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int z
	) {
		return original.call(a, b) * cubism$taper(x, z);
	}

	@WrapOperation(method = "extendFrozenOcean", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D", ordinal = 1))
	private double cubism$taperIceberg(
		double a, double b, Operation<Double> original,
		@Local(argsOnly = true, ordinal = 1) int x, @Local(argsOnly = true, ordinal = 2) int z
	) {
		return original.call(a, b) * cubism$taper(x, z);
	}

	@Unique
	private static double cubism$taper(int x, int z) {
		SeamLayout layout = SeamLayout.active();
		if (layout == null || !layout.inRegion(x, z)) {
			return 1.0;
		}
		int distance = Math.max(Math.abs(x - layout.offsetX(layout.faceIndexAt(x))), Math.abs(z));
		return Math.clamp((layout.radius - distance) / TAPER, 0.0, 1.0);
	}
}

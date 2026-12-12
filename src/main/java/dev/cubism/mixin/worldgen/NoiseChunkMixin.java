package dev.cubism.mixin.worldgen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cubism.cube.SeamLayout;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A column that a structure takes its height from reads air outside the wedge of its face, as the generated chunk does,
 * so that a structure never stands on the wall of the next face. The layout is active only while such a column is read,
 * see {@code NoiseBasedChunkGeneratorMixin}.
 */
@Mixin(NoiseChunk.class)
public abstract class NoiseChunkMixin {
	@WrapOperation(
		method = "prepareColumn",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/Aquifer;computeSubstance(IIID)Lnet/minecraft/world/level/block/state/BlockState;")
	)
	private @Nullable BlockState cubism$airOutsideWedge(
		Aquifer aquifer, int x, int y, int z, double density, Operation<BlockState> original
	) {
		SeamLayout layout = SeamLayout.active();
		if (layout != null && !layout.insideWedge(x, y, z)) {
			return Blocks.AIR.defaultBlockState();
		}
		return original.call(aquifer, x, y, z, density);
	}
}

package dev.cubism.mixin.worldgen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cubism.cube.SeamLayout;
import dev.cubism.worldgen.VanillaHeights;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The rounded ground of a cube sinks under the flat sea next to an edge, and the aquifer puts a barrier of stone between
 * the water of one cell and the air of the next, which stood as a ridge in the open sea. Near the rounded sea the barrier
 * and the open space above it take the sea of their own column instead.
 */
@Mixin(ChunkTerrainBuilder.class)
public abstract class ChunkTerrainBuilderMixin {
	@Unique
	private static final int SEA_BARRIER_RANGE = 24;

	@Unique
	private static final int SEA_SURFACE_DEPTH = 8;

	@Unique
	private static final int AQUIFER_CELL_WIDTH = 16;

	@WrapOperation(
		method = "fillColumn",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/Aquifer;computeSubstance(IIID)Lnet/minecraft/world/level/block/state/BlockState;")
	)
	private @Nullable BlockState cubism$seaInsteadOfBarrier(
		Aquifer aquifer, int x, int y, int z, double density, Operation<BlockState> original
	) {
		BlockState state = original.call(aquifer, x, y, z, density);
		if (density > 0.0) {
			return state;
		}
		SeamLayout layout = SeamLayout.active();
		if (layout == null || layout.nether || state != null && state.is(Blocks.LAVA)) {
			return state;
		}
		int sea = layout.seaLevelAt(x, z, VanillaHeights.SEA_LEVEL);
		// The aquifer cell at the edge reaches one cell in from the band, so the band is checked one cell wide.
		if (!layout.nearEdge(x, z, layout.edgeRounding() + AQUIFER_CELL_WIDTH)) {
			return state;
		}
		if (state == null) {
			if (y >= sea) {
				return Blocks.AIR.defaultBlockState();
			}
			// A cell centered past the edge has no sea, and its barrier stood as a ridge short of the band.
			return y >= sea - SEA_BARRIER_RANGE ? Blocks.WATER.defaultBlockState() : null;
		}
		// Above the rounded sea level and deeper than the surface layer, the aquifer keeps its own water and dry caves.
		return y >= sea - SEA_SURFACE_DEPTH && y < sea ? Blocks.WATER.defaultBlockState() : state;
	}
}

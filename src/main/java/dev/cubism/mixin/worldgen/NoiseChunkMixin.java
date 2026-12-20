package dev.cubism.mixin.worldgen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cubism.cube.SeamLayout;
import dev.cubism.worldgen.VanillaHeights;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A column that a structure takes its height from reads air outside the wedge of its face, as the generated chunk does,
 * so that a structure never stands on the wall of the next face. The layout is active only while such a column is read,
 * see {@code NoiseBasedChunkGeneratorMixin}.
 * <p>
 * The terrain column itself is built here, and next to the rounded sea the aquifer puts a barrier of stone between the
 * water of one cell and the air of the next. Near the edge the barrier takes the sea of its own column instead, as
 * {@code ChunkTerrainBuilderMixin} does for the columns that are filled later, so that it does not stand as a shelf in
 * the open sea.
 */
@Mixin(NoiseChunk.class)
public abstract class NoiseChunkMixin {
	@Unique
	private static final int SEA_BARRIER_RANGE = 24;

	@Unique
	private static final int SEA_SURFACE_DEPTH = 8;

	@Unique
	private static final int AQUIFER_CELL_WIDTH = 16;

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
		BlockState state = original.call(aquifer, x, y, z, density);
		if (density > 0.0) {
			return state;
		}
		if (layout == null || layout.nether || state != null && state.is(Blocks.LAVA)) {
			return state;
		}
		int sea = layout.seaLevelAt(x, z, VanillaHeights.SEA_LEVEL);
		if (!layout.nearEdge(x, z, layout.edgeRounding() + AQUIFER_CELL_WIDTH)) {
			return state;
		}
		if (state == null) {
			if (y >= sea) {
				return Blocks.AIR.defaultBlockState();
			}
			return y >= sea - SEA_BARRIER_RANGE ? Blocks.WATER.defaultBlockState() : null;
		}
		return y >= sea - SEA_SURFACE_DEPTH && y < sea ? Blocks.WATER.defaultBlockState() : state;
	}
}

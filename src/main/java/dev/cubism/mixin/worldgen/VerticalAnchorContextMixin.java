package dev.cubism.mixin.worldgen;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.cubism.cube.SeamLayout;
import dev.cubism.worldgen.VanillaHeights;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Carries the cube of the generator that made the anchor context, so that the anchors of the vanilla data resolve in the
 * storage of the cube. The context is a record of its heights, so the cube is found on the generators that make it.
 */
@Mixin(VerticalAnchor.Context.class)
public abstract class VerticalAnchorContextMixin implements VanillaHeights {
	@Unique
	private @Nullable SeamLayout cubism$layout;

	@ModifyReturnValue(method = "from(Lnet/minecraft/world/level/LevelAccessor;)Lnet/minecraft/world/level/levelgen/VerticalAnchor$Context;", at = @At("RETURN"))
	private static VerticalAnchor.Context cubism$fromLevel(VerticalAnchor.Context context, LevelAccessor level) {
		ChunkGenerator generator = level instanceof WorldGenLevel world
			? world.getLevel().getChunkSource().getGenerator()
			: level instanceof ServerLevel server ? server.getChunkSource().getGenerator() : null;
		return generator == null ? context : cubism$withLayout(context, generator);
	}

	@ModifyReturnValue(
		method = "from(Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/LevelHeightAccessor;)Lnet/minecraft/world/level/levelgen/VerticalAnchor$Context;",
		at = @At("RETURN")
	)
	private static VerticalAnchor.Context cubism$fromGenerator(
		VerticalAnchor.Context context, ChunkGenerator generator, LevelHeightAccessor heights
	) {
		return cubism$withLayout(context, generator);
	}

	@Unique
	private static VerticalAnchor.Context cubism$withLayout(VerticalAnchor.Context context, ChunkGenerator generator) {
		SeamLayout layout = SeamLayout.of(generator);
		// The Nether keeps its storage frame, which is the vanilla one.
		((VanillaHeights) (Object) context).cubism$setLayout(layout != null && !layout.nether ? layout : null);
		return context;
	}

	@Override
	public @Nullable SeamLayout cubism$layout() {
		return this.cubism$layout;
	}

	@Override
	public void cubism$setLayout(@Nullable SeamLayout layout) {
		this.cubism$layout = layout;
	}
}

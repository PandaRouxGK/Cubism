package dev.cubism.mixin.worldgen;

import dev.cubism.cube.SeamLayout;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft calls a world experimental, and asks for a backup every time it opens it, unless each of its dimensions uses a
 * vanilla dimension type and a vanilla generator: {@link WorldDimensions} keeps the lifecycle that
 * {@code isStableOverworld}, {@code isStableNether} and {@code isStableEnd} give. The cube has its own dimension type,
 * its own height, and its own seam settings, so every cube world was experimental: the menu showed the tag, the creation
 * asked for confirmation, and opening the world again asked to back it up first. The mod writes those dimensions itself
 * and loads them with the same version, so they are as stable as the vanilla ones.
 */
@Mixin(WorldDimensions.class)
public class WorldDimensionsMixin {
	@Inject(method = "isStableOverworld", at = @At("HEAD"), cancellable = true)
	private static void cubism$stableOverworld(LevelStem stem, CallbackInfoReturnable<Boolean> cir) {
		if (cubism$isCube(stem.generator())) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "isStableNether", at = @At("HEAD"), cancellable = true)
	private static void cubism$stableNether(LevelStem stem, CallbackInfoReturnable<Boolean> cir) {
		if (cubism$isCube(stem.generator())) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "isStableEnd", at = @At("HEAD"), cancellable = true)
	private static void cubism$stableEnd(LevelStem stem, CallbackInfoReturnable<Boolean> cir) {
		if (cubism$isCube(stem.generator())) {
			cir.setReturnValue(true);
		}
	}

	/** Whether the generator stores a cube in seam regions, so the dimension is one of this mod's own. */
	private static boolean cubism$isCube(ChunkGenerator generator) {
		return generator instanceof NoiseBasedChunkGenerator noise && SeamLayout.isSeam(noise);
	}
}

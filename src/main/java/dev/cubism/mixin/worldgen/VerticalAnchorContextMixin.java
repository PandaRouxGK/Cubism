package dev.cubism.mixin.worldgen;

import dev.cubism.worldgen.VanillaHeights;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The anchor context of a generator carries no layout. The generator that makes it tells the layout, and
 * {@link VanillaHeights} keeps it for the samples of the current thread.
 */
@Mixin(targets = "net.minecraft.world.level.levelgen.VerticalAnchor$Context")
public abstract class VerticalAnchorContextMixin {
	@Inject(
		method = "from(Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/LevelHeightAccessor;)Lnet/minecraft/world/level/levelgen/VerticalAnchor$Context;",
		at = @At("RETURN")
	)
	private static void cubism$rememberLayout(ChunkGenerator generator, LevelHeightAccessor heights, CallbackInfoReturnable<VerticalAnchor.Context> cir) {
		VanillaHeights.remember(generator, cir.getReturnValue());
	}
}

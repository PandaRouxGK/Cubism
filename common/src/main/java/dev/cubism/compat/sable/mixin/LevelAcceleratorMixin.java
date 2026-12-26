package dev.cubism.compat.sable.mixin;

import dev.cubism.cube.SeamLayout;
import dev.cubism.seam.SeamInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes Sable physics read the face that owns a block past a seam of the cube, the same way vanilla collisions do
 * ({@code BlockCollisionsMixin}). Without it a Rapier body near an edge sees cleared air there and falls into space.
 */
@Mixin(targets = "dev.ryanhcode.sable.util.LevelAccelerator")
public abstract class LevelAcceleratorMixin {
	@Shadow
	@Final
	private Level level;

	@Unique
	private SeamLayout cubism$layout;
	@Unique
	private boolean cubism$layoutResolved;

	@Unique
	private SeamLayout cubism$layout() {
		if (!this.cubism$layoutResolved) {
			this.cubism$layout = SeamLayout.of(this.level);
			this.cubism$layoutResolved = true;
		}
		return this.cubism$layout;
	}

	@Unique
	private BlockPos cubism$owner(BlockPos pos) {
		SeamLayout layout = this.cubism$layout();
		if (layout == null || layout.insideWedge(pos.getX(), pos.getY(), pos.getZ())) {
			return pos;
		}
		return SeamInteraction.owner(layout, pos);
	}

	@Inject(method = "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"), cancellable = true)
	private void cubism$seamBlockState(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
		BlockPos owner = this.cubism$owner(pos);
		if (owner == pos) {
			return;
		}
		SeamLayout layout = this.cubism$layout();
		if (this.level instanceof ServerLevel serverLevel) {
			cir.setReturnValue(SeamInteraction.stateAcrossSeam(serverLevel, layout, pos));
		} else {
			cir.setReturnValue(this.level.getBlockState(owner));
		}
	}

	@Inject(method = "getBlockState(Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"), cancellable = true)
	private void cubism$seamBlockStateFromChunk(LevelChunk chunk, BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
		BlockPos owner = this.cubism$owner(pos);
		if (owner == pos) {
			return;
		}
		SeamLayout layout = this.cubism$layout();
		if (this.level instanceof ServerLevel serverLevel) {
			cir.setReturnValue(SeamInteraction.stateAcrossSeam(serverLevel, layout, pos));
		} else {
			cir.setReturnValue(this.level.getBlockState(owner));
		}
	}

	@Inject(method = "getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;", at = @At("HEAD"), cancellable = true)
	private void cubism$seamFluidState(BlockPos pos, CallbackInfoReturnable<FluidState> cir) {
		BlockPos owner = this.cubism$owner(pos);
		if (owner == pos) {
			return;
		}
		SeamLayout layout = this.cubism$layout();
		if (this.level instanceof ServerLevel serverLevel) {
			cir.setReturnValue(SeamInteraction.stateAcrossSeam(serverLevel, layout, pos).getFluidState());
		} else {
			cir.setReturnValue(this.level.getFluidState(owner));
		}
	}
}

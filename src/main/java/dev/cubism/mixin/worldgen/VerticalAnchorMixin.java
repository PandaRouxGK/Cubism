package dev.cubism.mixin.worldgen;

import dev.cubism.worldgen.VanillaHeights;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Anchors of a cube resolve to storage. Since 26.4 every anchor is one record with a type and an offset, so the four
 * vanilla kinds are resolved here: above the bottom counts from the top of the core, and the other kinds take their
 * vanilla Y through {@link VanillaHeights#toStorage}.
 */
@Mixin(VerticalAnchor.class)
public abstract class VerticalAnchorMixin {
	@Inject(method = "resolveY", at = @At("HEAD"), cancellable = true)
	private void cubism$resolveOnCube(VerticalAnchor.Context context, CallbackInfoReturnable<Integer> cir) {
		Integer value = VanillaHeights.resolve((VerticalAnchor) (Object) this, context);
		if (value != null) {
			cir.setReturnValue(value);
		}
	}
}

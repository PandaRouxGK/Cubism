package dev.cubism.mixin.worldgen;

import dev.cubism.cube.SeamLayout;
import dev.cubism.worldgen.VanillaHeights;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every anchor of a cube resolves in storage. An anchor above the bottom counts from the top of the core, so that
 * diamonds and the other deepest ores stay over the core at their vanilla depth, however deep the core is. An anchor at
 * a vanilla Y in the crust takes that Y on the stretched stone and deepslate of the cube.
 */
@Mixin(VerticalAnchor.class)
public abstract class VerticalAnchorMixin {
	@Inject(method = "resolveY", at = @At("HEAD"), cancellable = true)
	private void cubism$inStorage(VerticalAnchor.Context context, CallbackInfoReturnable<Integer> cir) {
		SeamLayout layout = ((VanillaHeights) (Object) context).cubism$layout();
		if (layout == null) {
			return;
		}
		VerticalAnchor anchor = (VerticalAnchor) (Object) this;
		int offset = anchor.offset();
		cir.setReturnValue(switch (anchor.type()) {
			case ABSOLUTE -> VanillaHeights.toStorage(context, offset);
			case ABOVE_BOTTOM -> layout.surfaceY - layout.coreDepth + offset;
			case BELOW_TOP -> VanillaHeights.toStorage(context, VanillaHeights.TOP_Y - offset);
			case RELATIVE_TO_SEA_LEVEL -> VanillaHeights.toStorage(context, VanillaHeights.SEA_LEVEL + offset);
		});
	}
}

package dev.cubism.client.compat.voxy.mixin;

import dev.cubism.client.compat.voxy.VoxyVulkanFace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Voxy draws its Vulkan frame from the end of the terrain pass, once, without a face index. Cubism draws the terrain
 * once per face of the cube, so this frame runs once per face: it takes the face here, before Voxy's own call, and
 * gives it the index of the face for the mask. See {@link VoxyVulkanFace}.
 */
@Mixin(targets = "me.cortex.voxy.client.core.VoxyTerrainRendering")
public class VoxyTerrainRenderingMixin {
	@Inject(method = {"renderOpaque", "renderOpaqueFromCutout"}, at = @At("HEAD"), cancellable = true)
	private static void cubism$faceIndex(CallbackInfo ci) {
		if (VoxyVulkanFace.renderWithFace()) {
			ci.cancel();
		}
	}
}

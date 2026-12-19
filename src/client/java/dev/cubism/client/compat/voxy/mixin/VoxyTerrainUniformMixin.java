package dev.cubism.client.compat.voxy.mixin;

import dev.cubism.client.compat.voxy.VoxyFaces;
import me.cortex.voxy.client.core.vk.render.VkViewport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the scene uniform upload of the Vulkan terrain renderer of Voxy when the cube is on, to write the face
 * region of the cube after the fields that Voxy writes. The patched shaders read it to drop the levels of detail
 * outside the face.
 */
@Mixin(targets = "me.cortex.voxy.client.core.vk.render.VkTerrainRenderer", remap = false)
public abstract class VoxyTerrainUniformMixin {
	@Inject(method = "uploadUniform", at = @At("HEAD"), cancellable = true, remap = false)
	private void cubism$region(VkViewport viewport, CallbackInfo ci) {
		if (VoxyFaces.uploadVulkanUniform(this, viewport)) {
			ci.cancel();
		}
	}
}

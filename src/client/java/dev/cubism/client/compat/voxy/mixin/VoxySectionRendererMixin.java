package dev.cubism.client.compat.voxy.mixin;

import dev.cubism.client.compat.voxy.VoxyFaces;
import me.cortex.voxy.client.core.gl.GlBuffer;
import me.cortex.voxy.client.core.rendering.section.backend.mdic.MDICSectionRenderer;
import me.cortex.voxy.client.core.rendering.section.backend.mdic.MDICViewport;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/** Gives the shaders of Voxy the wedge of the face that draws, see {@link VoxyFaces#region}. */
@Mixin(value = MDICSectionRenderer.class, remap = false)
public abstract class VoxySectionRendererMixin {
	@Shadow
	@Final
	private GlBuffer uniform;

	@Shadow
	private void uploadUniformBuffer(MDICViewport viewport) {
	}

	/** The second pass for water draws with the list of each face, and the scene block holds the last face that drew. */
	@Inject(method = "renderTranslucent", at = @At("HEAD"))
	private void cubism$sceneOfFace(MDICViewport viewport, CallbackInfo ci) {
		if (VoxyFaces.waterPass()) {
			this.uploadUniformBuffer(viewport);
		}
	}

	@Inject(method = "uploadUniformBuffer", at = @At("TAIL"))
	private void cubism$uploadRegion(MDICViewport viewport, CallbackInfo ci) {
		float[] region = VoxyFaces.region(viewport);
		// The patched scene block puts the wedge after the members of Voxy, at byte 96.
		long ptr = cubism$upload(this.uniform, 96L, region.length * 4L);
		for (int i = 0; i < region.length; i++) {
			MemoryUtil.memPutFloat(ptr + i * 4L, region[i]);
		}
		cubism$commit();
	}

	// The release jar keeps the singleton on UploadStream and types the target buffer as
	// GlBuffer; the 26.4 port moved the singleton to AbstractUploadStream.INSTANCE() and
	// types the target as the backend-neutral IDeviceBuffer. Both calls are resolved here
	// so this mod keeps compiling against the release jar. Resolved once, on the first frame.
	@Unique
	private static Object STREAM;
	@Unique
	private static Method UPLOAD;
	@Unique
	private static Method COMMIT;

	@Unique
	private static void cubism$resolve() throws ReflectiveOperationException {
		if (UPLOAD != null) {
			return;
		}
		Class<?> streamClass = Class.forName("me.cortex.voxy.client.core.rendering.util.UploadStream");
		try {
			UPLOAD = streamClass.getMethod("upload", GlBuffer.class, long.class, long.class);
			COMMIT = streamClass.getMethod("commit");
			STREAM = streamClass.getField("INSTANCE").get(null);
		} catch (NoSuchFieldException | NoSuchMethodException portShape) {
			Class<?> base = Class.forName("me.cortex.voxy.client.core.rendering.util.AbstractUploadStream");
			Class<?> target = Class.forName("me.cortex.voxy.client.core.rendering.util.IDeviceBuffer");
			UPLOAD = base.getMethod("upload", target, long.class, long.class);
			COMMIT = base.getMethod("commit");
			STREAM = base.getMethod("INSTANCE").invoke(null);
		}
	}

	@Unique
	private static long cubism$upload(GlBuffer buffer, long offset, long size) {
		try {
			cubism$resolve();
			return (long) UPLOAD.invoke(STREAM, buffer, offset, size);
		} catch (ReflectiveOperationException failed) {
			throw new IllegalStateException("Voxy upload stream rejected the face region", failed);
		}
	}

	@Unique
	private static void cubism$commit() {
		try {
			cubism$resolve();
			COMMIT.invoke(STREAM);
		} catch (ReflectiveOperationException failed) {
			throw new IllegalStateException("Voxy upload stream could not commit the face region", failed);
		}
	}
}

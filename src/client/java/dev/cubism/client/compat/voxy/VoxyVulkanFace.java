package dev.cubism.client.compat.voxy;

import dev.cubism.client.compat.sodium.SeamFaces;
import me.cortex.voxy.client.core.IVoxyRenderSystemHolder;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The face index that Voxy needs to mask the faces that the camera cannot see, on its Vulkan core.
 *
 * <p>Voxy draws once per face of the cube, because Sodium draws the terrain once per face and Voxy draws from inside
 * that draw. Each of these frames hands Voxy the depth of the frame after its terrain. Voxy copies that depth into two
 * images of its own and, on the next face, rejects the pixels that an earlier face hides, see its
 * {@code renderFrame(..., int faceIndex)}. The index is 1 for the first face and one more for each later face; 0 means
 * "no face masking" and is what every other user of Voxy gets.
 *
 * <p>The call sits in a class of Voxy that an earlier Voxy does not have, and its arguments use the classes of the
 * Vulkan core, so it is made by reflection: this compiles against Voxy as published, and does nothing when the class or
 * the method is missing.
 */
public final class VoxyVulkanFace {
	private static final Logger LOGGER = LoggerFactory.getLogger("cubism");
	private static final String TERRAIN = "me.cortex.voxy.client.core.VoxyTerrainRendering";
	/** Set to false to leave Voxy on its single pass, for a comparison of the same scene. */
	private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("cubism.voxyFaceMask", "true"));
	private static boolean reported;

	private static Class<?> terrain;
	private static java.lang.reflect.Field matrices, camera, opaqueRendered;
	private static java.lang.reflect.Method adapter, renderFrame;
	private static java.lang.reflect.Field vkCore;
	private static java.lang.reflect.Method renderPassOpen, irisShadowActive;
	private static boolean missing;

	private VoxyVulkanFace() {}

	/**
	 * Draws the levels of detail of the current face with the face index, then returns true when the caller must not
	 * draw the frame again. Returns false when this is not a face of the cube, when the backend is not the Vulkan core,
	 * or when the frame of this face already ran: Voxy then draws the frame as it did before.
	 */
	public static boolean renderWithFace() {
		if (!ENABLED || missing || !SeamFaces.active()) {
			return false;
		}
		try {
			if (!resolve()) {
				return false;
			}
			if (matrices.get(null) == null || opaqueRendered.getBoolean(null) || (boolean) irisShadowActive.invoke(null)) {
				return false;
			}
			Object host = adapter.invoke(null);
			if (host == null || (boolean) renderPassOpen.invoke(host)) {
				return false;
			}
			Object system = IVoxyRenderSystemHolder.getNullable();
			Object core = system == null ? null : vkCore.get(system);
			if (core == null) {
				return false;
			}
			Object frame = matrices.get(null);
			Object cameraState = camera.get(null);
			int face = SeamFaces.currentFace() + 1;
			if (!reported) {
				reported = true;
				LOGGER.info("Cubism draws the levels of detail of Voxy per face, with the face index for its mask");
			}
			renderFrame.invoke(core, Minecraft.getInstance().gameRenderer.mainRenderTarget(), host, frame,
				(double) CAMERA_X.get(cameraState), (double) CAMERA_Y.get(cameraState), (double) CAMERA_Z.get(cameraState), face);
			opaqueRendered.setBoolean(null, true);
			// A face drawn: the next face of this frame masks against its depth.
			return true;
		} catch (ReflectiveOperationException | RuntimeException e) {
			missing = true;
			LOGGER.warn("Cubism could not draw the levels of detail of Voxy per face: it keeps the single pass", e);
			return false;
		}
	}

	private static java.lang.reflect.Field CAMERA_X, CAMERA_Y, CAMERA_Z;

	private static boolean resolve() throws ReflectiveOperationException {
		if (terrain != null) {
			return true;
		}
		try {
			terrain = Class.forName(TERRAIN);
			matrices = field(terrain, "matrices");
			camera = field(terrain, "camera");
			opaqueRendered = field(terrain, "opaqueRendered");
			adapter = terrain.getDeclaredMethod("adapter");
			adapter.setAccessible(true);
			Class<?> host = adapter.getReturnType();
			renderPassOpen = host.getMethod("minecraftRenderPassOpen");
			irisShadowActive = Class.forName("me.cortex.voxy.client.core.util.IrisUtil").getMethod("irisShadowActive");
			vkCore = field(me.cortex.voxy.client.core.VoxyRenderSystem.class, "vkCore");
			renderFrame = null;
			for (var method : vkCore.getType().getMethods()) {
				var params = method.getParameterTypes();
				if (method.getName().equals("renderFrame") && params.length == 7 && params[6] == int.class) {
					renderFrame = method;
					break;
				}
			}
			CAMERA_X = field(CameraTransform.class, "x");
			CAMERA_Y = field(CameraTransform.class, "y");
			CAMERA_Z = field(CameraTransform.class, "z");
			if (renderFrame == null) {
				throw new NoSuchMethodException("Voxy has no renderFrame with a face index");
			}
			return true;
		} catch (ReflectiveOperationException e) {
			missing = true;
			LOGGER.info("Cubism does not mask the faces of Voxy on this version: " + e.getMessage());
			return false;
		}
	}

	private static java.lang.reflect.Field field(Class<?> owner, String name) throws NoSuchFieldException {
		java.lang.reflect.Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}
}

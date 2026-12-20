package dev.cubism.client.compat.sable;

import dev.cubism.client.SeamClient;
import dev.cubism.client.render.SeamRenderer;
import dev.cubism.cube.SeamLayout;
import dev.cubism.seam.SeamInteraction;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/**
 * Folds the Sable sub-levels of the neighbor faces of the cube into the frame of the camera face. Sable extracts a
 * sub-level snapshot at its storage position and orientation; viewed from another face, that position is hundreds of
 * blocks away and the sub-level is not seen, while Cubism's seam rendering shows entities and blocks there. Sable
 * exposes {@code SablePlotTerrainHooks} for terrain added to a view; this registers a hook that turns every snapshot of
 * another face region with the same rigid motion as the seam rendering. Reflection keeps Cubism free of a compile-time
 * Sable dependency.
 */
public final class SablePlotTerrainCompat {
	private static boolean registered;
	private static Class<?> snapshotClass;
	private static Constructor<?> snapshotConstructor;
	private static Method originAccessor;
	private static Method orientationAccessor;
	private static Method meshAccessor;
	private static Method scaleAccessor;
	private static Method lightingAccessor;
	private static Method skyLightAccessor;
	private static Method extensionsAccessor;
	private static boolean reflectionFailureLogged;

	private SablePlotTerrainCompat() {}

	public static void registerIfLoaded() {
		if (registered || !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sable")) {
			return;
		}
		try {
			Class<?> hooks = Class.forName("dev.ryanhcode.sable.api.render.SablePlotTerrainHooks");
			Class<?> hook = Class.forName("dev.ryanhcode.sable.api.render.SablePlotTerrainHooks$Hook");
			InvocationHandler handler = (proxy, method, args) -> {
				if ("addPlotTerrain".equals(method.getName()) && args != null && args.length == 4) {
					addPlotTerrain((ClientLevel) args[0], (Camera) args[1], asList(args[3]));
				}
				return null;
			};
			Object instance = Proxy.newProxyInstance(hooks.getClassLoader(), new Class<?>[] {hook}, handler);
			hooks.getMethod("register", hook).invoke(null, instance);
			registered = true;
		} catch (Throwable error) {
			org.slf4j.LoggerFactory.getLogger("cubism").error("Could not register the Sable plot terrain hook", error);
		}
	}

	@SuppressWarnings("unchecked")
	private static List<Object> asList(Object terrain) {
		return (List<Object>) terrain;
	}

	private static boolean loadReflection() {
		if (snapshotConstructor != null) {
			return true;
		}
		try {
			snapshotClass = Class.forName("dev.ryanhcode.sable.sublevel.render.vanilla.PlotSectionMesh$Snapshot");
			snapshotConstructor = snapshotClass.getConstructor(
				Class.forName("dev.ryanhcode.sable.sublevel.render.vanilla.PlotSectionMesh"),
				Vec3.class, Quaternionfc.class, Vector3fc.class, CardinalLighting.class, int.class, List.class
			);
			originAccessor = snapshotClass.getMethod("cameraRelativeOrigin");
			orientationAccessor = snapshotClass.getMethod("orientation");
			meshAccessor = snapshotClass.getMethod("mesh");
			scaleAccessor = snapshotClass.getMethod("scale");
			lightingAccessor = snapshotClass.getMethod("lighting");
			skyLightAccessor = snapshotClass.getMethod("skyLightScale");
			extensionsAccessor = snapshotClass.getMethod("extensions");
			return true;
		} catch (Throwable error) {
			if (!reflectionFailureLogged) {
				reflectionFailureLogged = true;
				org.slf4j.LoggerFactory.getLogger("cubism").error("Could not read a Sable plot terrain snapshot", error);
			}
			return false;
		}
	}

	private static void addPlotTerrain(ClientLevel viewLevel, Camera camera, List<Object> terrain) {
		if (terrain.isEmpty()) {
			return;
		}
		SeamLayout layout = SeamLayout.of(viewLevel);
		if (layout == null) {
			return;
		}
		Vec3 cameraPos = camera.position();
		int cameraRegion = SeamInteraction.regionFace(layout, cameraPos.x, cameraPos.z);
		if (cameraRegion < 0 || cameraRegion >= SeamLayout.FACES.length) {
			return;
		}
		if (!loadReflection()) {
			return;
		}
		double reach = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0;
		for (int i = 0; i < terrain.size(); i++) {
			Object snapshot = terrain.get(i);
			try {
				Vec3 relative = (Vec3) originAccessor.invoke(snapshot);
				Vec3 world = cameraPos.add(relative);
				int region = layout.regionAt(Mth.floor(world.x), Mth.floor(world.z));
				if (region < 0 || region >= SeamLayout.FACES.length || region == cameraRegion) {
					continue;
				}
				int[] motion = layout.motion(region, cameraRegion);
				if (motion[4] == -1 && !SeamClient.seesOpposite(layout, cameraPos, reach)
					|| SeamClient.faceHidden(layout, cameraPos, region)) {
					continue;
				}
				Vec3 shown = SeamInteraction.move(motion, world).subtract(cameraPos);
				Quaternionfc oldOrientation = (Quaternionfc) orientationAccessor.invoke(snapshot);
				Quaternionf orientation = new Quaternionf(SeamRenderer.motionRotation(motion)).mul(oldOrientation);
				Object mesh = meshAccessor.invoke(snapshot);
				Vector3fc scale = (Vector3fc) scaleAccessor.invoke(snapshot);
				CardinalLighting lighting = (CardinalLighting) lightingAccessor.invoke(snapshot);
				int skyLightScale = (int) skyLightAccessor.invoke(snapshot);
				@SuppressWarnings("unchecked")
				List<Object> extensions = (List<Object>) extensionsAccessor.invoke(snapshot);
				terrain.set(i, snapshotConstructor.newInstance(mesh, shown, orientation, scale, lighting, skyLightScale, extensions));
			} catch (Throwable error) {
				if (!reflectionFailureLogged) {
					reflectionFailureLogged = true;
					org.slf4j.LoggerFactory.getLogger("cubism").error("Could not fold a Sable plot terrain snapshot across a seam", error);
				}
				return;
			}
		}
	}
}

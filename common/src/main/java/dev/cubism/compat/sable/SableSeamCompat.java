package dev.cubism.compat.sable;

import dev.cubism.cube.SeamLayout;
import dev.cubism.seam.SeamInteraction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Moves a Sable sub-level across an edge of the cube as Cubism moves an entity: the pose and the velocity turn into
 * the frame of the face that owns the position. Called from a compat mixin only when Sable is loaded, through
 * reflection so that Cubism builds and runs without Sable.
 */
public final class SableSeamCompat {
	private static final double MARGIN = 0.5;

	private SableSeamCompat() {}


	/**
	 * Distance squared from the eye to a Sable sub-level hit. Sable's raycast returns the hit in the plot coordinates
	 * of the sub-level, not in the world frame of the eye, so the distance is measured in the plot. Returns -1 when
	 * the hit is not in a sub-level or Sable cannot be read.
	 */
	public static double subLevelHitDistanceSqr(Level level, BlockHitResult hit, Vec3 eye) {
		try {
			Object helper = Class.forName("dev.ryanhcode.sable.Sable").getField("HELPER").get(null);
			Object subLevel = null;
			for (Method method : helper.getClass().getMethods()) {
				Class<?>[] parameters = method.getParameterTypes();
				if (!method.getName().equals("getContaining") || parameters.length != 2
					|| !parameters[0].isInstance(level) || !parameters[1].isInstance(hit.getBlockPos())) {
					continue;
				}
				method.setAccessible(true);
				subLevel = method.invoke(helper, level, hit.getBlockPos());
				break;
			}
			if (subLevel == null) {
				return -1.0;
			}
			Object pose = null;
			try {
				Class<?> subLevelClass = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
				pose = level.getClass().getMethod("sable$getPose", subLevelClass).invoke(level, subLevel);
			} catch (Throwable ignored) {
			}
			if (pose == null) {
				pose = invoke(subLevel, "logicalPose", new Class<?>[0]);
			}
			Class<?> poseClass = Class.forName("dev.ryanhcode.sable.companion.math.Pose3dc");
			Vec3 plotEye = (Vec3) poseClass.getMethod("transformPositionInverse", Vec3.class).invoke(pose, eye);
			return plotEye.distanceToSqr(hit.getLocation());
		} catch (Throwable ignored) {
			return -1.0;
		}
	}

	public static void crossSubLevel(Object subLevel, Object physicsSystem) {
		try {
			Level level = (Level) invoke(subLevel, "getLevel", new Class<?>[0]);
			SeamLayout layout = level == null ? null : SeamLayout.of(level);
			if (layout == null) {
				return;
			}

			Object pose = invoke(subLevel, "logicalPose", new Class<?>[0]);
			Object pos = invoke(pose, "position", new Class<?>[0]);
			double px = number(pos, "x");
			double py = number(pos, "y");
			double pz = number(pos, "z");

			int region = SeamInteraction.regionFace(layout, px, pz);
			if (region < 0 || region == SeamLayout.SPACE) {
				return;
			}
			int face = layout.crossingFace(px, py, pz, MARGIN);
			if (face < 0 || face == region) {
				return;
			}
			int target = layout.crossingTarget(region, face, px, py, pz);
			if (target == SeamLayout.SPACE || target == region || target < 0 || target >= SeamLayout.FACES.length) {
				return;
			}

			int[] m = layout.motion(region, target);
			Object pipeline = field(physicsSystem, "pipeline");

			Object oldLinear = readVelocity(pipeline, subLevel, "getLinearVelocity");
			Object oldAngular = readVelocity(pipeline, subLevel, "getAngularVelocity");
			double lx = number(oldLinear, "x"), ly = number(oldLinear, "y"), lz = number(oldLinear, "z");
			double ax = number(oldAngular, "x"), ay = number(oldAngular, "y"), az = number(oldAngular, "z");

			// The body turns about its center: the position moves with the face motion, the orientation turns by it.
			Vec3 moved = SeamInteraction.move(m, new Vec3(px, py, pz));
			Object orientation = invoke(pose, "orientation", new Class<?>[0]);
			double[] q = multiply(rotationQuaternion(m), new double[] {
				number(orientation, "x"), number(orientation, "y"), number(orientation, "z"), number(orientation, "w")
			});

			Class<?> vec3 = Class.forName("org.joml.Vector3d");
			Class<?> quad = Class.forName("org.joml.Quaterniond");
			Object newPosition = vec3.getConstructor(double.class, double.class, double.class).newInstance(moved.x, moved.y, moved.z);
			Object newOrientation = quad.getConstructor(double.class, double.class, double.class, double.class).newInstance(q[0], q[1], q[2], q[3]);
			findMethod(pipeline.getClass(), "teleport", 3).invoke(pipeline, subLevel, newPosition, newOrientation);

			// Turn the velocity with the frame: Rapier keeps the old vector across a teleport.
			Vec3 turnedLinear = SeamInteraction.rotate(m, new Vec3(lx, ly, lz));
			Vec3 turnedAngular = SeamInteraction.rotate(m, new Vec3(ax, ay, az));
			Object nowLinear = readVelocity(pipeline, subLevel, "getLinearVelocity");
			Object nowAngular = readVelocity(pipeline, subLevel, "getAngularVelocity");
			Object addLinear = vec3.getConstructor(double.class, double.class, double.class).newInstance(
				turnedLinear.x - number(nowLinear, "x"), turnedLinear.y - number(nowLinear, "y"), turnedLinear.z - number(nowLinear, "z"));
			Object addAngular = vec3.getConstructor(double.class, double.class, double.class).newInstance(
				turnedAngular.x - number(nowAngular, "x"), turnedAngular.y - number(nowAngular, "y"), turnedAngular.z - number(nowAngular, "z"));
			Method addVelocity = findMethod(pipeline.getClass(), "addLinearAndAngularVelocity", 3);
			addVelocity.invoke(pipeline, subLevel, addLinear, addAngular);

			// The last pose turns with the body, so the velocity of the tick is not a jump across the cube.
			Object lastPose = invoke(subLevel, "lastPose", new Class<?>[0]);
			Object lastPos = invoke(lastPose, "position", new Class<?>[0]);
			Object lastOrientation = invoke(lastPose, "orientation", new Class<?>[0]);
			Vec3 oldLast = SeamInteraction.move(m, new Vec3(number(lastPos, "x"), number(lastPos, "y"), number(lastPos, "z")));
			double[] lastQ = multiply(rotationQuaternion(m), new double[] {
				number(lastOrientation, "x"), number(lastOrientation, "y"), number(lastOrientation, "z"), number(lastOrientation, "w")
			});
			invoke(lastPos, "set", new Class<?>[] {double.class, double.class, double.class}, oldLast.x, oldLast.y, oldLast.z);
			invoke(lastOrientation, "set", new Class<?>[] {double.class, double.class, double.class, double.class}, lastQ[0], lastQ[1], lastQ[2], lastQ[3]);
		} catch (Throwable error) {
			throw new RuntimeException("Cubism could not move a Sable sub-level across a seam", error);
		}
	}

	private static Class<?> vec3c() throws ClassNotFoundException {
		return Class.forName("org.joml.Vector3d");
	}

	private static Class<?> quadc() throws ClassNotFoundException {
		return Class.forName("org.joml.Quaterniond");
	}

	private static Object readVelocity(Object pipeline, Object body, String name) throws Exception {
		Method method = findMethod(pipeline.getClass(), name, 2);
		Object dest = vec3c().getConstructor().newInstance();
		method.invoke(pipeline, body, dest);
		return dest;
	}

	private static double number(Object object, String name) throws Exception {
		return ((Number) invoke(object, name, new Class<?>[0])).doubleValue();
	}

	private static Object invoke(Object target, String name, Class<?>[] types, Object... args) throws Exception {
		Class<?> type = target.getClass();
		while (type != null) {
			try {
				Method method = type.getDeclaredMethod(name, types);
				method.setAccessible(true);
				return method.invoke(target, args);
			} catch (NoSuchMethodException ignored) {
				type = type.getSuperclass();
			}
		}
		throw new NoSuchMethodException(target.getClass().getName() + "." + name);
	}

	private static Method findMethod(Class<?> type, String name, int parameters) throws NoSuchMethodException {
		for (Class<?> current = type; current != null; current = current.getSuperclass()) {
			for (Method method : current.getDeclaredMethods()) {
				if (method.getName().equals(name) && method.getParameterCount() == parameters) {
					method.setAccessible(true);
					return method;
				}
			}
		}
		for (Method method : type.getMethods()) {
			if (method.getName().equals(name) && method.getParameterCount() == parameters) {
				method.setAccessible(true);
				return method;
			}
		}
		throw new NoSuchMethodException(type.getName() + "." + name + "/" + parameters);
	}

	private static Object field(Object target, String name) throws Exception {
		for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
			try {
				Field value = type.getDeclaredField(name);
				value.setAccessible(true);
				return value.get(target);
			} catch (NoSuchFieldException ignored) {
			}
		}
		throw new NoSuchFieldException(target.getClass().getName() + "." + name);
	}

	/** Quaternion of a rotation matrix in the layout of {@link SeamInteraction#rotate(int[], Vec3)}. */
	private static double[] rotationQuaternion(int[] m) {
		double r00 = m[0], r01 = m[1], r02 = m[2];
		double r10 = m[3], r11 = m[4], r12 = m[5];
		double r20 = m[6], r21 = m[7], r22 = m[8];
		double trace = r00 + r11 + r22;
		double x, y, z, w;
		if (trace > 0.0) {
			double s = Math.sqrt(trace + 1.0) * 2.0;
			w = 0.25 * s;
			x = (r21 - r12) / s;
			y = (r02 - r20) / s;
			z = (r10 - r01) / s;
		} else if (r00 > r11 && r00 > r22) {
			double s = Math.sqrt(1.0 + r00 - r11 - r22) * 2.0;
			w = (r21 - r12) / s;
			x = 0.25 * s;
			y = (r01 + r10) / s;
			z = (r02 + r20) / s;
		} else if (r11 > r22) {
			double s = Math.sqrt(1.0 + r11 - r00 - r22) * 2.0;
			w = (r02 - r20) / s;
			x = (r01 + r10) / s;
			y = 0.25 * s;
			z = (r12 + r21) / s;
		} else {
			double s = Math.sqrt(1.0 + r22 - r00 - r11) * 2.0;
			w = (r10 - r01) / s;
			x = (r02 + r20) / s;
			y = (r12 + r21) / s;
			z = 0.25 * s;
		}
		return new double[] {x, y, z, w};
	}

	/** Hamilton product a * b, quaternions as {x, y, z, w}. */
	private static double[] multiply(double[] a, double[] b) {
		double x = a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1];
		double y = a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0];
		double z = a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3];
		double w = a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2];
		return new double[] {x, y, z, w};
	}
}

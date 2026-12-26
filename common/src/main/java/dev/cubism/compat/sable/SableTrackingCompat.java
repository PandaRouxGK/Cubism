package dev.cubism.compat.sable;

import dev.cubism.cube.SeamLayout;
import dev.cubism.seam.SeamInteraction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Measures the distance from a player to a Sable sub-level the way the seam rendering shows it: a sub-level stored on
 * another face of the cube shows across the seam next to the player, not at its storage position hundreds of blocks
 * away. Sable decides which sub-levels to send to a player by that distance ({@code SubLevelTrackingSystem.shouldLoad}),
 * so without this the sub-levels of a neighbor face are never sent to a player standing on another face, while
 * ordinary entities and terrain are tracked across seams by Cubism's tracking mixins.
 */
public final class SableTrackingCompat {
	private static volatile Method rangeGetter;
	private static volatile Object rangeValue;
	private static volatile boolean rangeFailureLogged;

	private SableTrackingCompat() {}

	/**
	 * Squared distance from {@code player} to a sub-level at {@code subLevel}, with the player moved into the face region
	 * of the sub-level, or {@link Double#NaN} when the level has no cube or both are in the same region (the vanilla
	 * distance then applies).
	 */
	public static double foldedDistanceSqr(Level level, double subX, double subY, double subZ, Player player) {
		SeamLayout layout = SeamLayout.forTracking(level);
		if (layout == null) {
			return Double.NaN;
		}
		int subFace = SeamInteraction.regionFace(layout, subX, subZ);
		int playerFace = SeamInteraction.regionFace(layout, player.getX(), player.getZ());
		if (subFace < 0 || playerFace < 0 || subFace == playerFace) {
			return Double.NaN;
		}
		int[] motion = layout.motion(playerFace, subFace);
		if (motion[4] == -1) {
			// Opposite faces do not share a seam: keep Sable's own distance for them.
			return Double.NaN;
		}
		Vec3 local = SeamInteraction.move(motion, player.position());
		return local.distanceToSqr(subX, subY, subZ);
	}

	/** Sable's configured sub-level tracking range, read through reflection so Cubism stays free of a Sable dependency. */
	public static double trackingRange() {
		Method getter = rangeGetter;
		if (getter == null) {
			try {
				Class<?> config = Class.forName("dev.ryanhcode.sable.SableConfig");
				Field field = config.getField("SUB_LEVEL_TRACKING_RANGE");
				Object value = field.get(null);
				getter = value.getClass().getMethod("getAsDouble");
				getter.setAccessible(true);
				rangeValue = value;
				rangeGetter = getter;
			} catch (Throwable error) {
				if (!rangeFailureLogged) {
					rangeFailureLogged = true;
					org.slf4j.LoggerFactory.getLogger("cubism").error("Could not read Sable's sub-level tracking range", error);
				}
				return Double.NaN;
			}
		}
		try {
			return ((Number) getter.invoke(rangeValue)).doubleValue();
		} catch (Throwable error) {
			if (!rangeFailureLogged) {
				rangeFailureLogged = true;
				org.slf4j.LoggerFactory.getLogger("cubism").error("Could not read Sable's sub-level tracking range", error);
			}
			return Double.NaN;
		}
	}
}

package dev.cubism.compat.immersive_portals;

import dev.cubism.cube.SeamLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Portal position mapping for Immersive Portals. Immersive Portals calls this by reflection, if the mod is
 * installed, in place of its vanilla 8-to-1 scaling, so that a Nether portal leads to the same face of the
 * Nether cube at half or twice the distance from the face center.
 */
public final class CubismPortalCompat {
	private CubismPortalCompat() {}

	/** Returns the destination position, or null when the levels are not a cube overworld and its cube Nether. */
	public static BlockPos mapPortalPosition(ServerLevel fromWorld, ServerLevel toWorld, BlockPos from) {
		SeamLayout fromLayout = SeamLayout.of(fromWorld);
		SeamLayout toLayout = SeamLayout.of(toWorld);
		if (fromLayout == null || toLayout == null || fromLayout.nether == toLayout.nether) {
			return null;
		}
		return toLayout.portalExit(fromLayout, from.getX(), from.getY(), from.getZ());
	}
}

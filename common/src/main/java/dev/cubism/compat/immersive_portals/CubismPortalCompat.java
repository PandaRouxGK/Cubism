package dev.cubism.compat.immersive_portals;

import dev.cubism.cube.SeamLayout;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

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

	/**
	 * The chunks of the neighbor faces that the player sees across the seams of its cube, as packed chunk
	 * positions with their distance in chunks in cube space: {@code {chunkPos, distance, ...}}. Immersive Portals
	 * sends and loads chunks with its own tracker, which replaces Cubism's seam tracking on the chunk map, so it
	 * asks for these chunks here.
	 */
	public static long[] collectSeamChunks(ServerPlayer player, int viewDistance) {
		return collectSeamChunks(SeamLayout.of(player.level()), player.position(), viewDistance);
	}

	/**
	 * The same for a position in the given level. Immersive Portals uses it to preload the cube surface around
	 * a portal destination while the player is still on the other side, so that crossing does not stream the
	 * whole destination cube in afterwards.
	 */
	public static long[] collectSeamChunks(ServerLevel level, double x, double y, double z, int viewDistance) {
		return collectSeamChunks(SeamLayout.of(level), new Vec3(x, y, z), viewDistance);
	}

	private static long[] collectSeamChunks(SeamLayout layout, Vec3 position, int viewDistance) {
		if (layout == null) {
			return new long[0];
		}
		LongOpenHashSet chunks = new LongOpenHashSet();
		layout.collectNeighborChunks(
			Mth.floor(position.x), Mth.floor(position.y), Mth.floor(position.z), viewDistance, chunks
		);
		if (chunks.isEmpty()) {
			return new long[0];
		}
		Vec3 playerCube = layout.storageToCube(position);
		long[] out = new long[chunks.size() * 2];
		int i = 0;
		for (long chunk : chunks) {
			ChunkPos pos = ChunkPos.unpack(chunk);
			int distance = 0;
			Vec3 chunkCube = layout.storageToCube(new Vec3(
				(pos.x() << 4) + 8.5, position.y, (pos.z() << 4) + 8.5
			));
			if (playerCube != null && chunkCube != null) {
				distance = (int) (Math.max(Math.abs(playerCube.x - chunkCube.x), Math.abs(playerCube.z - chunkCube.z)) / 16.0);
			}
			out[i++] = chunk;
			out[i++] = Math.clamp(distance, 0, viewDistance);
		}
		return out;
	}
}

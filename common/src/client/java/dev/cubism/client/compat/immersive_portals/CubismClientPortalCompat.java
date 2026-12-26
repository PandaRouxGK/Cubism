package dev.cubism.client.compat.immersive_portals;

import dev.cubism.client.SeamClient;
import dev.cubism.client.render.SeamRenderer;
import dev.cubism.cube.SeamLayout;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Client hooks that Immersive Portals calls by reflection from its own client chunk map
 * ({@code ImmPtlClientChunkMap}). That map overrides the {@code ClientChunkCache} methods that Cubism's mixin injects
 * into, without calling {@code super}, so Cubism's seam renderer was never told about loaded chunks and drew no
 * neighbor face of the cube. Immersive Portals also changes {@code Minecraft.level} directly, without
 * {@code Minecraft.updateLevelInEngines}, so the Fabric client level event does not fire.
 */
public final class CubismClientPortalCompat {
	private static ClientLevel syncedLevel;
	private static boolean synced;

	private CubismClientPortalCompat() {}

	/** Follows a level change made by Immersive Portals: resets the seam state and seeds its loaded seam chunks. */
	public static void onClientLevelChanged(ClientLevel level) {
		if (synced && level == syncedLevel && SeamClient.layout != null) {
			return;
		}
		synced = true;
		syncedLevel = level;
		SeamRenderer.clear();
		SeamClient.layout = level == null ? null : SeamLayout.of(level);
		seedSeamChunks(level);
	}

	/** Keeps the seam renderer aware of the copies of the view center and radius that the server sends. */
	public static void onViewCenter(int x, int z) {
		SeamClient.viewCenterX = x;
		SeamClient.viewCenterZ = z;
	}

	public static void onViewRadius(int radius) {
		SeamClient.serverViewRadius = radius;
	}

	/** A chunk of the current level got its packet data: add it to the seam renderer if it shows across a seam. */
	public static void onChunkPacket(ClientLevel level, int chunkX, int chunkZ) {
		if (level != Minecraft.getInstance().level || !synced || level != syncedLevel) {
			return;
		}
		ChunkPos pos = new ChunkPos(chunkX, chunkZ);
		// Vanilla marks the sections across the seams of any chunk that changed, whether it is a seam chunk or not.
		SeamRenderer.markAcrossSeamsDirty(pos);
		if (isSeamChunk(chunkX, chunkZ)) {
			SeamRenderer.onChunkLoaded(pos);
		}
	}

	public static void onChunkUnloaded(ClientLevel level, int chunkX, int chunkZ) {
		if (level != Minecraft.getInstance().level || !synced || level != syncedLevel) {
			return;
		}
		if (isSeamChunk(chunkX, chunkZ)) {
			SeamRenderer.onChunkUnloaded(new ChunkPos(chunkX, chunkZ));
		}
	}

	/** The same test as the vanilla client chunk store of Cubism: outside the square, or in another face region. */
	private static boolean isSeamChunk(int chunkX, int chunkZ) {
		SeamLayout layout = SeamClient.layout;
		Minecraft minecraft = Minecraft.getInstance();
		if (layout == null || minecraft.player == null) {
			return false;
		}
		int centerX = minecraft.player.chunkPosition().x();
		int centerZ = minecraft.player.chunkPosition().z();
		int storageRadius = Math.max(2, Math.max(SeamClient.serverViewRadius, minecraft.options.getEffectiveRenderDistance())) + 3;
		return Math.abs(chunkX - centerX) > storageRadius || Math.abs(chunkZ - centerZ) > storageRadius
			|| regionOf(layout, chunkX, chunkZ) != regionOf(layout, centerX, centerZ);
	}

	private static int regionOf(SeamLayout layout, int chunkX, int chunkZ) {
		int x = SectionPos.sectionToBlockCoord(chunkX, 8);
		int region = layout.regionAt(x, SectionPos.sectionToBlockCoord(chunkZ, 8));
		return region < 0 ? layout.faceIndexAt(x) : region;
	}

	/** Registers the seam chunks already in the chunk map of the level, for chunks sent before the level switch. */
	private static void seedSeamChunks(ClientLevel level) {
		SeamLayout layout = SeamClient.layout;
		Minecraft minecraft = Minecraft.getInstance();
		if (layout == null || SeamClient.SODIUM || level == null || minecraft.player == null) {
			return;
		}
		int viewDistance = Math.max(SeamClient.serverViewRadius, minecraft.options.getEffectiveRenderDistance()) + 1;
		LongOpenHashSet chunks = new LongOpenHashSet();
		layout.collectNeighborChunks(
			minecraft.player.getBlockX(), minecraft.player.getBlockY(), minecraft.player.getBlockZ(),
			viewDistance, chunks
		);
		LongIterator iterator = chunks.iterator();
		while (iterator.hasNext()) {
			ChunkPos pos = ChunkPos.unpack(iterator.nextLong());
			if (level.getChunkSource().getChunk(pos.x(), pos.z(), ChunkStatus.FULL, false) != null) {
				SeamRenderer.onChunkLoaded(pos);
				SeamRenderer.markAcrossSeamsDirty(pos);
			}
		}
	}
}

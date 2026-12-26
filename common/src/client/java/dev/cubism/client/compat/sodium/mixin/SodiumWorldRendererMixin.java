package dev.cubism.client.compat.sodium.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.cubism.client.SeamClient;
import dev.cubism.client.render.SeamRenderer;
import dev.cubism.client.compat.sodium.SeamFaces;
import dev.cubism.cube.SeamLayout;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.UniformBufferManager;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTracker;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.SortBehavior;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.caffeinemc.mods.sodium.client.services.PlatformRuntimeInformation;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.oit.OitStage;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives Sodium a section manager per face region, routes chunks and rebuilds to the manager of their face, and draws
 * the faces next to the camera face folded over the seams. Only applies in a world with seams.
 */
@Mixin(value = SodiumWorldRenderer.class, remap = false)
public abstract class SodiumWorldRendererMixin {
	@Shadow private Minecraft client;
	@Shadow private ClientLevel level;
	@Shadow private int renderDistance;
	@Shadow private Vector3d lastCameraPos;
	@Shadow private FogParameters lastFogParameters;
	@Shadow private boolean useTranslucencySorting;
	@Shadow private RenderSectionManager renderSectionManager;
	@Shadow private UniformBufferManager uniformBufferManager;

	@Shadow private void deleteRendererState() {}

	@Shadow public void reload() {}

	/**
	 * Immersive Portals gives every dimension its own LevelRenderer and SodiumWorldRenderer, and it switches the
	 * level and the renderer of the client for a portal view. The faces belong to the cube level of the client only:
	 * a renderer of another level (a vanilla dimension, or a cube level that is not the client's one) must keep
	 * Sodium's own state and leave the faces alone, or its reload closes the uniform buffer of the cube level.
	 */
	private @Nullable SeamLayout cubism$cubeLayout() {
		if (this.level == null) {
			return null;
		}
		SeamLayout layout = SeamLayout.of(this.level);
		return layout != null && layout == SeamClient.layout ? layout : null;
	}

	@Inject(method = "initRenderer", at = @At("HEAD"), cancellable = true)
	private void cubism$initFaces(CallbackInfo ci) {
		if (this.cubism$cubeLayout() == null) {
			return;
		}
		if (!SeamFaces.owns(this) && SeamFaces.active()) {
			SeamFaces.destroyAllBut(null);
		}
		this.deleteRendererState();
		this.useTranslucencySorting = !PlatformRuntimeInformation.getInstance().isDevelopmentEnvironment()
			|| SodiumClientMod.options().debug.terrainSortingEnabled;
		SortBehavior sort = this.useTranslucencySorting ? SortBehavior.DYNAMIC_DEFER_NEARBY_ZERO_FRAMES : SortBehavior.OFF;
		this.renderDistance = this.client.options.getEffectiveRenderDistance();
		int face = SeamFaces.faceOfCamera(this.client.gameRenderer.mainCamera());
		SeamFaces.start(this.level, this.renderDistance, sort, face);
		SeamFaces.setOwner(this);
		this.renderSectionManager = SeamFaces.manager(face);
		this.uniformBufferManager = SeamFaces.uniforms(face);
		ChunkTracker tracker = ChunkTrackerHolder.get(this.level);
		ChunkTracker.forEachChunk(tracker.getReadyChunks(), (x, z) -> SeamFaces.manager(SeamFaces.faceOfChunk(x)).onChunkAdded(x, z));
		ci.cancel();
	}

	@Inject(method = "deleteRendererState", at = @At("HEAD"))
	private void cubism$deleteFaces(CallbackInfo ci) {
		if (SeamFaces.owns(this)) {
			SeamFaces.destroyAllBut(this.renderSectionManager);
		}
	}

	@Inject(method = "processChunkEvents", at = @At("HEAD"), cancellable = true)
	private void cubism$routeChunkEvents(CallbackInfo ci) {
		if (!SeamFaces.active() || !SeamFaces.owns(this)) {
			return;
		}
		SeamFaces.forEachManager(RenderSectionManager::beforeSectionUpdates);
		ChunkTrackerHolder.get(this.level).forEachEvent(
			(x, z) -> SeamFaces.manager(SeamFaces.faceOfChunk(x)).onChunkAdded(x, z),
			(x, z) -> {
				RenderSectionManager manager = SeamFaces.existing(SeamFaces.faceOfChunk(x));
				if (manager != null) {
					manager.onChunkRemoved(x, z);
				}
			});
		ci.cancel();
	}

	@Inject(method = "setupTerrain", at = @At("HEAD"))
	private void cubism$swapPrimary(Camera camera, Viewport viewport, FogParameters fog, boolean occlusion, boolean immediately,
		Matrix4f cullMatrix, CallbackInfo ci) {
		if (this.cubism$cubeLayout() == null) {
			return;
		}
		if (!SeamFaces.owns(this)) {
			if (this.level != this.client.level) {
				return;
			}
			// The client moved to another cube level whose renderer is this one (Immersive Portals keeps a renderer
			// per dimension). Give the old renderer Sodium's own state back before the faces move to this one.
			if (SeamFaces.owner() instanceof SodiumWorldRenderer previous && previous != (Object) this) {
				previous.reload();
			}
			if (SeamFaces.active()) {
				SeamFaces.destroyAllBut(null);
			}
			if (this.renderSectionManager == null || this.uniformBufferManager == null) {
				this.reload();
				if (!SeamFaces.active() || !SeamFaces.owns(this)) {
					return;
				}
			} else {
				// Keep Sodium's section manager and its built meshes: the destination cube was already rendered as a
				// portal view from this camera. Sodium's reload would destroy them and remake the whole cube.
				RenderSectionManager manager = this.renderSectionManager;
				UniformBufferManager buffers = this.uniformBufferManager;
				int primaryFace = SeamFaces.faceOfCamera(camera);
				SortBehavior sort = this.useTranslucencySorting
					? SortBehavior.DYNAMIC_DEFER_NEARBY_ZERO_FRAMES : SortBehavior.OFF;
				SeamFaces.adopt(this.level, this.renderDistance, sort, primaryFace, manager, buffers);
				SeamFaces.setOwner(this);
				this.renderSectionManager = manager;
				this.uniformBufferManager = buffers;
				// The face regions other than the camera face belong to the folded managers of their face now.
				ChunkTracker tracker = ChunkTrackerHolder.get(this.level);
				ChunkTracker.forEachChunk(tracker.getReadyChunks(), (x, z) -> {
					int face = SeamFaces.faceOfChunk(x);
					if (face != primaryFace) {
						manager.onChunkRemoved(x, z);
						SeamFaces.manager(face).onChunkAdded(x, z);
					}
				});
			}
		}
		else if (!SeamFaces.active()) {
			this.reload();
			if (!SeamFaces.active() || !SeamFaces.owns(this)) {
				return;
			}
		}
		int face = SeamFaces.faceOfCamera(camera);
		if (face != SeamFaces.primary()) {
			SeamFaces.setPrimary(face);
			this.renderSectionManager = SeamFaces.manager(face);
			this.uniformBufferManager = SeamFaces.uniforms(face);
			SeamFaces.beginShadowScope();
			this.renderSectionManager.notifyChangedCamera();
			this.lastCameraPos = null;
		}
	}

	@Inject(method = "setupTerrain", at = @At("TAIL"))
	private void cubism$driveFaces(Camera camera, Viewport viewport, FogParameters fog, boolean occlusion, boolean immediately,
		Matrix4f cullMatrix, CallbackInfo ci) {
		if (SeamFaces.active() && SeamFaces.owns(this)) {
			SeamFaces.drive(camera, viewport, fog, occlusion, immediately, cullMatrix, immediately ? this.renderDistance : 1);
		}
	}

	@Inject(method = "prepareChunkRendering", at = @At("TAIL"))
	private void cubism$prepareFaces(ChunkRenderMatrices matrices, double x, double y, double z, CallbackInfo ci) {
		if (SeamFaces.active() && SeamFaces.owns(this)) {
			SeamFaces.prepareRendering(matrices, this.useTranslucencySorting);
		}
	}

	/** The other faces draw their water before the camera face, which is nearest, so that its water does not hide theirs. */
	@Inject(method = "drawChunkLayer", at = @At("HEAD"))
	private void cubism$drawFacesWater(RenderPass pass, ChunkSectionLayerGroup group, ChunkRenderMatrices matrices, double x, double y, double z,
		@Nullable OitStage stage, boolean waterMask, CallbackInfo ci) {
		if (SeamFaces.active() && SeamFaces.owns(this) && group == ChunkSectionLayerGroup.TRANSLUCENT) {
			SeamFaces.draw(pass, group, matrices, stage, waterMask, this.lastFogParameters, this.useTranslucencySorting);
		}
	}

	@Inject(method = "drawChunkLayer", at = @At("TAIL"))
	private void cubism$drawFaces(RenderPass pass, ChunkSectionLayerGroup group, ChunkRenderMatrices matrices, double x, double y, double z,
		@Nullable OitStage stage, boolean waterMask, CallbackInfo ci) {
		if (SeamFaces.active() && SeamFaces.owns(this) && group != ChunkSectionLayerGroup.TRANSLUCENT) {
			SeamFaces.draw(pass, group, matrices, stage, waterMask, this.lastFogParameters, this.useTranslucencySorting);
		}
	}

	@Inject(method = "endFrame", at = @At("TAIL"))
	private void cubism$endFaces(CallbackInfo ci) {
		if (SeamFaces.active() && SeamFaces.owns(this)) {
			SeamFaces.endFrame();
		}
	}

	@Inject(method = "scheduleTerrainUpdate", at = @At("TAIL"))
	private void cubism$dirtyFaces(CallbackInfo ci) {
		if (SeamFaces.active() && SeamFaces.owns(this)) {
			SeamFaces.forEachManager(RenderSectionManager::markGraphDirty);
		}
	}

	/**
	 * Sodium replaces the block change of vanilla with its own, which comes here and not through setSectionDirty. The
	 * sections across the seam are marked here too, or a block broken at the diagonal left the blocks of the next face
	 * without the sides that it uncovered, and the terrain behind them showed through.
	 */
	@Inject(method = "scheduleRebuildForChunk", at = @At("HEAD"), cancellable = true)
	private void cubism$routeRebuild(int x, int y, int z, boolean playerChanged, CallbackInfo ci) {
		if (!SeamFaces.owns(this)) {
			return;
		}
		SeamRenderer.markAcrossSeamDirty(x, y, z, playerChanged);
		if (SeamFaces.active()) {
			SeamFaces.manager(SeamFaces.faceOfChunk(x)).scheduleRebuild(x, y, z, playerChanged);
			ci.cancel();
		}
	}

	@Inject(method = "isSectionReady", at = @At("HEAD"), cancellable = true)
	private void cubism$routeReady(int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
		if (SeamFaces.active() && SeamFaces.owns(this)) {
			RenderSectionManager manager = SeamFaces.existing(SeamFaces.faceOfChunk(x));
			cir.setReturnValue(manager != null && manager.isSectionBuilt(x, y, z));
		}
	}

	@Inject(method = "extractBlockEntities", at = @At("HEAD"))
	private void cubism$clearBlockEntityMotions(Camera camera, float tickDelta, it.unimi.dsi.fastutil.longs.Long2ObjectMap<?> progression,
		net.minecraft.client.renderer.state.level.LevelRenderState state, CallbackInfo ci) {
		if (SeamFaces.owns(this)) {
			dev.cubism.client.render.SeamRenderer.clearBlockEntityMotions();
		}
	}

	@Inject(method = "extractBlockEntities", at = @At("TAIL"))
	private void cubism$extractFaceBlockEntities(Camera camera, float tickDelta, it.unimi.dsi.fastutil.longs.Long2ObjectMap<?> progression,
		net.minecraft.client.renderer.state.level.LevelRenderState state, CallbackInfo ci) {
		if (SeamFaces.active() && SeamFaces.owns(this)) {
			dev.cubism.client.render.SeamRenderer.extractPastCulling(() -> SeamFaces.extractBlockEntities(camera, tickDelta, state));
		}
	}
}

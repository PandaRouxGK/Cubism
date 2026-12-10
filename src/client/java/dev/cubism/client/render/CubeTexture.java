package dev.cubism.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.nio.file.Path;

/**
 * A texture that the client writes itself, in place of the removed {@code DynamicTexture}. The image stays on the CPU,
 * and {@link #upload} writes it to the GPU texture.
 *
 * <p>It is also a {@link TextureProvider}, so that a texture that a shader samples by name can be registered with the
 * texture manager. The provider hands out a copy of the image for a reload, and keeps this texture as its handle.
 */
public final class CubeTexture implements TextureProvider<TextureContents, TextureResources>, AutoCloseable {
	private final NativeImage image;
	private final TextureResources resources;

	public CubeTexture(String label, int width, int height) {
		this.image = new NativeImage(width, height, false);
		this.resources = TextureResources.from2dImage(() -> label, this.image);
	}

	public NativeImage pixels() {
		return this.image;
	}

	/** Writes the image to the GPU texture. Call it on the render thread. */
	public void upload() {
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.writeToTexture(this.resources.texture(), this.image.getPixelBytes(), 0, 0, 0, 0, this.image.getWidth(), this.image.getHeight());
	}

	public GpuTextureView view() {
		return this.resources.textureView();
	}

	public GpuSampler sampler() {
		return this.resources.sampler();
	}

	@Override
	public TextureContents prepareState(ResourceManager resources, Identifier id) {
		return this.cubism$copy();
	}

	@Override
	public TextureContents missingState() {
		return this.cubism$copy();
	}

	@Override
	public TextureResources createTexture(TextureContents contents, Identifier id) {
		return this.resources;
	}

	@Override
	public void dumpContents(Identifier id, Path path, TextureResources handle) {
	}

	@Override
	public void releaseTexture(TextureResources handle) {
	}

	@Override
	public void close() {
		this.resources.close();
		this.image.close();
	}

	/** A copy of the image, which the texture manager closes after a reload. */
	private TextureContents cubism$copy() {
		NativeImage copy = new NativeImage(this.image.getWidth(), this.image.getHeight(), false);
		copy.copyFrom(this.image);
		return new TextureContents(copy, new TextureMetadataSection(false, false, MipmapStrategy.AUTO, 0.0F));
	}
}

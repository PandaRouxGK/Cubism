package dev.cubism.client.mixin.sky;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Lightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The lightmap of the main camera, to tell it from the lightmaps other mods render for other dimensions. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
	@Accessor("lightmap")
	Lightmap cubism$getLightmap();
}

package dev.cubism.worldgen;

import dev.cubism.cube.SeamLayout;
import dev.cubism.mixin.worldgen.TrapezoidHeightAccessor;
import dev.cubism.mixin.worldgen.UniformHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Heights for the overworld cube. Vanilla data places ores, carvers and structures with anchors for a column from -64 to
 * 319. On the cube each anchor resolves straight to storage: one above the bottom counts from the top of the core, and
 * any other takes its vanilla Y through {@link SeamLayout#storageY}, which stretches the stone and the deepslate to the
 * layers of the cube.
 *
 * <p>Since 26.4 an anchor reads a {@link VerticalAnchor.Context} instead of a world generation context, and that record
 * holds no layout. The layout of the current sample comes from the generator that made the context, through
 * {@link #remember}, and the bounds of the context tell the dimensions apart.
 */
public final class VanillaHeights {
	public static final int MIN_Y = -64;
	public static final int TOP_Y = 319;
	public static final int SEA_LEVEL = 63;

	/** The layout of a generator, with the bounds of its contexts, so a context of another dimension gets no layout. */
	private record Remembered(@Nullable SeamLayout layout, int minY, int height, int seaLevel) {
	}

	private static final ThreadLocal<@Nullable Remembered> CURRENT = new ThreadLocal<>();
	private static final ThreadLocal<Boolean> SUPPRESSED = ThreadLocal.withInitial(() -> false);

	private VanillaHeights() {
	}

	/** Remembers the layout of the generator that made {@code context}, see {@dev.cubism.mixin.worldgen.VerticalAnchorContextMixin}. */
	public static void remember(ChunkGenerator generator, VerticalAnchor.Context context) {
		SeamLayout layout = SeamLayout.of(generator);
		// The Nether keeps its storage frame, which is the vanilla one.
		CURRENT.set(new Remembered(layout != null && !layout.nether ? layout : null, context.minY(), context.height(), context.seaLevel()));
	}

	/** The cube layout of a context, or null off the cube and for a context of another dimension. */
	public static @Nullable SeamLayout layout(VerticalAnchor.Context context) {
		if (SUPPRESSED.get()) {
			return null;
		}
		Remembered remembered = CURRENT.get();
		if (remembered == null || remembered.layout() == null) {
			return null;
		}
		if (remembered.minY() != context.minY() || remembered.height() != context.height() || remembered.seaLevel() != context.seaLevel()) {
			return null;
		}
		return remembered.layout();
	}

	public static int toStorage(VerticalAnchor.Context context, int vanillaY) {
		SeamLayout layout = layout(context);
		return layout == null ? vanillaY : layout.storageY(vanillaY);
	}

	/** The Y of an anchor on the cube, or null off the cube or for an anchor that a mod adds. */
	public static @Nullable Integer resolve(VerticalAnchor anchor, VerticalAnchor.Context context) {
		SeamLayout layout = layout(context);
		if (layout == null) {
			return null;
		}
		return switch (anchor.type()) {
			case ABSOLUTE -> layout.storageY(anchor.offset());
			case ABOVE_BOTTOM -> layout.surfaceY - layout.coreDepth + anchor.offset();
			case BELOW_TOP -> layout.storageY(TOP_Y - anchor.offset());
			case RELATIVE_TO_SEA_LEVEL -> layout.storageY(context.seaLevel() + anchor.offset());
		};
	}

	/** Runs {@code action} as off the cube, for an anchor that is a distance above the ground and not a vanilla Y. */
	public static <T> T withoutLayout(Supplier<T> action) {
		boolean suppressed = SUPPRESSED.get();
		SUPPRESSED.set(true);
		try {
			return action.get();
		} finally {
			SUPPRESSED.set(suppressed);
		}
	}

	/**
	 * Blocks of storage per block of vanilla over the range of a height provider: 1 off the cube and for providers that
	 * are not a range between two anchors.
	 */
	public static float stretch(HeightProvider provider, VerticalAnchor.Context context) {
		if (layout(context) == null) {
			return 1.0F;
		}
		VerticalAnchor min;
		VerticalAnchor max;
		if (provider instanceof UniformHeightAccessor uniform) {
			min = uniform.cubism$min();
			max = uniform.cubism$max();
		} else if (provider instanceof TrapezoidHeightAccessor trapezoid) {
			min = trapezoid.cubism$min();
			max = trapezoid.cubism$max();
		} else {
			return 1.0F;
		}
		Integer vanillaMin = vanillaY(min);
		Integer vanillaMax = vanillaY(max);
		if (vanillaMin == null || vanillaMax == null || vanillaMax <= vanillaMin) {
			return 1.0F;
		}
		int span = max.resolveY(context) - min.resolveY(context);
		return span <= 0 ? 1.0F : (float) span / (vanillaMax - vanillaMin);
	}

	/** The Y of an anchor in the vanilla overworld, or null for an anchor that a mod adds. */
	private static @Nullable Integer vanillaY(VerticalAnchor anchor) {
		return switch (anchor.type()) {
			case ABSOLUTE -> anchor.offset();
			case ABOVE_BOTTOM -> MIN_Y + anchor.offset();
			case BELOW_TOP -> TOP_Y - anchor.offset();
			case RELATIVE_TO_SEA_LEVEL -> SEA_LEVEL + anchor.offset();
		};
	}
}

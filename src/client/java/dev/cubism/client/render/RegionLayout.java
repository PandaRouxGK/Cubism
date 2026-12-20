package dev.cubism.client.render;

import dev.cubism.cube.SeamLayout;

/** Implemented by the region of a section compile, which holds the layout of its own level. */
public interface RegionLayout {
	/** The cube layout of the level of this region, or null when the level has no cube. */
	SeamLayout cubism$layout();
}

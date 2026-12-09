package com.carsharing.media.domain.model;

import com.carsharing.media.domain.enums.VariantName;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Which variants every image gets and how large they are (the longest edge in pixels; the aspect ratio is kept and
 * images are never enlarged). Changing a size means a new {@link #version}: ready images made with an older version
 * can then be reprocessed from their master, and the new variants get new keys, so caches never serve a stale size.
 *
 * @param version       stored on each image as the version it was processed with
 * @param masterMaxEdge the cleaned full-size copy every variant is made from is at most this large
 * @param maxEdges      longest edge of each variant
 * @param quality       WebP quality, 0..1
 */
public record VariantSpec(int version, int masterMaxEdge, Map<VariantName, Integer> maxEdges, float quality) {

    /**
     * Thumbnail for lists and grids, small for cards and phones, medium for detail pages, large for full screen.
     */
    public static final VariantSpec CURRENT = new VariantSpec(1, 3200, sizes(320, 640, 1280, 1920), 0.82f);

    public VariantSpec {
        maxEdges = Collections.unmodifiableMap(new EnumMap<>(maxEdges));
    }

    private static Map<VariantName, Integer> sizes(int thumbnail, int small, int medium, int large) {
        Map<VariantName, Integer> sizes = new EnumMap<>(VariantName.class);
        sizes.put(VariantName.THUMBNAIL, thumbnail);
        sizes.put(VariantName.SMALL, small);
        sizes.put(VariantName.MEDIUM, medium);
        sizes.put(VariantName.LARGE, large);
        return sizes;
    }
}

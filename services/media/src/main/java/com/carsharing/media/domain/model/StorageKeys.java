package com.carsharing.media.domain.model;

import com.carsharing.media.domain.enums.ImageAccess;
import com.carsharing.media.domain.enums.VariantName;
import java.util.Locale;

/**
 * Deterministic object keys: derived from the image id, its access and the variant specification, never from the
 * file name the user chose. Running the processing twice writes the same keys again (idempotent), and a key never
 * reveals anything about the uploader.
 * <ul>
 *   <li>{@code uploads/<id>}: the file exactly as uploaded, possibly with EXIF/GPS metadata. Never public; read only by
 *       processing and expired by a bucket lifecycle rule after a day.</li>
 *   <li>{@code masters/<id>.webp}: the cleaned full-size copy (no metadata), source for reprocessing. Never public.</li>
 *   <li>{@code public/<id>/v<spec>/<variant>.webp}: variants of public images. Only this prefix is served by the CDN,
 *       so their URLs are permanent and can be cached forever (a new specification means new keys).</li>
 *   <li>{@code private/<id>/v<spec>/<variant>.webp}: variants of private images. Only through presigned URLs.</li>
 * </ul>
 */
public final class StorageKeys {

    public static final String UPLOADS_PREFIX = "uploads/";
    public static final String MASTERS_PREFIX = "masters/";
    public static final String PUBLIC_PREFIX = "public/";
    public static final String PRIVATE_PREFIX = "private/";

    private StorageKeys() {
    }

    public static String upload(ImageId id) {
        return UPLOADS_PREFIX + id;
    }

    public static String master(ImageId id) {
        return MASTERS_PREFIX + id + ".webp";
    }

    public static String variant(ImageId id, ImageAccess access, int specVersion, VariantName name) {
        String prefix = access == ImageAccess.PUBLIC ? PUBLIC_PREFIX : PRIVATE_PREFIX;
        return prefix + id + "/v" + specVersion + "/" + name.label() + ".webp";
    }

    public static boolean isPublic(String key) {
        return key.toLowerCase(Locale.ROOT).startsWith(PUBLIC_PREFIX);
    }
}

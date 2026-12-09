package com.carsharing.media.application.port;

import com.carsharing.media.domain.model.VariantSpec;

/**
 * Turns an uploaded file into a cleaned master and its variants. Implemented in {@code infrastructure.processing}.
 * <ul>
 *   <li>Detects the format from the file's content (magic bytes), never from its name or declared type.</li>
 *   <li>Reads the size from the header and refuses images above {@code maxPixels} before decoding them.</li>
 *   <li>Applies the EXIF orientation, then drops all metadata (EXIF, GPS, camera, XMP) by re-encoding the pixels.</li>
 *   <li>Makes every variant of the specification, but never enlarges: a variant is at most as large as the image.</li>
 * </ul>
 *
 * @throws UnsupportedImageException when the file is not an acceptable image
 */
public interface IImageProcessor {

    ProcessedImage process(byte[] source, VariantSpec spec, long maxPixels);
}

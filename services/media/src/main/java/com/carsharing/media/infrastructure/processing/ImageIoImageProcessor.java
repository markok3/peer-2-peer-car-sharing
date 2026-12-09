package com.carsharing.media.infrastructure.processing;

import com.carsharing.media.application.config.MediaProperties;
import com.carsharing.media.application.port.IImageProcessor;
import com.carsharing.media.application.port.ProcessedImage;
import com.carsharing.media.application.port.ProcessedImage.Rendition;
import com.carsharing.media.application.port.UnsupportedImageException;
import com.carsharing.media.domain.enums.ImageFormat;
import com.carsharing.media.domain.enums.VariantName;
import com.carsharing.media.domain.model.VariantSpec;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Component;

/**
 * {@link IImageProcessor} with Java ImageIO: TwelveMonkeys reads JPEGs (also CMYK and slightly broken ones),
 * libwebp (webp-imageio) reads and writes WebP, Thumbnailator resizes with good quality and applies the EXIF
 * orientation of JPEG photos.
 * <p>
 * Metadata never survives: only pixels are re-encoded, so EXIF (camera, GPS position, time), XMP and ICC comments
 * of the upload are gone from every stored file.
 * <p>
 * Memory: a decoded image takes about 8 bytes per pixel while it is resized (the decoded pixels and an upright
 * copy), plus libwebp's native buffers outside the Java heap. Uploads are processed in parallel by the event
 * listeners, so a host adding a dozen phone photos at once would decode them all together and the service would
 * run out of memory (the container is killed, uploads fail until it is back). A budget of megapixels being decoded
 * at once ({@code app.media.processing-megapixels}) makes the others wait their turn instead.
 */
@Component
public class ImageIoImageProcessor implements IImageProcessor {

    private static final String WEBP = "image/webp";
    private static final long PIXELS_PER_PERMIT = 1_000_000L;

    /** One permit per started megapixel being decoded; fair, so a large image is not starved by small ones. */
    private final Semaphore megapixels;
    private final int budget;

    public ImageIoImageProcessor(MediaProperties properties) {
        this.budget = properties.processingMegapixels();
        this.megapixels = new Semaphore(budget, true);
    }

    static {
        ImageIO.scanForPlugins();
        ImageIO.setUseCache(false); // decode in memory, no temporary files
    }

    @Override
    public ProcessedImage process(byte[] source, VariantSpec spec, long maxPixels) {
        Inspection inspection = inspect(source, maxPixels);
        int permits = permitsFor(inspection.pixels());
        try {
            megapixels.acquire(permits);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to process an image", e);
        }
        try {
            BufferedImage upright = decodeUpright(source);
            BufferedImage master = fitWithin(upright, spec.masterMaxEdge());
            upright = null; // the full-size pixels can go before the variants are encoded
            Map<VariantName, Rendition> variants = new EnumMap<>(VariantName.class);
            spec.maxEdges().forEach((name, maxEdge) -> variants.put(name, encode(fitWithin(master, maxEdge),
                    spec.quality())));
            // The master keeps more detail: it is the source of any later reprocessing.
            Rendition masterRendition = encode(master, Math.max(spec.quality(), 0.9f));
            return new ProcessedImage(inspection.format(), masterRendition, variants);
        } finally {
            megapixels.release(permits);
        }
    }

    /** At least one permit, at most the whole budget (an image larger than the budget is decoded alone). */
    private int permitsFor(long pixels) {
        long started = (pixels + PIXELS_PER_PERMIT - 1) / PIXELS_PER_PERMIT;
        return (int) Math.clamp(started, 1, budget);
    }

    private record Inspection(ImageFormat format, long pixels) {
    }

    /**
     * Finds the format from the content (the readers match magic bytes) and reads width and height from the header
     * only, so an oversized image is refused before its pixels are decoded.
     */
    private static Inspection inspect(byte[] source, long maxPixels) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new UnsupportedImageException("The file is not an image");
            }
            ImageReader reader = readers.next();
            try {
                String formatName = reader.getFormatName();
                ImageFormat format = formatOf(formatName).orElseThrow(() ->
                        new UnsupportedImageException("Unsupported image format " + formatName
                                + "; upload JPEG, PNG or WebP"));
                reader.setInput(input, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > maxPixels) {
                    throw new UnsupportedImageException("The image has %d megapixels, at most %d are allowed"
                            .formatted(pixels / 1_000_000, maxPixels / 1_000_000));
                }
                return new Inspection(format, pixels);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new UnsupportedImageException("The image cannot be read", e);
        }
    }

    private static Optional<ImageFormat> formatOf(String readerFormat) {
        return switch (readerFormat.toLowerCase(Locale.ROOT)) {
            case "jpeg", "jpg" -> Optional.of(ImageFormat.JPEG);
            case "png" -> Optional.of(ImageFormat.PNG);
            case "webp" -> Optional.of(ImageFormat.WEBP);
            default -> Optional.empty();
        };
    }

    /** Decodes the whole image and turns it upright according to its EXIF orientation. */
    private static BufferedImage decodeUpright(byte[] source) {
        try {
            return Thumbnails.of(new ByteArrayInputStream(source))
                    .scale(1.0)
                    .useExifOrientation(true)
                    .asBufferedImage();
        } catch (IOException | RuntimeException e) {
            throw new UnsupportedImageException("The image cannot be decoded", e);
        }
    }

    /** Scales down so the longest edge is at most {@code maxEdge}; never scales up. */
    private static BufferedImage fitWithin(BufferedImage image, int maxEdge) {
        int longest = Math.max(image.getWidth(), image.getHeight());
        if (longest <= maxEdge) {
            return image;
        }
        try {
            return Thumbnails.of(image).size(maxEdge, maxEdge).keepAspectRatio(true).asBufferedImage();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Rendition encode(BufferedImage image, float quality) {
        BufferedImage pixels = asRgbOrArgb(image);
        ImageWriter writer = ImageIO.getImageWritersByMIMEType(WEBP).next();
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            Arrays.stream(param.getCompressionTypes())
                    .filter(type -> type.toLowerCase(Locale.ROOT).contains("lossy"))
                    .findFirst()
                    .ifPresent(param::setCompressionType);
            param.setCompressionQuality(quality);
            writer.setOutput(output);
            writer.write(null, new IIOImage(pixels, null, null), param);
            output.flush();
            return new Rendition(bytes.toByteArray(), pixels.getWidth(), pixels.getHeight());
        } catch (IOException e) {
            throw new UncheckedIOException("WebP encoding failed", e);
        } finally {
            writer.dispose();
        }
    }

    /** The WebP encoder takes plain RGB or ARGB pixels; transparency (PNG, WebP) is kept. */
    private static BufferedImage asRgbOrArgb(BufferedImage image) {
        boolean alpha = image.getColorModel().hasAlpha();
        int type = alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        if (image.getType() == type) {
            return image;
        }
        BufferedImage converted = new BufferedImage(image.getWidth(), image.getHeight(), type);
        Graphics2D graphics = converted.createGraphics();
        try {
            graphics.drawImage(image, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return converted;
    }
}

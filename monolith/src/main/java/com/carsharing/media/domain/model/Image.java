package com.carsharing.media.domain.model;

import com.carsharing.media.domain.enums.ImageAccess;
import com.carsharing.media.domain.enums.ImageFormat;
import com.carsharing.media.domain.enums.ImageStatus;
import com.carsharing.media.domain.event.ImageReprocessingRequested;
import com.carsharing.media.domain.event.ImageUploaded;
import com.carsharing.media.events.ImageProcessed;
import com.carsharing.media.events.ImageRejected;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.type.SqlTypes;

/**
 * Aggregate root: one uploaded image and its variants.
 * <p>
 * Rules: only JPEG, PNG and WebP files up to {@link #MAX_UPLOAD_BYTES}; images up to {@link #MAX_PIXELS} pixels;
 * only the uploader completes an upload; a private image is seen only by its uploader and staff; only a ready image
 * has variants to show.
 * <p>
 * Also the persisted model (table {@code media.images}): where the files are, which variants exist and how far the
 * image got. The image files themselves live in object storage, never in the database.
 */
@Entity
@Table(name = "images", schema = "media")
@Audited
@AuditTable(value = "images_aud", schema = "media")
@SQLDelete(sql = "UPDATE media.images SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Image extends BaseAggregateRoot {

    /** Phone photos are 3-12 MB; anything above 20 MB is refused before it is uploaded. */
    public static final long MAX_UPLOAD_BYTES = 20L * 1024 * 1024;

    /** Guard against "decompression bombs": a small file that decodes into a huge bitmap. 50 MP covers any phone. */
    public static final long MAX_PIXELS = 50_000_000L;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ImageId id;

    @Embedded
    private Uploader uploader;

    @Enumerated(EnumType.STRING)
    private ImageAccess access;

    @Enumerated(EnumType.STRING)
    private ImageStatus status;

    /** What the client said it would upload; checked against what really arrived. */
    @Enumerated(EnumType.STRING)
    @Column(name = "declared_format")
    private ImageFormat declaredFormat;

    @Column(name = "declared_size_bytes")
    private long declaredSizeBytes;

    @Column(name = "upload_key")
    private String uploadKey;

    /** The format found by reading the file's content (not its name or declared type). Set by processing. */
    @Enumerated(EnumType.STRING)
    @Column(name = "detected_format")
    private ImageFormat detectedFormat;

    /** Size of the cleaned master copy (null until processed). */
    @Embedded
    private ImageDimensions dimensions;

    @Column(name = "master_key")
    private String masterKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variants", columnDefinition = "jsonb")
    private List<ImageVariant> variants;

    /** The {@link VariantSpec} version the variants were made with; 0 until processed. */
    @Column(name = "spec_version")
    private int specVersion;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    private Image(ImageId id, Uploader uploader, ImageAccess access, ImageFormat declaredFormat,
                  long declaredSizeBytes) {
        this.id = Guard.notNull(id, "id");
        this.uploader = Guard.notNull(uploader, "uploader");
        this.access = Guard.notNull(access, "access");
        this.declaredFormat = Guard.notNull(declaredFormat, "declaredFormat");
        this.declaredSizeBytes = declaredSizeBytes;
        this.uploadKey = StorageKeys.upload(id);
        this.status = ImageStatus.AWAITING_UPLOAD;
        this.variants = List.of();
        this.specVersion = 0;
    }

    /**
     * An account wants to upload one file. Refused here, before any byte is sent, when the declared type or size is
     * not acceptable.
     */
    public static Image requestUpload(Uploader uploader, ImageAccess access, String contentType, long sizeBytes) {
        Guard.notBlank(contentType, "contentType");
        ImageFormat format = ImageFormat.fromMediaType(contentType).orElseThrow(() ->
                new BusinessRuleViolationException("Only JPEG, PNG and WebP images can be uploaded, not " + contentType));
        Guard.isTrue(sizeBytes > 0, "sizeBytes must be above zero");
        Guard.isTrue(sizeBytes <= MAX_UPLOAD_BYTES,
                "An image can be at most %d MB".formatted(MAX_UPLOAD_BYTES / (1024 * 1024)));
        return new Image(ImageId.newId(), uploader, access, format, sizeBytes);
    }

    /**
     * Completing an upload is reserved to the account that asked for it.
     */
    public void ensureOwnedBy(Uploader actor) {
        if (!uploader.equals(actor)) {
            throw new ForbiddenOperationException("Only the uploader can complete upload of image %s".formatted(id));
        }
    }

    /**
     * A public image is seen by anyone; a private one only by its uploader and staff.
     */
    public void ensureViewableBy(Optional<Uploader> viewer) {
        if (!isViewableBy(viewer)) {
            throw new ForbiddenOperationException("Image %s is private".formatted(id));
        }
    }

    public boolean isViewableBy(Optional<Uploader> viewer) {
        return access == ImageAccess.PUBLIC || viewer.map(v -> v.equals(uploader) || v.isStaff()).orElse(false);
    }

    /**
     * The client says the file is in storage. {@code storedSizeBytes} is what storage really holds (empty when
     * nothing was uploaded). Idempotent: completing an upload that already went further changes nothing.
     * A file that is larger than allowed or than declared is rejected straight away.
     */
    public void completeUpload(OptionalLong storedSizeBytes) {
        if (status != ImageStatus.AWAITING_UPLOAD) {
            return;
        }
        if (storedSizeBytes.isEmpty()) {
            throw new BusinessRuleViolationException("Upload the file of image %s before completing it".formatted(id));
        }
        long size = storedSizeBytes.getAsLong();
        if (size > MAX_UPLOAD_BYTES || size != declaredSizeBytes) {
            reject("The uploaded file has %d bytes, %d were declared".formatted(size, declaredSizeBytes));
            return;
        }
        this.status = ImageStatus.UPLOADED;
        registerEvent(ImageUploaded.of(id.value()));
    }

    /**
     * Whether processing still has work to do with this specification: a fresh upload, or a ready image made with
     * an older specification. Makes the processing idempotent.
     */
    public boolean needsProcessing(VariantSpec spec) {
        return status == ImageStatus.UPLOADED || (status == ImageStatus.READY && specVersion < spec.version());
    }

    /**
     * Where processing reads from: the raw upload the first time, the cleaned master afterwards.
     */
    public String processingSourceKey() {
        if (status == ImageStatus.UPLOADED) {
            return uploadKey;
        }
        if (status == ImageStatus.READY) {
            return masterKey;
        }
        throw new BusinessRuleViolationException("Image %s cannot be processed while %s".formatted(id, status));
    }

    /**
     * Processing read the file and wrote the master and the variants. The format was found by reading the
     * content, and the image is not larger than {@link #MAX_PIXELS}; otherwise it is {@link #reject rejected}.
     * Publishes {@link ImageProcessed} every time, with permanent URLs when the image is public.
     */
    public void markProcessed(ImageFormat format, ImageDimensions master, List<ImageVariant> newVariants,
                              VariantSpec spec, PublicImageUrls publicUrls) {
        if (!needsProcessing(spec)) {
            return;
        }
        Guard.notNull(format, "format");
        Guard.notNull(master, "dimensions");
        Guard.isTrue(!newVariants.isEmpty(), "an image has at least one variant");
        boolean firstTime = status == ImageStatus.UPLOADED;
        if (firstTime) {
            this.detectedFormat = format;
        }
        this.dimensions = master;
        this.masterKey = StorageKeys.master(id);
        this.variants = List.copyOf(newVariants);
        this.specVersion = spec.version();
        this.status = ImageStatus.READY;
        registerEvent(ImageProcessed.of(id.value(), uploader.kind().name(), uploader.accountId(), access.name(),
                specVersion, master.width(), master.height(), publishedVariants(publicUrls)));
    }

    private List<ImageProcessed.Variant> publishedVariants(PublicImageUrls publicUrls) {
        return variants.stream()
                .map(variant -> new ImageProcessed.Variant(variant.name().label(),
                        isPublic() ? publicUrls.urlOf(variant.key()).toString() : null,
                        variant.width(), variant.height()))
                .toList();
    }

    /**
     * The file is not an acceptable image. Final: a rejected image is never processed again.
     */
    public void reject(String reason) {
        if (status == ImageStatus.REJECTED || status == ImageStatus.READY) {
            return;
        }
        this.rejectionReason = Guard.notBlank(reason, "reason");
        this.status = ImageStatus.REJECTED;
        registerEvent(ImageRejected.of(id.value(), uploader.kind().name(), uploader.accountId(), reason));
    }

    /**
     * Asks for new variants when the image was made with an older specification. Returns whether it was needed.
     */
    public boolean requestReprocessing(VariantSpec spec) {
        if (status != ImageStatus.READY || specVersion >= spec.version()) {
            return false;
        }
        registerEvent(ImageReprocessingRequested.of(id.value(), spec.version()));
        return true;
    }

    public boolean isPublic() {
        return access == ImageAccess.PUBLIC;
    }

    public boolean isReady() {
        return status == ImageStatus.READY;
    }

    public List<ImageVariant> getVariants() {
        return List.copyOf(Objects.requireNonNullElse(variants, List.of()));
    }
}

package com.carsharing.media.infrastructure.storage;

import com.carsharing.media.application.config.MediaProperties;
import com.carsharing.media.application.port.IObjectStorage;
import com.carsharing.media.application.port.PresignedUpload;
import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/**
 * {@link IObjectStorage} on Amazon S3 (AWS SDK v2). The bucket is private: objects are read through presigned URLs,
 * and public variants ({@code public/} prefix only) through the CDN in front of the bucket.
 */
@Component
@RequiredArgsConstructor
public class S3ObjectStorage implements IObjectStorage {

    /** Variants never change under their key (the key changes with the variant specification). */
    private static final String PUBLIC_FOREVER = "public, max-age=31536000, immutable";
    private static final String PRIVATE_FOREVER = "private, max-age=31536000, immutable";
    private static final String NO_CACHE = "no-cache";

    private final S3Client s3;
    private final S3Presigner presigner;
    private final MediaProperties properties;

    @Override
    public PresignedUpload presignUpload(String key, String contentType, long sizeBytes) {
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(contentType)
                .contentLength(sizeBytes)
                .build();
        PresignedPutObjectRequest presigned = presigner.presignPutObject(request -> request
                .signatureDuration(properties.uploadUrlTtl())
                .putObjectRequest(put));
        // The browser sets Host and Content-Length itself; the client must send the other signed headers as they are.
        Map<String, String> headers = presigned.signedHeaders().entrySet().stream()
                .filter(header -> !header.getKey().equalsIgnoreCase("host")
                        && !header.getKey().equalsIgnoreCase("content-length"))
                .collect(Collectors.toMap(Map.Entry::getKey, header -> String.join(",", header.getValue())));
        return new PresignedUpload(URI.create(presigned.url().toString()), presigned.httpRequest().method().name(),
                headers, presigned.expiration());
    }

    @Override
    public OptionalLong sizeOf(String key) {
        try {
            Long length = s3.headObject(HeadObjectRequest.builder().bucket(properties.bucket()).key(key).build())
                    .contentLength();
            return Objects.isNull(length) ? OptionalLong.empty() : OptionalLong.of(length);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return OptionalLong.empty();
            }
            throw e;
        }
    }

    @Override
    public byte[] read(String key) {
        return s3.getObjectAsBytes(GetObjectRequest.builder().bucket(properties.bucket()).key(key).build())
                .asByteArray();
    }

    @Override
    public void write(String key, byte[] content, String contentType, CachePolicy cachePolicy) {
        s3.putObject(PutObjectRequest.builder()
                        .bucket(properties.bucket())
                        .key(key)
                        .contentType(contentType)
                        .cacheControl(switch (cachePolicy) {
                            case PUBLIC_IMMUTABLE -> PUBLIC_FOREVER;
                            case PRIVATE_IMMUTABLE -> PRIVATE_FOREVER;
                            case NO_CACHE -> NO_CACHE;
                        })
                        .build(),
                RequestBody.fromBytes(content));
    }

    @Override
    public URI presignedDownloadUrl(String key) {
        return URI.create(presigner.presignGetObject(request -> request
                        .signatureDuration(properties.downloadUrlTtl())
                        .getObjectRequest(get -> get.bucket(properties.bucket()).key(key)))
                .url().toString());
    }
}

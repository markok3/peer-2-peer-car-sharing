package com.carsharing.media.application.config;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.media.*}, set through environment variables (see application.yml).
 *
 * @param bucket            the (private) bucket holding every image
 * @param region            AWS region of the bucket
 * @param endpoint          S3 endpoint the API calls; empty for Amazon S3, http://localhost:9090 for S3Mock
 * @param publicEndpoint    S3 endpoint put in presigned URLs, the address the browser can reach; defaults to
 *                          {@code endpoint}
 * @param pathStyleAccess   {@code true} for S3Mock and most S3-compatible stores (bucket in the path)
 * @param accessKeyId       static credentials, for local development only; empty means the AWS default credentials
 *                          chain (environment, profile, IAM role), which is what runs in AWS
 * @param secretAccessKey   see {@code accessKeyId}
 * @param uploadUrlTtl      how long an upload URL is valid
 * @param downloadUrlTtl    how long a presigned download URL is valid
 * @param publicBaseUrl     where public variants are served, followed by their key: in production the CloudFront
 *                          distribution in front of the bucket's {@code public/} prefix (e.g. https://images.example.com),
 *                          locally S3Mock's bucket URL (http://localhost:9090/carsharing-media). URLs built from it are
 *                          permanent and are stored by other modules, so change it only together with a redirect
 * @param processingMegapixels how many megapixels may be decoded at once (about 8 MB of heap each while resizing);
 *                          more uploads wait their turn. An image larger than the budget is processed alone
 */
@ConfigurationProperties("app.media")
public record MediaProperties(
        @DefaultValue("carsharing-media") String bucket,
        @DefaultValue("eu-central-1") String region,
        URI endpoint,
        URI publicEndpoint,
        @DefaultValue("false") boolean pathStyleAccess,
        String accessKeyId,
        String secretAccessKey,
        @DefaultValue("10m") Duration uploadUrlTtl,
        @DefaultValue("1h") Duration downloadUrlTtl,
        URI publicBaseUrl,
        @DefaultValue("50") int processingMegapixels
) {

    public MediaProperties {
        Objects.requireNonNull(publicBaseUrl, "app.media.public-base-url must be set");
        if (processingMegapixels < 1) {
            throw new IllegalArgumentException("app.media.processing-megapixels must be at least 1");
        }
    }
}

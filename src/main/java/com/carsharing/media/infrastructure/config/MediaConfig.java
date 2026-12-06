package com.carsharing.media.infrastructure.config;

import com.carsharing.media.application.config.MediaProperties;
import java.net.URI;
import java.util.Objects;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * The AWS SDK v2 clients for Media. The same code talks to Amazon S3 and, locally, to S3Mock: only
 * {@code app.media.*} differs (endpoint, path-style access, static credentials).
 */
@Configuration
@EnableConfigurationProperties(MediaProperties.class)
public class MediaConfig {

    @Bean(destroyMethod = "close")
    S3Client mediaS3Client(MediaProperties properties) {
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentials(properties))
                .serviceConfiguration(s3Configuration(properties))
                // Checksums only where S3 requires them: S3-compatible stores do not all support the newer ones.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        if (Objects.nonNull(properties.endpoint())) {
            builder.endpointOverride(properties.endpoint());
        }
        return builder.build();
    }

    /**
     * Signs URLs for the browser, so it uses the endpoint the browser can reach.
     */
    @Bean(destroyMethod = "close")
    S3Presigner mediaS3Presigner(MediaProperties properties) {
        S3Presigner.Builder builder = S3Presigner.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentials(properties))
                .serviceConfiguration(s3Configuration(properties));
        URI endpoint = Objects.requireNonNullElse(properties.publicEndpoint(), properties.endpoint());
        if (Objects.nonNull(endpoint)) {
            builder.endpointOverride(endpoint);
        }
        return builder.build();
    }

    private static S3Configuration s3Configuration(MediaProperties properties) {
        return S3Configuration.builder()
                .pathStyleAccessEnabled(properties.pathStyleAccess())
                .build();
    }

    /**
     * Static keys only when configured (local development). In AWS the default chain finds the IAM role, so no key
     * is ever stored in configuration.
     */
    private static AwsCredentialsProvider credentials(MediaProperties properties) {
        boolean staticKeys = Objects.nonNull(properties.accessKeyId()) && !properties.accessKeyId().isBlank();
        return staticKeys
                ? StaticCredentialsProvider.create(
                AwsBasicCredentials.create(properties.accessKeyId(), properties.secretAccessKey()))
                : DefaultCredentialsProvider.builder().build();
    }
}

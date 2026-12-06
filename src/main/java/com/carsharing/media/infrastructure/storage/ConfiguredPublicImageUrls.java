package com.carsharing.media.infrastructure.storage;

import com.carsharing.media.application.config.MediaProperties;
import com.carsharing.media.domain.model.PublicImageUrls;
import com.carsharing.media.domain.model.StorageKeys;
import com.carsharing.shared.domain.Guard;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Public base URL ({@code app.media.public-base-url}) + key. Only keys under {@code public/} have a public URL: the
 * CDN serves nothing else, so masters, raw uploads and private variants can never leak through it.
 */
@Component
@RequiredArgsConstructor
public class ConfiguredPublicImageUrls implements PublicImageUrls {

    private final MediaProperties properties;

    @Override
    public URI urlOf(String publicKey) {
        Guard.isTrue(StorageKeys.isPublic(publicKey), "only public variants have a public URL: " + publicKey);
        return URI.create(properties.publicBaseUrl().toString().replaceAll("/+$", "") + "/" + publicKey);
    }
}

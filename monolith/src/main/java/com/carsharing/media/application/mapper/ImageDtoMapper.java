package com.carsharing.media.application.mapper;

import com.carsharing.media.application.dto.ImageResponse;
import com.carsharing.media.application.dto.ImageVariantResponse;
import com.carsharing.media.application.dto.UploadTicketResponse;
import com.carsharing.media.application.port.PresignedUpload;
import com.carsharing.media.domain.enums.UploaderKind;
import com.carsharing.media.domain.model.Image;
import com.carsharing.media.domain.model.ImageId;
import com.carsharing.media.domain.model.ImageVariant;
import com.carsharing.media.domain.model.Uploader;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.enums.AccountKind;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface ImageDtoMapper {

    @Mapping(target = "accountId", source = "id")
    Uploader toUploader(AuthenticatedUser user);

    UploaderKind toUploaderKind(AccountKind kind);

    @Mapping(target = "uploadUrl", source = "upload.url")
    @Mapping(target = "method", source = "upload.method")
    @Mapping(target = "headers", source = "upload.headers")
    @Mapping(target = "expiresAt", source = "upload.expiresAt")
    UploadTicketResponse toTicket(ImageId imageId, PresignedUpload upload);

    /**
     * {@code variants} are the image's variants with their URLs, made by the service (URLs come from storage).
     */
    @Mapping(target = "width", source = "image.dimensions.width")
    @Mapping(target = "height", source = "image.dimensions.height")
    @Mapping(target = "variants", source = "variants")
    ImageResponse toResponse(Image image, List<ImageVariantResponse> variants);

    @Mapping(target = "name", expression = "java(variant.name().label())")
    @Mapping(target = "url", source = "url")
    ImageVariantResponse toVariantResponse(ImageVariant variant, String url);

    default UUID toUuid(ImageId id) {
        return id.value();
    }

    default ImageId toImageId(UUID id) {
        return new ImageId(id);
    }

    default String toText(URI uri) {
        return uri.toString();
    }
}

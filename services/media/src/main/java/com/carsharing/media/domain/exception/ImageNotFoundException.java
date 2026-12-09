package com.carsharing.media.domain.exception;

import com.carsharing.media.domain.model.ImageId;
import com.carsharing.shared.domain.NotFoundException;

public class ImageNotFoundException extends NotFoundException {

    public ImageNotFoundException(ImageId id) {
        super("Image", id);
    }
}

package com.carsharing.media.application.port;

/**
 * The file is not an image Media accepts (unknown or unsupported format, corrupt, too many pixels). Permanent:
 * processing it again gives the same answer, so the image is rejected rather than retried.
 */
public class UnsupportedImageException extends RuntimeException {

    public UnsupportedImageException(String message) {
        super(message);
    }

    public UnsupportedImageException(String message, Throwable cause) {
        super(message, cause);
    }
}

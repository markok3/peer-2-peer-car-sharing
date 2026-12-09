package com.carsharing.media.domain.enums;

/**
 * Who may view an image. Chosen by the uploader when asking for the upload ticket.
 */
public enum ImageAccess {

    /** Anyone, also visitors who are not logged in (car photos, avatars). */
    PUBLIC,

    /** Only the uploader and staff (documents such as a driver's license). */
    PRIVATE
}

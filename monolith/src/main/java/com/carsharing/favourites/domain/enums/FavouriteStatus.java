package com.carsharing.favourites.domain.enums;

/**
 * A favourite is never deleted: removing it keeps the row as {@code REMOVED}, saving the car again brings it back.
 */
public enum FavouriteStatus {
    SAVED,
    REMOVED
}

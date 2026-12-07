package com.carsharing.favourites.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A car the renter saved, as its card on the Favourites page shows it.
 *
 * @param thumbnailUrl {@code null} while the cover photo is processing
 * @param carStatus    {@code LISTED} (can be booked), {@code PAUSED} (not available right now) or {@code DELISTED}
 *                     (no longer listed)
 */
public record FavouriteResponse(
        UUID listingId,
        String carName,
        String thumbnailUrl,
        String city,
        BigDecimal dailyPriceAmount,
        String dailyPriceCurrency,
        String carStatus,
        Instant savedAt
) {
}

package com.carsharing.listing;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Published language of {@link ListedCars}: plain values only, no domain types.
 *
 * @param thumbnailUrl the cover photo's thumbnail; {@code null} while it is processing
 * @param status       the listing's status: {@code ACTIVE}, {@code PAUSED} or {@code DELISTED}; from
 *                     {@link ListedCars#carOnRecord} also {@code IN_PROGRESS}, {@code SUBMITTED} or {@code REMOVED}
 * @param hostId       the host who lists it (support v6)
 * @param dailyPriceAmount {@code null} from {@link ListedCars#carOnRecord} while the host hasn't set a price
 */
public record ListedCarSnapshot(UUID listingId, String carName, String thumbnailUrl, String city,
                                BigDecimal dailyPriceAmount, String dailyPriceCurrency, String status,
                                UUID hostId) {
}

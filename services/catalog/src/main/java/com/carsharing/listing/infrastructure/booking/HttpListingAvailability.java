package com.carsharing.listing.infrastructure.booking;

import com.carsharing.listing.ListingAvailability;
import com.carsharing.shared.domain.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Listing's port {@link ListingAvailability} answered by Booking over HTTP (migration step 9, D2): one batched
 * question per search with dates, a query, one hop. In the monolith Booking implements the port in-process; here
 * only this class knows Booking is elsewhere.
 * <p>
 * The search is the hot path, so there is no retry: a 300 ms read timeout and the {@code booking} circuit breaker
 * ({@code resilience4j.circuitbreaker.instances.booking}, state at {@code /actuator/circuitbreakers}). When Booking does
 * not answer in time or the breaker is open, this throws {@link ServiceUnavailableException}; the search then shows
 * its hits without the date filter ({@code datesChecked: false}). Booking still checks the dates when a booking is
 * placed, so nothing taken can be booked.
 */
@Slf4j
@Component("listingHttpListingAvailability")
public class HttpListingAvailability implements ListingAvailability {

    private static final String BOOKING = "booking";

    private final CarAvailabilityClient client;
    private final CircuitBreaker breaker;

    public HttpListingAvailability(CarAvailabilityClient client, CircuitBreakerRegistry breakers) {
        this.client = client;
        this.breaker = breakers.circuitBreaker(BOOKING, BOOKING);
    }

    @Override
    public Set<UUID> unavailableListingIds(Collection<UUID> listingIds, LocalDate startDate, LocalDate endDate) {
        try {
            return breaker.executeSupplier(() -> client.unavailable(
                    new CarAvailabilityClient.Question(listingIds, startDate, endDate)).unavailableListingIds());
        } catch (RestClientException | CallNotPermittedException e) {
            log.warn("Booking did not answer which of {} cars are free (circuit breaker {}): {}", listingIds.size(),
                    breaker.getState(), e.toString());
            throw new ServiceUnavailableException("Availability can't be checked right now.", e);
        }
    }
}

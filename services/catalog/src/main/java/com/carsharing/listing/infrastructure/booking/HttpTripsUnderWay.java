package com.carsharing.listing.infrastructure.booking;

import com.carsharing.listing.TripsUnderWay;
import com.carsharing.shared.domain.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Listing's port {@link TripsUnderWay} answered by Booking over HTTP (car removal v1). A write path (a host delists, our
 * team removes a car), so unlike the search it may wait a little: its own {@code booking-trips} client group (500 ms),
 * one more try ({@code resilience4j.retry.instances.booking-trips}) and its own circuit breaker. When Booking does not
 * answer, the delisting or removal fails with 503: a car is never taken off while we can't tell whether it's on a trip.
 */
@Slf4j
@Component("listingHttpTripsUnderWay")
public class HttpTripsUnderWay implements TripsUnderWay {

    private static final String BOOKING_TRIPS = "booking-trips";

    private final TripsUnderWayClient client;
    private final CircuitBreaker breaker;
    private final Retry retry;

    public HttpTripsUnderWay(TripsUnderWayClient client, CircuitBreakerRegistry breakers, RetryRegistry retries) {
        this.client = client;
        this.breaker = breakers.circuitBreaker(BOOKING_TRIPS, BOOKING_TRIPS);
        this.retry = retries.retry(BOOKING_TRIPS, BOOKING_TRIPS);
    }

    @Override
    public boolean carIsOnTrip(UUID listingId) {
        try {
            return Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(breaker,
                    () -> client.carTrip(listingId).tripUnderWay())).get();
        } catch (RestClientException | CallNotPermittedException e) {
            log.warn("Booking did not answer whether car {} is on a trip (circuit breaker {}): {}", listingId,
                    breaker.getState(), e.toString());
            throw new ServiceUnavailableException(
                    "We can't check this car's trips right now. Try again in a minute.", e);
        }
    }
}

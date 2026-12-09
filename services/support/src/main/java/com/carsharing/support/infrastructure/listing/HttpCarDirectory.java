package com.carsharing.support.infrastructure.listing;

import com.carsharing.shared.domain.ServiceUnavailableException;
import com.carsharing.support.application.port.ICarDirectory;
import com.carsharing.support.domain.model.ListedCar;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

/**
 * Anticorruption layer: asks Listing's open host service over HTTP ({@link ListedCarsClient}, migration step 7) and
 * translates its answer into Support's own {@link ListedCar}. A synchronous query, one hop, read-only.
 * <p>
 * Resilience4j's {@code listing} retry (one more try) wraps its {@code listing} circuit breaker
 * ({@code resilience4j.*.instances.listing} in {@code application.yml}; state at {@code /actuator/circuitbreakers}).
 * A 404 is an answer (no such listing), not a failure. When Listing does not answer, or the breaker is open, opening
 * a case about a car fails with 503: Support cannot check that the car exists or is the host's own, so it does not
 * guess. Cases already open keep the car as it was when they were opened ({@code CaseListing}) and never ask Listing,
 * so they still open while Listing is down.
 */
@Slf4j
@Component("supportHttpCarDirectory")
public class HttpCarDirectory implements ICarDirectory {

    private static final String LISTING = "listing";

    private final ListedCarsClient client;
    private final CircuitBreaker breaker;
    private final Retry retry;

    public HttpCarDirectory(ListedCarsClient client, CircuitBreakerRegistry breakers, RetryRegistry retries) {
        this.client = client;
        this.breaker = breakers.circuitBreaker(LISTING, LISTING);
        this.retry = retries.retry(LISTING, LISTING);
    }

    @Override
    public Optional<ListedCar> carOf(UUID listingId) {
        Supplier<Optional<ListedCar>> ask = () -> {
            try {
                return Optional.of(toCar(client.carOnRecord(listingId)));
            } catch (HttpClientErrorException.NotFound notFound) {
                return Optional.empty();
            }
        };
        try {
            return Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(breaker, ask)).get();
        } catch (RestClientException | io.github.resilience4j.circuitbreaker.CallNotPermittedException e) {
            log.warn("Listing did not answer about listing {} (circuit breaker {}): {}", listingId, breaker.getState(),
                    e.toString());
            throw new ServiceUnavailableException("Car details are unavailable right now. Try again in a minute.", e);
        }
    }

    private static ListedCar toCar(ListedCarsClient.ListedCarResource car) {
        return new ListedCar(car.listingId(), car.carName(), car.hostId(), car.status());
    }
}

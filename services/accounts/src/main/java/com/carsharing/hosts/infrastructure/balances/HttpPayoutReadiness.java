package com.carsharing.hosts.infrastructure.balances;

import com.carsharing.hosts.PayoutReadiness;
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
 * Hosts' port {@link PayoutReadiness} answered by Balances over HTTP (migration step 10, D3). In the monolith Balances
 * implements it in-process; here only this class knows Balances is elsewhere. Hosts asks only while a host is
 * onboarding (activation and the onboarding page), never for an active host.
 * <p>
 * Fails closed: when Balances does not answer (a timeout, a 5xx, the {@code balances} circuit breaker open, after one
 * more try) this throws {@link ServiceUnavailableException}, so activating answers 503 "try again" and never assumes
 * the payout account is ready.
 */
@Slf4j
@Component("hostsHttpPayoutReadiness")
public class HttpPayoutReadiness implements PayoutReadiness {

    private static final String BALANCES = "balances";

    private final PayoutReadinessClient client;
    private final CircuitBreaker breaker;
    private final Retry retry;

    public HttpPayoutReadiness(PayoutReadinessClient client, CircuitBreakerRegistry breakers, RetryRegistry retries) {
        this.client = client;
        this.breaker = breakers.circuitBreaker(BALANCES, BALANCES);
        this.retry = retries.retry(BALANCES, BALANCES);
    }

    @Override
    public boolean isReady(UUID hostId) {
        try {
            return Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(breaker,
                    () -> client.readiness(hostId).ready())).get();
        } catch (RestClientException | CallNotPermittedException e) {
            log.warn("Balances did not answer whether host {} can be paid (circuit breaker {}): {}", hostId,
                    breaker.getState(), e.toString());
            throw new ServiceUnavailableException(
                    "We can't check your payout account right now. Please try again in a minute.", e);
        }
    }
}

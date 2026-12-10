package com.carsharing.vehiclecatalog.infrastructure.vpic;

import com.carsharing.vehiclecatalog.application.port.IVehicleDataSource;
import com.carsharing.vehiclecatalog.domain.model.DecodedVehicle;
import com.carsharing.vehiclecatalog.domain.model.Vin;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * NHTSA vPIC (https://vpic.nhtsa.dot.gov/api/), free and without a key: {@code GetModelsForMakeYear} and
 * {@code DecodeVinValues}. Answers are cached in memory ({@value #CACHE_HOURS} hours for models, VINs for the life
 * of the process: they never change); vPIC throttles clients that send too many requests. When vPIC cannot be
 * reached the catalog answers from its curated data alone.
 */
@Slf4j
@Component
public class VpicVehicleDataSource implements IVehicleDataSource {

    private static final long CACHE_HOURS = 24;
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient vpic;
    private final Clock clock;
    private final Map<String, Cached<List<String>>> models = new ConcurrentHashMap<>();
    private final Map<String, Optional<DecodedVehicle>> vins = new ConcurrentHashMap<>();

    public VpicVehicleDataSource(@Value("${app.vehicle-catalog.vpic.base-url:https://vpic.nhtsa.dot.gov/api}")
                                 String baseUrl, Clock clock,
                                 RestClient.Builder restClients) {
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(3));
        timeouts.setReadTimeout(Duration.ofSeconds(8));
        this.vpic = restClients.baseUrl(baseUrl).requestFactory(timeouts).build();
        this.clock = clock;
    }

    @Override
    public List<String> modelsOf(String sourceMakeName, int modelYear) {
        String key = sourceMakeName.toLowerCase(Locale.ROOT) + "|" + modelYear;
        Cached<List<String>> cached = models.get(key);
        if (Objects.nonNull(cached) && cached.isFreshAt(clock.instant())) {
            return cached.value();
        }
        List<String> fresh = call(() -> results(vpic.get()
                        .uri("/vehicles/GetModelsForMakeYear/make/{make}/modelyear/{year}?format=json",
                                sourceMakeName, modelYear)
                        .retrieve()
                        .body(JSON_OBJECT)).stream()
                        .map(row -> text(row, "Model_Name"))
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList(),
                null);
        if (Objects.isNull(fresh)) {
            return Objects.nonNull(cached) ? cached.value() : List.of(); // vPIC down: stale is better than nothing
        }
        models.put(key, new Cached<>(fresh, clock.instant().plus(Duration.ofHours(CACHE_HOURS))));
        return fresh;
    }

    @Override
    public Optional<DecodedVehicle> decode(Vin vin) {
        Optional<DecodedVehicle> cached = vins.get(vin.value());
        if (Objects.nonNull(cached)) {
            return cached;
        }
        Optional<DecodedVehicle> decoded = call(() -> results(vpic.get()
                        .uri("/vehicles/DecodeVinValues/{vin}?format=json", vin.value())
                        .retrieve()
                        .body(JSON_OBJECT)).stream()
                        .findFirst()
                        .map(VpicVehicleDataSource::toVehicle),
                null);
        if (Objects.isNull(decoded)) {
            return Optional.empty(); // not cached: try again next time
        }
        vins.put(vin.value(), decoded);
        return decoded;
    }

    private static DecodedVehicle toVehicle(Map<String, Object> row) {
        return new DecodedVehicle(text(row, "Make"), text(row, "Model"), number(row, "ModelYear"),
                text(row, "BodyClass"), text(row, "FuelTypePrimary"), text(row, "TransmissionStyle"),
                number(row, "Doors"), number(row, "Seats"), "VPIC");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> results(Map<String, Object> body) {
        Object results = Objects.isNull(body) ? null : body.get("Results");
        return results instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }

    private static String text(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (Objects.isNull(value)) {
            return null;
        }
        String text = value.toString().strip();
        return text.isEmpty() || "Not Applicable".equalsIgnoreCase(text) ? null : text;
    }

    private static Integer number(Map<String, Object> row, String key) {
        String text = text(row, key);
        if (Objects.isNull(text)) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    private static <T> T call(Supplier<T> request, T whenUnavailable) {
        try {
            return request.get();
        } catch (RestClientException unavailable) {
            log.warn("NHTSA vPIC is unavailable: {}", unavailable.getMessage());
            return whenUnavailable;
        }
    }

    private record Cached<T>(T value, Instant expiresAt) {

        boolean isFreshAt(Instant now) {
            return now.isBefore(expiresAt);
        }
    }
}

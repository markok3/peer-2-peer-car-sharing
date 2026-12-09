package com.carsharing.vehiclecatalog.infrastructure.curated;

import com.carsharing.vehiclecatalog.application.port.ICuratedCatalog;
import com.carsharing.vehiclecatalog.domain.model.CatalogMake;
import com.carsharing.vehiclecatalog.domain.model.CatalogModel;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The curated catalog, read once at startup from {@code resources/vehiclecatalog/}: {@code makes.csv}
 * (name;vPIC name), {@code models.csv} (make;model;first model year;last model year or empty) and {@code wmi.csv}
 * (manufacturer code;make). Lines starting with {@code #} are comments. Edit the files to correct or extend the
 * catalog; production years are approximate (±1 year).
 */
@Component
public class CsvCuratedCatalog implements ICuratedCatalog {

    private final List<CatalogMake> makes;
    private final Map<String, List<CatalogModel>> modelsByMake;
    private final Map<String, String> makeByWmi;

    public CsvCuratedCatalog() {
        this.makes = rows("vehiclecatalog/makes.csv").stream()
                .map(cells -> new CatalogMake(cells[0], cells.length > 1 ? cells[1] : null))
                .toList();
        this.modelsByMake = rows("vehiclecatalog/models.csv").stream()
                .map(cells -> new CatalogModel(cells[0], cells[1], Integer.parseInt(cells[2]),
                        cells.length > 3 && !cells[3].isBlank() ? Integer.valueOf(cells[3]) : null))
                .collect(Collectors.groupingBy(model -> key(model.make())));
        this.makeByWmi = rows("vehiclecatalog/wmi.csv").stream()
                .collect(Collectors.toMap(cells -> cells[0].toUpperCase(Locale.ROOT), cells -> cells[1],
                        (first, second) -> first));
    }

    @Override
    public List<CatalogMake> makes() {
        return makes;
    }

    @Override
    public List<CatalogModel> modelsOf(String make) {
        return modelsByMake.getOrDefault(key(make), List.of());
    }

    @Override
    public Optional<String> makeOfWmi(String wmi) {
        return Optional.ofNullable(makeByWmi.get(wmi.toUpperCase(Locale.ROOT)));
    }

    private static String key(String make) {
        return make.strip().toLowerCase(Locale.ROOT);
    }

    private static List<String[]> rows(String path) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ClassPathResource(path).getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .map(line -> Arrays.stream(line.split(";", -1)).map(String::strip).toArray(String[]::new))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the vehicle catalog file " + path, e);
        }
    }
}

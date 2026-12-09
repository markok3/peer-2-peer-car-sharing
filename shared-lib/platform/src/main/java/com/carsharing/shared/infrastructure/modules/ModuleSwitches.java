package com.carsharing.shared.infrastructure.modules;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;

/**
 * The strangler toggle (migration step 3): {@code app.modules.<module>.enabled=false} keeps the module's beans
 * (controllers, services, listeners, jobs, mappers) out of the application context. Its tables, migrations and
 * repositories' entity classes stay; only component scanning skips the package {@code com.carsharing.<module>}. A bean
 * of another module that still needs it fails at startup, which is right: that dependency must become an HTTP call or
 * an event first.
 * <p>
 * Registered as an {@link ApplicationContextInitializer} (META-INF/spring.factories) because the filter has to exist
 * before component scanning, which asks every {@link TypeExcludeFilter} bean of the context.
 */
public class ModuleSwitches implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final Logger log = LoggerFactory.getLogger(ModuleSwitches.class);
    private static final String ROOT = "com.carsharing.";

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        Set<String> disabled = disabledModules(context.getEnvironment());
        if (disabled.isEmpty()) {
            return;
        }
        log.warn("Modules switched off in this deployable (app.modules.<module>.enabled=false): {}", disabled);
        context.getBeanFactory().registerSingleton(DisabledModulesFilter.class.getName(),
                new DisabledModulesFilter(disabled));
    }

    /** The modules switched off in this environment ({@code app.modules.<module>.enabled=false}), sorted. */
    public static Set<String> disabledModules(Environment environment) {
        Map<String, ModuleSwitch> switches = Binder.get(environment)
                .bind("app.modules", Bindable.mapOf(String.class, ModuleSwitch.class))
                .orElse(Map.of());
        Set<String> disabled = new TreeSet<>();
        switches.forEach((module, moduleSwitch) -> {
            if (!moduleSwitch.enabled()) {
                disabled.add(module);
            }
        });
        return disabled;
    }

    /** {@code app.modules.<module>.enabled}, true unless switched off. */
    public record ModuleSwitch(Boolean enabled) {

        public ModuleSwitch {
            enabled = !Boolean.FALSE.equals(enabled);
        }
    }

    /** Leaves out every class in a switched-off module's package. */
    static final class DisabledModulesFilter extends TypeExcludeFilter {

        private final Set<String> packages;

        DisabledModulesFilter(Set<String> modules) {
            this.packages = Set.copyOf(modules.stream().map(module -> ROOT + module).toList());
        }

        @Override
        public boolean match(MetadataReader metadataReader, MetadataReaderFactory metadataReaderFactory)
                throws IOException {
            String className = metadataReader.getClassMetadata().getClassName();
            return packages.stream().anyMatch(pkg -> className.startsWith(pkg + "."));
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof DisabledModulesFilter filter && filter.packages.equals(packages);
        }

        @Override
        public int hashCode() {
            return packages.hashCode();
        }
    }
}

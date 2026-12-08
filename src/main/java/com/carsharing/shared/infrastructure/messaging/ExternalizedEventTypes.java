package com.carsharing.shared.infrastructure.messaging;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.modulith.events.Externalized;
import org.springframework.util.ClassUtils;

/**
 * The event types annotated {@code @Externalized} in the application's packages, found once at startup: their
 * contract names (the record's simple name, which must be unique) and the topics they go to. The annotations stay the
 * only place a topic is named.
 */
public final class ExternalizedEventTypes {

    private final Map<String, Class<?>> typesByName;
    private final SortedSet<String> topics;

    private ExternalizedEventTypes(Map<String, Class<?>> typesByName, SortedSet<String> topics) {
        this.typesByName = Map.copyOf(typesByName);
        this.topics = topics;
    }

    static ExternalizedEventTypes scan(Collection<String> basePackages, ClassLoader classLoader) {
        Map<String, Class<?>> typesByName = new LinkedHashMap<>();
        SortedSet<String> topics = new TreeSet<>();
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Externalized.class));
        for (String basePackage : basePackages) {
            scanner.findCandidateComponents(basePackage).forEach(candidate -> {
                Class<?> type = ClassUtils.resolveClassName(
                        Objects.requireNonNull(candidate.getBeanClassName()), classLoader);
                Class<?> other = typesByName.putIfAbsent(type.getSimpleName(), type);
                if (Objects.nonNull(other) && !other.equals(type)) {
                    throw new IllegalStateException("Two externalized events are named " + type.getSimpleName()
                            + " (" + other.getName() + ", " + type.getName() + "); the name is their contract id");
                }
                Map<String, Object> attributes = ((AnnotatedBeanDefinition) candidate).getMetadata()
                        .getAnnotationAttributes(Externalized.class.getName());
                String target = Objects.requireNonNullElse(attributes, Map.<String, Object>of())
                        .getOrDefault("value", "").toString().split("::", 2)[0].trim();
                if (target.isEmpty() || target.startsWith("#{")) {
                    throw new IllegalStateException(type.getName() + " needs a fixed topic in @Externalized");
                }
                topics.add(target);
            });
        }
        return new ExternalizedEventTypes(typesByName, topics);
    }

    /** Contract name (simple record name) → event type. */
    public Map<String, Class<?>> typesByName() {
        return typesByName;
    }

    public List<String> topics() {
        return List.copyOf(topics);
    }
}

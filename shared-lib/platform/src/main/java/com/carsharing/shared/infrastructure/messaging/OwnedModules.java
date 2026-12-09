package com.carsharing.shared.infrastructure.messaging;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The application modules that live in this deployable ({@code app.events.owned-modules}). A module is a direct
 * sub-package of {@code com.carsharing}; an event belongs to the module whose package it sits in
 * ({@code com.carsharing.booking.events.BookingConfirmed} → {@code booking}). Empty means every module; the shared
 * kernel is always owned.
 */
public final class OwnedModules {

    private static final String ROOT = "com.carsharing.";
    /** The shared kernel is part of every deployable, so its events (the staff audit log's) are always its own. */
    private static final String SHARED = "shared";

    private final Set<String> modules;
    private final Set<String> switchedOff;

    private OwnedModules(Set<String> modules, Set<String> switchedOff) {
        this.modules = modules;
        this.switchedOff = switchedOff;
    }

    public static OwnedModules of(List<String> modules) {
        return of(modules, Set.of());
    }

    /**
     * @param modules     {@code app.events.owned-modules}; empty means every module
     * @param switchedOff modules switched off here ({@code app.modules.<module>.enabled=false}): never owned, since a
     *                    service runs them now. So the monolith needs only the switch when a module moves out.
     */
    public static OwnedModules of(List<String> modules, Set<String> switchedOff) {
        return new OwnedModules(Set.copyOf(modules.stream().map(String::trim).filter(it -> !it.isEmpty()).toList()),
                Set.copyOf(switchedOff));
    }

    public boolean ownsAll() {
        return modules.isEmpty() && switchedOff.isEmpty();
    }

    public boolean owns(Class<?> type) {
        return moduleOf(type).filter(this::owns).isPresent() || (ownsAll() && moduleOf(type).isEmpty());
    }

    private boolean owns(String module) {
        if (SHARED.equals(module)) {
            return true;
        }
        return !switchedOff.contains(module) && (modules.isEmpty() || modules.contains(module));
    }

    public static Optional<String> moduleOf(Class<?> type) {
        String name = type.getPackageName();
        if (!name.startsWith(ROOT)) {
            return Optional.empty();
        }
        String rest = name.substring(ROOT.length());
        int dot = rest.indexOf('.');
        return Optional.of(dot < 0 ? rest : rest.substring(0, dot));
    }

    @Override
    public String toString() {
        if (ownsAll()) {
            return "all modules";
        }
        return (modules.isEmpty() ? "all modules" : modules.toString())
                + (switchedOff.isEmpty() ? "" : " but " + switchedOff);
    }
}

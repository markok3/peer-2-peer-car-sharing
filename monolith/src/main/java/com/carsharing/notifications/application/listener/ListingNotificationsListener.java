package com.carsharing.notifications.application.listener;

import com.carsharing.listing.events.ListingRemoved;
import com.carsharing.listing.events.ListingRestored;
import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails hosts when our team removes one of their cars or restores it (support v6): a statement of reasons with the way
 * to ask for another look (EU Digital Services Act, Art. 17 and 20).
 */
@Component
@RequiredArgsConstructor
public class ListingNotificationsListener {

    private static final String SUPPORT_PATH = "/host/support/new";
    private static final String VEHICLES_PATH = "/host/vehicles";

    private final INotificationService notificationService;

    @ApplicationModuleListener
    void on(ListingRemoved event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.LISTING_REMOVED, Map.of(
                "carName", Objects.requireNonNullElse(event.carName(), "car"),
                "reason", reasonInWords(event.reason()),
                "statement", event.statement(),
                "supportPath", SUPPORT_PATH + "?listingId=" + event.listingId()));
    }

    @ApplicationModuleListener
    void on(ListingRestored event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.LISTING_RESTORED, Map.of(
                "carName", Objects.requireNonNullElse(event.carName(), "car"),
                "note", AccountRestrictionEmails.note(event.note()),
                "vehiclesPath", VEHICLES_PATH));
    }

    private static String reasonInWords(String reason) {
        return switch (Objects.requireNonNullElse(reason, "")) {
            case "UNSAFE_CAR" -> "the car may not be safe to rent";
            case "MISLEADING_LISTING" -> "the listing misleads renters";
            case "FRAUD" -> "suspected fraud";
            case "POLICY_BREACH" -> "a breach of our policies";
            default -> "another breach of our terms";
        };
    }
}

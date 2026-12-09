package com.carsharing.notifications.domain.model;

import com.carsharing.notifications.EmailCategory;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.PhoneNumber;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Notifications' view of the person a message goes to, looked up when it is sent and never stored.
 *
 * @param declined        the optional kinds of email the person turned off in their settings
 * @param mobileNumber    the person's verified mobile number, {@code null} when they have none
 * @param tripUpdateTexts the person wants text messages about bookings and trips on that number
 */
public record Recipient(Email email, String firstName, Set<EmailCategory> declined, PhoneNumber mobileNumber,
                        boolean tripUpdateTexts) {

    public Recipient {
        Objects.requireNonNull(email, "email must not be null");
        firstName = Guard.notBlank(firstName, "firstName");
        declined = Set.copyOf(Objects.requireNonNullElse(declined, Set.of()));
    }

    /** Someone who can only be reached by email (renters have no mobile number yet). */
    public static Recipient emailOnly(Email email, String firstName, Set<EmailCategory> declined) {
        return new Recipient(email, firstName, declined, null, false);
    }

    /** The categories a person declined, from their two email switches. */
    public static Set<EmailCategory> declinedFrom(boolean tripUpdates, boolean tipsAndOffers) {
        Set<EmailCategory> declined = EnumSet.noneOf(EmailCategory.class);
        if (!tripUpdates) {
            declined.add(EmailCategory.TRIP_UPDATES);
        }
        if (!tipsAndOffers) {
            declined.add(EmailCategory.TIPS_AND_OFFERS);
        }
        return declined;
    }

    /** Account emails always go out; the rest only when the person has not turned them off. */
    public boolean wants(EmailCategory category) {
        return category == EmailCategory.ACCOUNT || !declined.contains(category);
    }

    /** Where to text trip updates: the verified mobile number, unless there is none or texts are turned off. */
    public Optional<PhoneNumber> numberForTripTexts() {
        return tripUpdateTexts ? Optional.ofNullable(mobileNumber) : Optional.empty();
    }
}

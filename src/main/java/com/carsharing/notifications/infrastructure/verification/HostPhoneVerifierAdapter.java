package com.carsharing.notifications.infrastructure.verification;

import com.carsharing.hosts.HostPhoneVerifier;
import com.carsharing.notifications.IPhoneVerification;
import com.carsharing.notifications.NotificationDeliveryException;
import com.carsharing.notifications.RecipientNotAllowedException;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.PhoneNumber;
import com.carsharing.shared.domain.ServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Implements Hosts' port {@link HostPhoneVerifier} with this module's {@link IPhoneVerification} (whichever provider
 * is configured). Lets Hosts verify a mobile number without depending on Notifications, and turns provider failures
 * into answers the host's form can show: a number the provider refuses is a {@code phoneNumber} field error (422),
 * a provider that can't be reached is 503. Too many attempts pass through as 429. A number the provider's account
 * may not text (a Twilio trial and a number not verified there) is a {@code phoneNumber} field error that says so.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HostPhoneVerifierAdapter implements HostPhoneVerifier {

    private static final String NOT_ALLOWED_MESSAGE = "We can't text this number yet: our SMS account is a trial "
            + "and only texts numbers verified in its Twilio console. Verify the number there, or use one that is.";

    private final IPhoneVerification phoneVerification;

    @Override
    public void sendCode(PhoneNumber phoneNumber) {
        try {
            phoneVerification.sendCode(phoneNumber);
        } catch (NotificationDeliveryException ex) {
            throw translate(ex, "We couldn't text a code to this number. Check it, or use another mobile number.");
        }
    }

    @Override
    public boolean checkCode(PhoneNumber phoneNumber, String code) {
        try {
            return phoneVerification.checkCode(phoneNumber, code);
        } catch (NotificationDeliveryException ex) {
            throw translate(ex, "We couldn't check the code for this number. Ask for a new code.");
        }
    }

    private static RuntimeException translate(NotificationDeliveryException ex, String refusedMessage) {
        if (ex instanceof RecipientNotAllowedException) {
            log.warn("Phone verification refused: {}", ex.getMessage());
            return new FieldRuleViolationException("phoneNumber", NOT_ALLOWED_MESSAGE);
        }
        if (ex.isPermanent()) {
            log.warn("Phone verification refused: {}", ex.getMessage());
            return new FieldRuleViolationException("phoneNumber", refusedMessage);
        }
        return new ServiceUnavailableException("We couldn't send the text right now. Please try again in a moment.",
                ex);
    }
}

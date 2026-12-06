package com.carsharing.notifications.infrastructure.verification;

import com.carsharing.hosts.HostPhoneVerifier;
import com.carsharing.notifications.IPhoneVerification;
import com.carsharing.shared.domain.PhoneNumber;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Implements Hosts' port {@link HostPhoneVerifier} with this module's {@link IPhoneVerification} (whichever provider
 * is configured). Lets Hosts verify a mobile number without depending on Notifications.
 */
@Component
@RequiredArgsConstructor
public class HostPhoneVerifierAdapter implements HostPhoneVerifier {

    private final IPhoneVerification phoneVerification;

    @Override
    public void sendCode(PhoneNumber phoneNumber) {
        phoneVerification.sendCode(phoneNumber);
    }

    @Override
    public boolean checkCode(PhoneNumber phoneNumber, String code) {
        return phoneVerification.checkCode(phoneNumber, code);
    }
}

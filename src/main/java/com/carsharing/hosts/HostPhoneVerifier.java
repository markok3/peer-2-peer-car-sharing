package com.carsharing.hosts;

import com.carsharing.shared.domain.PhoneNumber;

/**
 * Port of Hosts: proves that a host controls a mobile number with a one-time code sent by SMS.
 * <p>
 * Defined here and implemented by the Notifications module (which owns SMS and phone verification), the same
 * dependency inversion as {@code listing.ListingAvailability}: Notifications already depends on Hosts (it reads
 * {@link HostContacts}), so Hosts calling Notifications directly would be a cycle. When the modules are split,
 * the implementation becomes a client of the verification provider or of the notifications service.
 */
public interface HostPhoneVerifier {

    /** Sends a new one-time code to the number; an earlier code for the same number stops working. */
    void sendCode(PhoneNumber phoneNumber);

    /** Whether the code is the latest one sent to the number and has not expired. A correct code works only once. */
    boolean checkCode(PhoneNumber phoneNumber, String code);
}

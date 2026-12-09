package com.carsharing.hosts.application.port;

import com.carsharing.shared.domain.PhoneNumber;

/**
 * Hosts' own technical port (context map decisions v1, D4): proves that a host controls a mobile number with a
 * one-time code sent by SMS. A generic capability, not another module: the implementations in
 * {@code hosts.infrastructure.verification} talk to the provider directly ({@code fake} for local development or
 * Twilio Verify), so Hosts never calls another module to change state. Whether a number must be verified stays a rule
 * of {@code HostAccount}.
 * <p>
 * Failures come back as answers the host's form can show: a number the provider refuses is a {@code phoneNumber}
 * field error (422), a provider that can't be reached is a 503, too many attempts a 429.
 */
public interface IPhoneVerification {

    /** Sends a new one-time code to the number; an earlier code for the same number stops working. */
    void sendCode(PhoneNumber phoneNumber);

    /** Whether the code is the latest one sent to the number and has not expired. A correct code works only once. */
    boolean checkCode(PhoneNumber phoneNumber, String code);
}

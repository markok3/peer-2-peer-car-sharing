package com.carsharing.hosts.application.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.hosts.*} (see application.yml).
 *
 * @param phoneVerificationRequired {@code true}: the mobile number is kept only with the code sent by SMS
 *                                  ({@link com.carsharing.hosts.HostPhoneVerifier}). {@code false} (for now, until an SMS
 *                                  provider exists): any well-formed number is kept as entered.
 */
@ConfigurationProperties("app.hosts")
public record HostsProperties(@DefaultValue("false") boolean phoneVerificationRequired) {
}

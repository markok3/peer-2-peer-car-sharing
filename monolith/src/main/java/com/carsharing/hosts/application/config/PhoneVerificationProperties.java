package com.carsharing.hosts.application.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.hosts.phone-verification.*} (see application.yml): how Hosts verifies a host's mobile number.
 *
 * @param provider  {@code fake} (default: the code is written to the log and kept in memory) or {@code twilio}
 *                  (Twilio Verify, which creates, sends, stores and checks the code)
 * @param fixedCode provider {@code fake}, local development only: every code is this value; empty for random codes
 * @param locale    provider {@code twilio}: the language of the text with the code ({@code en}, {@code mk}, ...)
 * @param twilio    the Twilio account and Verify service, for provider {@code twilio}
 */
@ConfigurationProperties("app.hosts.phone-verification")
public record PhoneVerificationProperties(
        @DefaultValue("fake") String provider,
        String fixedCode,
        @DefaultValue("en") String locale,
        @DefaultValue Twilio twilio
) {

    /**
     * Credentials of the Twilio account; secrets only from the environment (locally {@code .env.local}).
     *
     * @param verifyServiceSid the Verify service that sends the codes ({@code VA...})
     * @param timeoutSeconds   connect and read timeout of calls to Twilio
     * @param verifyUrl        Twilio Verify's API; only changed to point at a local stand-in
     */
    public record Twilio(
            String accountSid,
            String authToken,
            String verifyServiceSid,
            @DefaultValue("10") int timeoutSeconds,
            @DefaultValue("https://verify.twilio.com") String verifyUrl
    ) {
    }
}

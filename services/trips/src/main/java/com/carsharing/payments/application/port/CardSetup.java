package com.carsharing.payments.application.port;

/**
 * A card setup the provider opened.
 *
 * @param setupId     the provider's id of the setup, sent back by the browser once the card is confirmed
 * @param clientToken secret for the provider's card fields in the browser; never stored or logged
 */
public record CardSetup(String setupId, String clientToken) {

    @Override
    public String toString() {
        return "CardSetup[setupId=" + setupId + ", clientToken=***]";
    }
}

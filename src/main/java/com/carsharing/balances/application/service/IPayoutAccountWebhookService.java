package com.carsharing.balances.application.service;

import java.util.Map;

/** The payout provider's events about payout accounts. */
public interface IPayoutAccountWebhookService {

    /** Checks the event (signature on the raw body), applies it once: re-reads the account from the provider. */
    void receive(Map<String, String> headers, String body);
}

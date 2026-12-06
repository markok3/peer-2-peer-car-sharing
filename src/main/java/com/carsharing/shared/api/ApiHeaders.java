package com.carsharing.shared.api;

/**
 * HTTP headers used by every module.
 */
public final class ApiHeaders {

    /**
     * The account (renter or host) performing the request. Used until authentication is added.
     */
    public static final String ACCOUNT_ID = "X-Account-Id";

    private ApiHeaders() {
    }
}

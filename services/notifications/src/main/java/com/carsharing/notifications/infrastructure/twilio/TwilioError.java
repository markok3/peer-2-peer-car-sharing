package com.carsharing.notifications.infrastructure.twilio;

/**
 * The body of a Twilio error answer, for example {@code {"code": 21211, "message": "Invalid 'To' Phone Number",
 * "status": 400}}. Error codes: https://www.twilio.com/docs/api/errors
 */
public record TwilioError(Integer code, String message, Integer status) {
}

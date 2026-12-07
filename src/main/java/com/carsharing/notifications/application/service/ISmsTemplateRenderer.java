package com.carsharing.notifications.application.service;

import com.carsharing.notifications.application.enums.SmsTemplate;
import com.carsharing.notifications.application.provider.OutgoingSms;
import java.util.Map;

/** Turns an {@link SmsTemplate} and its values into the text message to send. */
public interface ISmsTemplateRenderer {

    /** @throws IllegalArgumentException when a placeholder the template needs is missing from the model */
    OutgoingSms render(String to, SmsTemplate template, Map<String, String> model);
}

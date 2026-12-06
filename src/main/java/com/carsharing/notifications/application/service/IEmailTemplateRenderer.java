package com.carsharing.notifications.application.service;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.provider.OutgoingEmail;
import java.util.Map;

/**
 * Fills an email template with a model. Pure: the same input always gives the same email.
 */
public interface IEmailTemplateRenderer {

    /**
     * @throws IllegalArgumentException when the model lacks a value the template needs
     */
    OutgoingEmail render(String to, EmailTemplate template, Map<String, String> model);
}

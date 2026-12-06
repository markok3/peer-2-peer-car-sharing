package com.carsharing.notifications;

import com.carsharing.shared.domain.Email;
import java.util.Map;
import java.util.Optional;

/**
 * Sends one email, built from a template, to one address. Stateless: nothing is stored, nothing is retried here.
 */
public interface IEmailSender {

    /**
     * Fills the template with the model and hands the email to the configured provider.
     *
     * @param to       where it goes
     * @param template what it says (subject and text)
     * @param model    the values of the template's placeholders (see {@link EmailTemplate}); {@code appUrl} is
     *                 added automatically
     * @return the provider's id of the message, when the provider gives one
     * @throws IllegalArgumentException      when the model lacks a value the template needs
     * @throws NotificationDeliveryException when the provider did not accept the email
     */
    Optional<String> send(Email to, EmailTemplate template, Map<String, String> model);
}

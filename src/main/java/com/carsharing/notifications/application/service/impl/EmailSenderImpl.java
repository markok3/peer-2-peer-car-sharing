package com.carsharing.notifications.application.service.impl;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.IEmailSender;
import com.carsharing.notifications.application.provider.IEmailProvider;
import com.carsharing.notifications.application.service.IEmailTemplateRenderer;
import com.carsharing.shared.domain.Email;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Renders the template and hands the email to the configured provider. Stores nothing.
 */
@Service
@RequiredArgsConstructor
public class EmailSenderImpl implements IEmailSender {

    private final IEmailTemplateRenderer renderer;
    private final IEmailProvider provider;

    @Override
    public Optional<String> send(Email to, EmailTemplate template, Map<String, String> model) {
        return provider.send(renderer.render(to.value(), template, model));
    }
}

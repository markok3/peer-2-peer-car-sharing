package com.carsharing.notifications.application.service.impl;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.IEmailSender;
import com.carsharing.notifications.NotificationDeliveryException;
import com.carsharing.notifications.application.port.IRecipientDirectory;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.notifications.domain.model.Recipient;
import com.carsharing.shared.domain.Email;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements INotificationService {

    private final IRecipientDirectory directory;
    private final IEmailSender emailSender;

    @Override
    public void notify(RecipientKind kind, UUID accountId, EmailTemplate template, Map<String, String> model) {
        directory.find(kind, accountId).ifPresentOrElse(
                recipient -> send(kind, accountId, recipient, recipient.email(), template, model),
                () -> log.warn("{} {} does not exist: {} not sent", kind, accountId, template));
    }

    @Override
    public void notifyAt(RecipientKind kind, UUID accountId, Email address, EmailTemplate template,
                         Map<String, String> model) {
        directory.find(kind, accountId).ifPresentOrElse(
                recipient -> send(kind, accountId, recipient, address, template, model),
                () -> log.warn("{} {} does not exist: {} not sent", kind, accountId, template));
    }

    private void send(RecipientKind kind, UUID accountId, Recipient recipient, Email to, EmailTemplate template,
                      Map<String, String> model) {
        if (!recipient.wants(template.category())) {
            log.debug("{} to {} {} not sent: turned off in their email preferences", template, kind, accountId);
            return;
        }
        Map<String, String> values = new HashMap<>(model);
        values.put("firstName", recipient.firstName());
        try {
            emailSender.send(to, template, values)
                    .ifPresent(id -> log.debug("{} to {} {} accepted as {}", template, kind, accountId, id));
        } catch (NotificationDeliveryException ex) {
            if (!ex.isPermanent()) {
                throw ex;
            }
            log.error("{} to {} {} was rejected and is not retried: {}", template, kind, accountId,
                    ex.getMessage());
        }
    }
}

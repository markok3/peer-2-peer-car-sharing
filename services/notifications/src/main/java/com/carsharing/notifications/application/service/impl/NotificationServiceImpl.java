package com.carsharing.notifications.application.service.impl;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.IEmailSender;
import com.carsharing.notifications.NotificationDeliveryException;
import com.carsharing.notifications.application.enums.SmsTemplate;
import com.carsharing.notifications.application.port.IRecipientDirectory;
import com.carsharing.notifications.application.provider.ISmsProvider;
import com.carsharing.notifications.application.service.ISmsTemplateRenderer;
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
    private final ISmsTemplateRenderer smsRenderer;
    private final ISmsProvider smsProvider;

    @Override
    public void notify(RecipientKind kind, UUID accountId, EmailTemplate template, Map<String, String> model) {
        directory.find(kind, accountId).ifPresentOrElse(
                recipient -> send(kind, accountId, recipient, recipient.email(), template, model),
                () -> notKnownYet(kind, accountId, template));
    }

    @Override
    public void notifyAt(RecipientKind kind, UUID accountId, Email address, EmailTemplate template,
                         Map<String, String> model) {
        directory.find(kind, accountId).ifPresentOrElse(
                recipient -> send(kind, accountId, recipient, address, template, model),
                () -> notKnownYet(kind, accountId, template));
    }

    @Override
    public void text(RecipientKind kind, UUID accountId, SmsTemplate template, Map<String, String> model) {
        directory.find(kind, accountId).ifPresentOrElse(
                recipient -> recipient.numberForTripTexts().ifPresentOrElse(
                        number -> sendText(kind, accountId, recipient, number.value(), template, model),
                        () -> log.debug("{} to {} {} not sent: no verified mobile number or trip texts turned off",
                                template, kind, accountId)),
                () -> notKnownYet(kind, accountId, template));
    }

    private void sendText(RecipientKind kind, UUID accountId, Recipient recipient, String to, SmsTemplate template,
                          Map<String, String> model) {
        Map<String, String> values = new HashMap<>(model);
        values.put("firstName", recipient.firstName());
        try {
            smsProvider.send(smsRenderer.render(to, template, values))
                    .ifPresent(id -> log.debug("{} to {} {} accepted as {}", template, kind, accountId, id));
        } catch (NotificationDeliveryException ex) {
            if (!ex.isPermanent()) {
                throw ex;
            }
            log.error("{} to {} {} was rejected and is not retried: {}", template, kind, accountId,
                    ex.getMessage());
        }
    }

    /**
     * Since migration step 0b the recipient comes from Notifications' own copy, filled from the owner's events. The
     * message may arrive before the account's first snapshot (a welcome email right after sign-up): a transient
     * failure, so the event publication is kept and {@code UndeliveredNotificationsJob} sends it again later.
     */
    private static void notKnownYet(RecipientKind kind, UUID accountId, Object template) {
        throw NotificationDeliveryException.transientFailure("%s %s is not known to Notifications yet: %s waits"
                .formatted(kind, accountId, template), null);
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

package com.carsharing.notifications.application.listener;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.IEmailSender;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.port.IAgentDirectory;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.shared.domain.Email;
import com.carsharing.support.events.SupportCaseOpened;
import com.carsharing.support.events.SupportCaseSolved;
import com.carsharing.support.events.SupportReplyOverdue;
import com.carsharing.support.events.SupportReplyPosted;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails about support cases (Support's events). The requester hears that their request arrived, that an agent
 * answered and that it was solved (with a link to rate it); the support team's inbox hears about urgent new cases.
 * Staff-only cases never email the requester. A late reply on an urgent or high case emails its assignee, or the
 * team's inbox while nobody has it. One email per listener method, so each is retried on its own.
 */
@Component
@RequiredArgsConstructor
public class SupportNotificationsListener {

    private static final String URGENT = "URGENT";
    private static final String BY_REQUESTER = "REQUESTER";
    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final INotificationService notificationService;
    private final IEmailSender emailSender;
    private final NotificationProperties properties;
    private final IAgentDirectory agents;

    @ApplicationModuleListener
    void notifyRequester(SupportCaseOpened event) {
        if (event.internal() || !BY_REQUESTER.equals(event.origin())) {
            return; // staff-only, or staff opened it and write to the requester in the thread
        }
        notificationService.notify(kindOf(event.requesterKind()), event.requesterId(),
                EmailTemplate.SUPPORT_CASE_RECEIVED, Map.of(
                        "subject", event.subject(),
                        "casePath", casePath(event.requesterKind(), event.caseId())));
    }

    @ApplicationModuleListener
    void alertSupportTeam(SupportCaseOpened event) {
        String inbox = properties.supportAlertsTo();
        if (!URGENT.equals(event.priority()) || Objects.isNull(inbox) || inbox.isBlank()) {
            return;
        }
        emailSender.send(new Email(inbox), EmailTemplate.SUPPORT_URGENT_ALERT, Map.of(
                "subject", event.subject(),
                "topic", event.topic().replace('_', ' ').toLowerCase(Locale.ROOT),
                "requesterKind", event.requesterKind().toLowerCase(Locale.ROOT),
                "staffCaseUrl", properties.staffAppUrl() + "/cases/" + event.caseId()));
    }

    @ApplicationModuleListener
    void notifyRequester(SupportReplyPosted event) {
        if (event.alsoSolved()) {
            return; // the solved email carries the news
        }
        notificationService.notify(kindOf(event.requesterKind()), event.requesterId(), EmailTemplate.SUPPORT_REPLY,
                Map.of(
                        "subject", event.subject(),
                        "agentName", Objects.requireNonNullElse(event.agentFirstName(), "Our team"),
                        "casePath", casePath(event.requesterKind(), event.caseId())));
    }

    @ApplicationModuleListener
    void notifyRequester(SupportCaseSolved event) {
        if (BY_REQUESTER.equals(event.solvedBy())) {
            return; // they said so themselves
        }
        notificationService.notify(kindOf(event.requesterKind()), event.requesterId(),
                EmailTemplate.SUPPORT_CASE_SOLVED, Map.of(
                        "subject", event.subject(),
                        "casePath", casePath(event.requesterKind(), event.caseId())));
    }

    @ApplicationModuleListener
    void alertOverdue(SupportReplyOverdue event) {
        Optional<Email> to = Optional.ofNullable(event.assigneeId()).flatMap(agents::emailOf)
                .or(() -> Optional.ofNullable(properties.supportAlertsTo()).filter(inbox -> !inbox.isBlank())
                        .map(Email::new));
        to.ifPresent(address -> emailSender.send(address, EmailTemplate.SUPPORT_REPLY_OVERDUE, Map.of(
                "subject", event.subject(),
                "priority", event.priority().toLowerCase(Locale.ROOT),
                "dueAt", DUE.format(event.dueAt().atZone(properties.zone())) + " (" + properties.zone().getId() + ")",
                "staffCaseUrl", properties.staffAppUrl() + "/cases/" + event.caseId())));
    }

    private static RecipientKind kindOf(String requesterKind) {
        return RecipientKind.valueOf(requesterKind);
    }

    /** Renters read support in the renter app ({@code /support}), hosts in the host portal ({@code /host/support}). */
    private static String casePath(String requesterKind, UUID caseId) {
        return ("HOST".equals(requesterKind) ? "/host/support/" : "/support/") + caseId;
    }
}

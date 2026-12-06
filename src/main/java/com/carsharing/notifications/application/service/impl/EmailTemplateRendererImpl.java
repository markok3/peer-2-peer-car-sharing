package com.carsharing.notifications.application.service.impl;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.provider.OutgoingEmail;
import com.carsharing.notifications.application.service.IEmailTemplateRenderer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Reads the template files ({@code notifications/email/*.txt}) once and fills their {@code {placeholders}}.
 * Moving to HTML templates later (Thymeleaf, or the provider's own templates) changes only this class.
 */
@Service
@RequiredArgsConstructor
public class EmailTemplateRendererImpl implements IEmailTemplateRenderer {

    private static final String SUBJECT_PREFIX = "Subject:";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([A-Za-z][A-Za-z0-9]*)}");

    private final NotificationProperties properties;
    private final Map<EmailTemplate, String> sources = new EnumMap<>(EmailTemplate.class);

    @Override
    public OutgoingEmail render(String to, EmailTemplate template, Map<String, String> model) {
        Map<String, String> values = new HashMap<>(model);
        values.put("appUrl", properties.appUrl());
        Set<String> missing = new TreeSet<>(template.placeholders());
        missing.removeAll(values.keySet());
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Email template %s needs %s".formatted(template, missing));
        }
        String filled = fill(source(template), values);
        int endOfSubject = filled.indexOf('\n');
        String subject = filled.substring(SUBJECT_PREFIX.length(), endOfSubject).strip();
        String text = filled.substring(endOfSubject + 1).strip();
        return new OutgoingEmail(to, subject, text);
    }

    private String source(EmailTemplate template) {
        synchronized (sources) {
            return sources.computeIfAbsent(template, EmailTemplateRendererImpl::load);
        }
    }

    private static String load(EmailTemplate template) {
        try {
            String source = new ClassPathResource(template.resource()).getContentAsString(StandardCharsets.UTF_8)
                    .replace("\r\n", "\n");
            if (!source.startsWith(SUBJECT_PREFIX) || source.indexOf('\n') < 0) {
                throw new IllegalStateException("%s must start with a '%s' line".formatted(template.resource(),
                        SUBJECT_PREFIX));
            }
            return source;
        } catch (IOException ex) {
            throw new UncheckedIOException("Email template %s is missing".formatted(template.resource()), ex);
        }
    }

    /** Replaces every {@code {name}} that has a value; unknown placeholders are left as they are. */
    private static String fill(String source, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(source);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String value = values.getOrDefault(matcher.group(1), matcher.group());
            matcher.appendReplacement(result, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}

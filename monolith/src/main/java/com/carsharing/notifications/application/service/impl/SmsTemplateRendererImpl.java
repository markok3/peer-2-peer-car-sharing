package com.carsharing.notifications.application.service.impl;

import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.enums.SmsTemplate;
import com.carsharing.notifications.application.provider.OutgoingSms;
import com.carsharing.notifications.application.service.ISmsTemplateRenderer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Reads the text message templates ({@code notifications/sms/*.txt}) once and fills their {@code {placeholders}}.
 * Line breaks in a file become spaces, so a template can be wrapped for reading.
 */
@Service
@RequiredArgsConstructor
public class SmsTemplateRendererImpl implements ISmsTemplateRenderer {

    private final NotificationProperties properties;
    private final Map<SmsTemplate, String> sources = new EnumMap<>(SmsTemplate.class);

    @Override
    public OutgoingSms render(String to, SmsTemplate template, Map<String, String> model) {
        Map<String, String> values = new HashMap<>(model);
        values.put("appUrl", properties.appUrl());
        Set<String> missing = new TreeSet<>(template.placeholders());
        missing.removeAll(values.keySet());
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("SMS template %s needs %s".formatted(template, missing));
        }
        return new OutgoingSms(to, Placeholders.fill(source(template), values));
    }

    private String source(SmsTemplate template) {
        synchronized (sources) {
            return sources.computeIfAbsent(template, SmsTemplateRendererImpl::load);
        }
    }

    private static String load(SmsTemplate template) {
        try {
            return new ClassPathResource(template.resource()).getContentAsString(StandardCharsets.UTF_8)
                    .strip()
                    .replaceAll("\\s*\\R\\s*", " ");
        } catch (IOException ex) {
            throw new UncheckedIOException("SMS template %s is missing".formatted(template.resource()), ex);
        }
    }
}

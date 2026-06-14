package ru.hbb.authmax.service.email;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.hbb.authmax.config.EmailConfig;

import java.util.HashMap;
import java.util.Map;

/**
 * Tiny {{var}} substitution for the templates declared in {@link EmailConfig}.
 * No conditionals or loops — keep templates simple, override via properties when needed.
 */
@Component
@RequiredArgsConstructor
public class EmailTemplateRenderer {

    private final EmailConfig emailConfig;

    public Rendered render(EmailConfig.Template template, Map<String, String> values) {
        Map<String, String> ctx = new HashMap<>(values);
        ctx.putIfAbsent("base_url", emailConfig.getBaseUrl());
        return new Rendered(substitute(template.getSubject(), ctx), substitute(template.getBody(), ctx));
    }

    private String substitute(String template, Map<String, String> ctx) {
        String out = template;
        for (Map.Entry<String, String> e : ctx.entrySet()) {
            out = out.replace("{{" + e.getKey() + "}}", e.getValue() == null ? "" : e.getValue());
        }
        return out;
    }

    public record Rendered(String subject, String body) {
    }
}

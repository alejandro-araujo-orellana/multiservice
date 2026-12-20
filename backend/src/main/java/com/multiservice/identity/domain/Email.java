package com.multiservice.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;
import java.util.Locale;
import java.util.regex.Pattern;

@Embeddable
public record Email(
    @Column(name = "email", nullable = false, length = 320)
    String value
){
    private static final Pattern BASIC_EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    
    public Email {
        Objects.requireNonNull(value, "Email must not be null");
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new InvalidEmail();
        }
        if (normalized.length() > 320 || !BASIC_EMAIL.matcher(normalized).matches()) {
            throw new InvalidEmail();
        }
    
        value = normalized;
    }

    public static Email of(String raw){
        return new Email(raw);
    }
}

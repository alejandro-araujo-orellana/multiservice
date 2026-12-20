package com.multiservice.identity.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "alice@example.com",
        "Alice@Example.COM",
        "  Alice@Example.COM  ",
        "\tALICE@EXAMPLE.COM\r\n"
    })
    void normalizesWhitespaceAndCase(String raw) {
        Email email = Email.of(raw);

        assertEquals("alice@example.com", email.value());
    }

    @Test
    void lowercasesUsingRootLocaleRegardlessOfJvmDefault() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            Email email = Email.of("INFO@EXAMPLE.COM");

            assertEquals("info@example.com", email.value());
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void treatsEquivalentRawInputsAsEqualRecords() {
        Email first = new Email("  Alice@Example.COM ");
        Email second = Email.of("alice@example.com");

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void rejectsNull() {
        assertThrows(NullPointerException.class, () -> new Email(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "   ",
        "\t\n\r"
    })
    void rejectsBlankInput(String blank) {
        assertThrows(InvalidEmail.class, () -> Email.of(blank));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "plainaddress",
        "@example.com",
        "alice@",
        "alice@localhost",
        "alice@example.",
        "alice@.com",
        "alice smith@example.com",
        "alice@exa mple.com",
        "a@b@example.com"
    })
    void rejectsInvalidFormat(String invalid) {
        assertThrows(InvalidEmail.class, () -> Email.of(invalid));
    }

    @Test
    void acceptsLengthAt320AndRejects321() {
        String suffix = "@example.com";
        String exact320 = "a".repeat(320 - suffix.length()) + suffix;
        String tooLong321 = "a".repeat(321 - suffix.length()) + suffix;

        assertEquals(exact320, Email.of(exact320).value());
        assertThrows(InvalidEmail.class, () -> Email.of(tooLong321));
    }
}

package com.dopamine.userservice.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SriLankaNicValidator")
class SriLankaNicValidatorTest {

    /** Fixed "now" of 2026-06-01 so the birth-year bound doesn't drift. */
    private static final Clock CLOCK_2026 = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), ZoneOffset.UTC);

    @ParameterizedTest(name = "valid: {0}")
    @ValueSource(strings = {
            "851234567V",   // old format, male, day 123
            "856234567X",   // old format, female (day 623), X suffix
            "850011234V",   // day 001
            "853661234V",   // day 366
            "855011234V",   // day 501 (female, 1 Jan)
            "858661234V",   // day 866 (female, 31 Dec)
            "198512345678", // new format, male
            "200562345678", // new format, female (day 623)
            "190000112345", // lower year bound
            "202636612345", // current year, day 366
    })
    void acceptsValidNics(String nic) {
        assertThat(SriLankaNicValidator.isValid(nic, CLOCK_2026)).isTrue();
    }

    @ParameterizedTest(name = "invalid: \"{0}\"")
    @NullSource
    @ValueSource(strings = {
            "",
            "85123456V",     // too short
            "8512345678V",   // too long
            "851234567A",    // wrong suffix
            "851234567v",    // lowercase: callers must normalise first
            "850001234V",    // day 000
            "853671234V",    // day 367
            "855001234V",    // day 500
            "858671234V",    // day 867
            "19851234567",   // 11 digits
            "1985123456789", // 13 digits
            "189912345678",  // year before 1900
            "202712345678",  // year in the future
            "198500012345",  // day 000
            "198540012345",  // day 400
            "19851234567V",  // new-format length with a letter
            "85123 4567V",   // inner space
    })
    void rejectsInvalidNics(String nic) {
        assertThat(SriLankaNicValidator.isValid(nic, CLOCK_2026)).isFalse();
    }

    @Test
    @DisplayName("Default overload uses the system clock")
    void defaultOverloadWorks() {
        assertThat(SriLankaNicValidator.isValid("198512345678")).isTrue();
    }
}

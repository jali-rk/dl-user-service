package com.dopamine.userservice.util;

import java.time.Clock;
import java.time.Year;
import java.util.regex.Pattern;

/**
 * Format check for Sri Lankan National Identity Card numbers.
 *
 * <ul>
 *   <li>Old format (10 chars): 9 digits then V or X, e.g. 851234567V. Digits 3-5 are the day of the year.</li>
 *   <li>New format (12 digits): e.g. 198512345678. Digits 1-4 are the birth year, digits 5-7 the day of the year.</li>
 * </ul>
 *
 * The day of the year is 1-366 for men and 501-866 for women (500 is added). Every year is
 * counted as having 366 days, so 060 (29 Feb) is valid in any year.
 *
 * This checks the structure only; it can't tell whether a NIC was actually issued.
 * Input must already be normalised (trimmed and uppercased).
 */
public final class SriLankaNicValidator {

    private static final Pattern OLD_FORMAT = Pattern.compile("^\\d{9}[VX]$");
    private static final Pattern NEW_FORMAT = Pattern.compile("^\\d{12}$");
    private static final int MIN_BIRTH_YEAR = 1900;

    private SriLankaNicValidator() {
    }

    public static boolean isValid(String nic) {
        return isValid(nic, Clock.systemDefaultZone());
    }

    /** Clock-taking variant so the birth-year upper bound can be tested. */
    static boolean isValid(String nic, Clock clock) {
        if (nic == null) {
            return false;
        }
        if (OLD_FORMAT.matcher(nic).matches()) {
            return isValidDayOfYear(Integer.parseInt(nic.substring(2, 5)));
        }
        if (NEW_FORMAT.matcher(nic).matches()) {
            int birthYear = Integer.parseInt(nic.substring(0, 4));
            if (birthYear < MIN_BIRTH_YEAR || birthYear > Year.now(clock).getValue()) {
                return false;
            }
            return isValidDayOfYear(Integer.parseInt(nic.substring(4, 7)));
        }
        return false;
    }

    private static boolean isValidDayOfYear(int day) {
        return (day >= 1 && day <= 366) || (day >= 501 && day <= 866);
    }
}

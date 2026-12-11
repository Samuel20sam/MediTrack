package com.airtribe.meditrack.util;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Every validation rule in one place. Constructors, setters, services, the CSV reader and the console
 * all call these methods, so a rule is written once and applied the same way everywhere.
 *
 * <p>Each method returns the cleaned value (trimmed, normalised) or throws an
 * {@link InvalidDataException} whose message can be shown to the user as it is.</p>
 */
public final class Validator {

    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z][A-Za-z .'-]*");
    private static final Pattern PHONE_PATTERN = Pattern.compile("[6-9]\\d{9}");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern POLICY_PATTERN = Pattern.compile("[A-Z0-9-]{4,20}");

    private Validator() {
    }

    /**
     * Rejects {@code null}.
     *
     * @param value the value to check
     * @param field the field name used in the message
     * @param <T>   the value type
     * @return the same value
     */
    public static <T> T requireNonNull(T value, String field) {
        if (value == null) {
            throw new InvalidDataException(field + " is required");
        }
        return value;
    }

    /**
     * Rejects null, empty and blank text.
     *
     * @param value the text
     * @param field the field name used in the message
     * @return the trimmed text
     */
    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException(field + " must not be empty");
        }
        return value.trim();
    }

    /**
     * Rejects blank text and text longer than {@code maxLength}.
     *
     * @param value     the text
     * @param field     the field name used in the message
     * @param maxLength the longest length allowed
     * @return the trimmed text
     */
    public static String validateText(String value, String field, int maxLength) {
        String text = requireText(value, field);
        if (text.length() > maxLength) {
            throw new InvalidDataException(field + " must be at most " + maxLength + " characters");
        }
        return text;
    }

    /**
     * Checks a person's name: 2 to 60 characters, letters, spaces, dots, apostrophes and hyphens,
     * starting with a letter. Repeated spaces are collapsed.
     *
     * @param value the name
     * @param field the field name used in the message
     * @return the cleaned name
     */
    public static String validateName(String value, String field) {
        String name = validateText(value, field, Constants.MAX_NAME_LENGTH).replaceAll("\\s+", " ");
        if (name.length() < 2 || !NAME_PATTERN.matcher(name).matches()) {
            throw new InvalidDataException(field + " must be at least 2 characters and use only letters, "
                    + "spaces, dots, apostrophes and hyphens: '" + name + "'");
        }
        return name;
    }

    /**
     * Checks that an {@code int} is between {@code min} and {@code max}, both included.
     *
     * @param value the value
     * @param min   the smallest value allowed
     * @param max   the largest value allowed
     * @param field the field name used in the message
     * @return the same value
     */
    public static int requireRange(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new InvalidDataException(field + " must be between " + min + " and " + max + ", got " + value);
        }
        return value;
    }

    /**
     * Checks that a {@code double} is a real number between {@code min} and {@code max}, both included.
     * An overload of {@link #requireRange(int, int, int, String)}: the compiler picks the version
     * from the argument types.
     *
     * @param value the value
     * @param min   the smallest value allowed
     * @param max   the largest value allowed
     * @param field the field name used in the message
     * @return the same value
     */
    public static double requireRange(double value, double min, double max, String field) {
        if (Double.isNaN(value) || value < min || value > max) {
            throw new InvalidDataException(String.format("%s must be between %.2f and %.2f, got %s",
                    field, min, max, value));
        }
        return value;
    }

    /**
     * Checks an age: 0 to 120.
     *
     * @param age the age in years
     * @return the same age
     */
    public static int validateAge(int age) {
        return requireRange(age, Constants.MIN_AGE, Constants.MAX_AGE, "age");
    }

    /**
     * Checks a 10-digit Indian mobile number. Spaces, hyphens and a leading {@code +91} are removed.
     *
     * @param value the phone number as typed
     * @return the 10 digits
     */
    public static String validatePhone(String value) {
        String phone = requireText(value, "phone").replaceAll("[\\s-]", "");
        if (phone.startsWith("+91")) {
            phone = phone.substring(3);
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new InvalidDataException("phone must be a 10-digit mobile number starting with 6, 7, 8 or 9: '"
                    + value.trim() + "'");
        }
        return phone;
    }

    /**
     * Checks an optional email address. Blank means "no email" and returns {@code null}.
     *
     * @param value the email address, or blank
     * @return the lower-case address, or {@code null}
     */
    public static String validateEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String email = value.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidDataException("email must look like name@example.com: '" + value.trim() + "'");
        }
        return email;
    }

    /**
     * Checks an optional insurance policy number: 4 to 20 letters, digits or hyphens.
     * Blank means "not insured" and returns {@code null}.
     *
     * @param value the policy number, or blank
     * @return the upper-case policy number, or {@code null}
     */
    public static String validatePolicyNumber(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String policy = value.trim().toUpperCase(Locale.ROOT);
        if (!POLICY_PATTERN.matcher(policy).matches()) {
            throw new InvalidDataException("insurance policy number must be 4 to 20 letters, digits or hyphens: '"
                    + value.trim() + "'");
        }
        return policy;
    }

    /**
     * Checks a consultation fee: 100 to 50,000.
     *
     * @param fee the fee in rupees
     * @return the same fee
     */
    public static double validateFee(double fee) {
        return requireRange(fee, Constants.MIN_CONSULTATION_FEE, Constants.MAX_CONSULTATION_FEE, "consultation fee");
    }

    /**
     * Checks a doctor's years of experience: from 0 up to (age - 23), the youngest age a doctor can be.
     *
     * @param years the years of experience
     * @param age   the doctor's age
     * @return the same years
     */
    public static int validateExperience(int years, int age) {
        int max = Math.max(0, age - Constants.MIN_DOCTOR_AGE);
        if (years < 0 || years > max) {
            throw new InvalidDataException("years of experience must be between 0 and " + max
                    + " for a doctor aged " + age + ", got " + years);
        }
        return years;
    }

    /**
     * Parses a whole number. A {@link NumberFormatException} is <b>chained</b> as the cause of the
     * {@link InvalidDataException}, so the original error is not lost.
     *
     * @param text  the text to parse
     * @param field the field name used in the message
     * @return the number
     */
    public static int parseInt(String text, String field) {
        String value = requireText(text, field);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new InvalidDataException(field + " must be a whole number: '" + value + "'", e);
        }
    }

    /**
     * Parses a decimal number. NaN and infinity are rejected.
     *
     * @param text  the text to parse
     * @param field the field name used in the message
     * @return the number
     */
    public static double parseDouble(String text, String field) {
        String value = requireText(text, field);
        try {
            double number = Double.parseDouble(value);
            if (Double.isNaN(number) || Double.isInfinite(number)) {
                throw new NumberFormatException("not a finite number");
            }
            return number;
        } catch (NumberFormatException e) {
            throw new InvalidDataException(field + " must be a number: '" + value + "'", e);
        }
    }

    /**
     * Parses exactly {@code true} or {@code false}, ignoring case.
     *
     * @param text  the text to parse
     * @param field the field name used in the message
     * @return the boolean
     */
    public static boolean parseBoolean(String text, String field) {
        String value = requireText(text, field);
        if (value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("false")) {
            return false;
        }
        throw new InvalidDataException(field + " must be true or false: '" + value + "'");
    }

    /**
     * Parses an enum constant by name, ignoring case; spaces and hyphens count as underscores.
     * A generic method: it works for any enum type.
     *
     * @param type  the enum class, for example {@code AppointmentStatus.class}
     * @param text  the text to parse
     * @param field the field name used in the message
     * @param <E>   the enum type
     * @return the constant
     */
    public static <E extends Enum<E>> E parseEnum(Class<E> type, String text, String field) {
        String value = requireText(text, field);
        String name = value.toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals(name)) {
                return constant;
            }
        }
        throw new InvalidDataException(field + " must be one of " + Arrays.toString(type.getEnumConstants())
                + ": '" + value + "'");
    }

    /**
     * Checks the start time of a new appointment: in the future, at most 90 days ahead, not on the
     * weekly off day, inside clinic hours, and on a 30-minute slot boundary.
     *
     * @param when the requested start
     * @param now  the current time (passed in so tests can fix it)
     * @return the same start time
     */
    public static LocalDateTime validateAppointmentTime(LocalDateTime when, LocalDateTime now) {
        requireNonNull(when, "appointment time");
        if (!when.isAfter(now)) {
            throw new InvalidDataException("appointment time must be in the future: " + DateUtil.display(when));
        }
        if (when.isAfter(now.plusDays(Constants.MAX_BOOKING_DAYS_AHEAD))) {
            throw new InvalidDataException("appointments can be booked at most "
                    + Constants.MAX_BOOKING_DAYS_AHEAD + " days ahead");
        }
        if (!DateUtil.isWorkingDay(when.toLocalDate())) {
            throw new InvalidDataException("the clinic is closed on " + DateUtil.dayName(Constants.WEEKLY_OFF) + "s");
        }
        if (!DateUtil.isWithinWorkingHours(when.toLocalTime())) {
            throw new InvalidDataException("appointments must start between " + DateUtil.firstSlot()
                    + " and " + DateUtil.lastSlot());
        }
        if (!DateUtil.isOnSlotBoundary(when.toLocalTime())) {
            throw new InvalidDataException("appointments start on the hour or the half hour (slots are "
                    + Constants.SLOT_MINUTES + " minutes)");
        }
        return when;
    }
}

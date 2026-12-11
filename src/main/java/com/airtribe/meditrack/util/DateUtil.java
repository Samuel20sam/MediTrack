package com.airtribe.meditrack.util;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Date and time helpers: strict parsing, formatting, clinic hours and appointment slots.
 *
 * <p>Parsing uses {@link ResolverStyle#STRICT}, so an impossible date such as 2026-02-30 is rejected
 * instead of being quietly moved to 2026-03-02.</p>
 */
public final class DateUtil {

    /** Storage and input format for dates: {@code 2026-12-14}. */
    public static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern(Constants.DATE_PATTERN).withResolverStyle(ResolverStyle.STRICT);

    /** Storage and input format for date and time: {@code 2026-12-14 10:30}. */
    public static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern(Constants.DATE_TIME_PATTERN).withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("EEE dd MMM uuuu, HH:mm", Locale.ENGLISH);

    /** All slot start times of a working day, built once by the static block. */
    private static final List<LocalTime> DAILY_SLOTS;

    static {
        List<LocalTime> slots = new ArrayList<>();
        LocalTime time = LocalTime.of(Constants.OPENING_HOUR, 0);
        while (isWithinWorkingHours(time)) {
            slots.add(time);
            time = time.plusMinutes(Constants.SLOT_MINUTES);
        }
        DAILY_SLOTS = Collections.unmodifiableList(slots);
    }

    private DateUtil() {
    }

    /**
     * Parses a date in {@code yyyy-MM-dd} format.
     *
     * @param text the date as typed
     * @return the date
     */
    public static LocalDate parseDate(String text) {
        String value = Validator.requireText(text, "date");
        try {
            return LocalDate.parse(value, DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new InvalidDataException("date must be a real date in yyyy-MM-dd format: '" + value + "'", e);
        }
    }

    /**
     * Parses a date and time in {@code yyyy-MM-dd HH:mm} format. A {@code T} between date and time is
     * also accepted.
     *
     * @param text the date and time as typed
     * @return the date and time
     */
    public static LocalDateTime parseDateTime(String text) {
        String value = Validator.requireText(text, "date and time").replace('T', ' ').replaceAll("\\s+", " ");
        try {
            return LocalDateTime.parse(value, DATE_TIME_FORMAT);
        } catch (DateTimeParseException e) {
            throw new InvalidDataException("date and time must be real and in yyyy-MM-dd HH:mm format: '"
                    + value + "'", e);
        }
    }

    /**
     * {@return the date in storage format, {@code 2026-12-14}}
     *
     * @param date the date
     */
    public static String formatDate(LocalDate date) {
        return date.format(DATE_FORMAT);
    }

    /**
     * {@return the date and time in storage format, {@code 2026-12-14 10:30}}
     *
     * @param dateTime the date and time
     */
    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime.format(DATE_TIME_FORMAT);
    }

    /**
     * {@return a readable form, {@code Mon 14 Dec 2026, 10:30}}
     *
     * @param dateTime the date and time
     */
    public static String display(LocalDateTime dateTime) {
        return dateTime.format(DISPLAY_FORMAT);
    }

    /**
     * {@return its English name, for example {@code Sunday}}
     *
     * @param day a day of the week
     */
    public static String dayName(DayOfWeek day) {
        return day.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    /**
     * {@return true unless the clinic is closed that day}
     *
     * @param date a date
     */
    public static boolean isWorkingDay(LocalDate date) {
        return date.getDayOfWeek() != Constants.WEEKLY_OFF;
    }

    /**
     * Returns true if a slot starting at {@code start} begins at or after opening time and ends at or
     * before closing time. Minutes of the day are compared, so 23:45 (which would end after midnight)
     * is correctly rejected.
     *
     * @param start the slot start
     * @return true if the whole slot fits inside clinic hours
     */
    public static boolean isWithinWorkingHours(LocalTime start) {
        int startMinute = start.getHour() * 60 + start.getMinute();
        return startMinute >= Constants.OPENING_HOUR * 60
                && startMinute + Constants.SLOT_MINUTES <= Constants.CLOSING_HOUR * 60;
    }

    /**
     * {@return true if it is a whole slot start, such as 10:00 or 10:30 (no seconds)}
     *
     * @param time a time
     */
    public static boolean isOnSlotBoundary(LocalTime time) {
        return time.getMinute() % Constants.SLOT_MINUTES == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }

    /** {@return every slot start of a working day, in order (an unmodifiable list)} */
    public static List<LocalTime> dailySlots() {
        return DAILY_SLOTS;
    }

    /** {@return the first slot start, 09:00} */
    public static LocalTime firstSlot() {
        return DAILY_SLOTS.get(0);
    }

    /** {@return the last slot start, 16:30} */
    public static LocalTime lastSlot() {
        return DAILY_SLOTS.get(DAILY_SLOTS.size() - 1);
    }
}

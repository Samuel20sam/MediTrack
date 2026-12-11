package com.airtribe.meditrack.interfaces;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Something that can be found by a keyword, such as a patient or a doctor.
 *
 * <p>A class only has to say <i>which</i> text fields can be searched
 * ({@link #getSearchableFields()}). The matching itself is written once, in the {@code default}
 * methods, and every implementing class gets it for free. A class can still override them.</p>
 *
 * <p>Note: the brief names this package {@code interface}, but {@code interface} is a reserved word
 * in Java and cannot be a package name, so the package is called {@code interfaces}.</p>
 */
public interface Searchable {

    /**
     * Returns the text fields a keyword is compared with, for example name, phone and email.
     * Entries may be {@code null}; they are skipped.
     *
     * @return the searchable fields
     */
    List<String> getSearchableFields();

    /**
     * Returns true if any searchable field contains the keyword, ignoring case.
     *
     * @param keyword the text to look for
     * @return true if it matches; false for a null or blank keyword
     */
    default boolean matches(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return false;
        }
        String wanted = keyword.trim().toLowerCase(Locale.ROOT);
        return getSearchableFields().stream()
                .filter(Objects::nonNull)
                .anyMatch(field -> field.toLowerCase(Locale.ROOT).contains(wanted));
    }

    /**
     * Returns true if <b>every</b> keyword matches, so "cardio mehta" finds Dr. Mehta in Cardiology.
     *
     * @param keywords the words to look for
     * @return true if all match; false if no keyword is given
     */
    default boolean matchesAll(String... keywords) {
        if (keywords == null || keywords.length == 0) {
            return false;
        }
        for (String keyword : keywords) {
            if (!matches(keyword)) {
                return false;
            }
        }
        return true;
    }
}

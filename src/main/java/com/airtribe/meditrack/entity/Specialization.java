package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.Validator;

import java.util.Arrays;

/**
 * A doctor's field. An enum instead of free text, so "Cardiology", "cardiology" and "Cardio" can never
 * be three different values.
 */
public enum Specialization {

    /** Fever, cold, general check-ups. */
    GENERAL_MEDICINE("General Medicine"),
    /** Heart and blood pressure. */
    CARDIOLOGY("Cardiology"),
    /** Skin and hair. */
    DERMATOLOGY("Dermatology"),
    /** Bones and joints. */
    ORTHOPEDICS("Orthopedics"),
    /** Children. */
    PEDIATRICS("Pediatrics"),
    /** Brain and nerves. */
    NEUROLOGY("Neurology"),
    /** Ear, nose and throat. */
    ENT("ENT"),
    /** Stomach and digestion. */
    GASTROENTEROLOGY("Gastroenterology");

    private final String displayName;

    Specialization(String displayName) {
        this.displayName = displayName;
    }

    /** {@return the readable name, for example "General Medicine"} */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Parses a constant name ({@code GENERAL_MEDICINE}) or a display name ({@code General Medicine}),
     * ignoring case.
     *
     * @param text the text to parse
     * @return the specialization
     */
    public static Specialization fromText(String text) {
        String value = Validator.requireText(text, "specialization");
        for (Specialization specialization : values()) {
            if (specialization.displayName.equalsIgnoreCase(value)
                    || specialization.name().equalsIgnoreCase(value.replace(' ', '_'))) {
                return specialization;
            }
        }
        throw new InvalidDataException("specialization must be one of " + Arrays.toString(values())
                + ": '" + value + "'");
    }
}

package com.airtribe.meditrack.entity;

/**
 * The life cycle of an appointment, used instead of status strings.
 *
 * <pre>
 *   PENDING ──confirm──▶ CONFIRMED ──complete──▶ COMPLETED
 *      │                     │
 *      └──────cancel─────────┴──────▶ CANCELLED
 * </pre>
 *
 * The enum itself knows which moves are allowed ({@link #canMoveTo(AppointmentStatus)}), so the rule
 * lives in one place.
 */
public enum AppointmentStatus {

    /** Booked, waiting for the clinic to confirm. */
    PENDING,
    /** Confirmed by the clinic; the patient gets a reminder. */
    CONFIRMED,
    /** The visit took place; it can now be billed. */
    COMPLETED,
    /** Cancelled; the slot is free again. */
    CANCELLED;

    /**
     * Returns true if an appointment in this status may change to {@code next}.
     *
     * @param next the wanted status
     * @return true if the move is allowed
     */
    public boolean canMoveTo(AppointmentStatus next) {
        return switch (this) {
            case PENDING -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    /** {@return true if an appointment in this status still occupies its time slot} */
    public boolean blocksSlot() {
        return this != CANCELLED;
    }

    /** {@return true for COMPLETED and CANCELLED, which cannot change any more} */
    public boolean isFinal() {
        return this == COMPLETED || this == CANCELLED;
    }
}

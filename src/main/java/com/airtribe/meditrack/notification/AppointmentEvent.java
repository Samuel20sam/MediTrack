package com.airtribe.meditrack.notification;

/** What happened to an appointment. Sent to every {@link AppointmentObserver}. */
public enum AppointmentEvent {

    /** A new appointment was booked (PENDING). */
    BOOKED("booked"),
    /** The clinic confirmed it. */
    CONFIRMED("confirmed"),
    /** The visit took place. */
    COMPLETED("completed"),
    /** It was cancelled. */
    CANCELLED("cancelled");

    private final String label;

    AppointmentEvent(String label) {
        this.label = label;
    }

    /** {@return the past-tense verb, for messages} */
    public String getLabel() {
        return label;
    }
}

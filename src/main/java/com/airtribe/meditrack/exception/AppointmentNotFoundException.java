package com.airtribe.meditrack.exception;

/**
 * Thrown when no appointment has the requested ID.
 *
 * <p>It is a <b>checked</b> exception (it extends {@link Exception}): every caller of a method that
 * looks up an appointment must either catch it or declare it with {@code throws}. That makes a missing
 * appointment impossible to ignore by accident. Compare with the unchecked
 * {@link InvalidDataException}.</p>
 */
public class AppointmentNotFoundException extends Exception {

    private static final long serialVersionUID = 1L;

    private final int appointmentId;

    /**
     * Creates the exception for an ID that does not exist.
     *
     * @param appointmentId the ID that was looked up
     */
    public AppointmentNotFoundException(int appointmentId) {
        super("Appointment A" + appointmentId + " not found");
        this.appointmentId = appointmentId;
    }

    /** {@return the ID that was looked up} */
    public int getAppointmentId() {
        return appointmentId;
    }
}

package com.airtribe.meditrack.notification;

import com.airtribe.meditrack.entity.Appointment;

/**
 * <b>Observer pattern:</b> anything that wants to hear about appointment changes.
 *
 * <p>{@code AppointmentService} (the subject) keeps a list of observers and calls each one after a
 * booking or a status change. The service does not know what the observers do: one prints a
 * notification, another schedules reminders. New reactions are added without touching the service.</p>
 *
 * <p>It has a single abstract method, so it is a {@link FunctionalInterface} and a lambda can be an
 * observer: {@code service.addObserver((event, a) -> log.add(event))}.</p>
 */
@FunctionalInterface
public interface AppointmentObserver {

    /**
     * Called after something happened to an appointment.
     *
     * @param event       what happened
     * @param appointment the appointment, already in its new state
     */
    void onAppointmentEvent(AppointmentEvent event, Appointment appointment);
}

package com.airtribe.meditrack.notification;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.util.DateUtil;

import java.io.PrintStream;

/** Prints a one-line notification for every appointment event, like a text message to the patient. */
public class ConsoleNotificationObserver implements AppointmentObserver {

    private final PrintStream out;

    /**
     * Creates the observer.
     *
     * @param out where to print, usually {@code System.out}
     */
    public ConsoleNotificationObserver(PrintStream out) {
        this.out = out;
    }

    @Override
    public void onAppointmentEvent(AppointmentEvent event, Appointment appointment) {
        out.printf("  [notification] %s %s: %s with %s on %s%n",
                appointment.getDisplayId(), event.getLabel(), appointment.getPatient().getName(),
                appointment.getDoctor().getDisplayName(), DateUtil.display(appointment.getDateTime()));
    }
}

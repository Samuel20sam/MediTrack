package com.airtribe.meditrack.notification;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.util.DateUtil;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Creates console reminders for confirmed appointments that start within the next 24 hours.
 *
 * <p><b>Concurrency:</b> {@link #start(long)} schedules a {@link TimerTask} on a background
 * {@link Timer} thread that calls {@link #checkUpcoming()} at a fixed rate. That thread only
 * <i>queues</i> reminder messages; the console thread prints them with {@link #drainReminders()} before
 * it shows a menu, so a reminder never appears in the middle of what the user is typing. The shared
 * state is built for two threads: a {@link ConcurrentLinkedQueue}, a concurrent set and an
 * {@link AtomicInteger}.</p>
 *
 * <p>It is also an {@link AppointmentObserver}: a confirmation triggers a check at once, and a
 * cancellation removes any queued reminder for that appointment.</p>
 */
public class ReminderService implements AppointmentObserver {

    /**
     * A queued reminder.
     *
     * @param appointmentId the appointment it is about
     * @param message       the text to print
     */
    public record Reminder(int appointmentId, String message) {
    }

    private final Supplier<List<Appointment>> appointments;
    private final Clock clock;
    private final Duration window;
    private final Queue<Reminder> pending = new ConcurrentLinkedQueue<>();
    private final Set<Integer> remindedIds = ConcurrentHashMap.newKeySet();
    private final AtomicInteger remindersCreated = new AtomicInteger();
    private final AtomicInteger checksRun = new AtomicInteger();
    private Timer timer;

    /**
     * Creates the service. Nothing runs in the background until {@link #start(long)} is called.
     *
     * @param appointments supplies the current appointments, for example {@code store::findAll}
     * @param clock        the clock (tests pass a fixed one)
     * @param window       how far ahead to look
     */
    public ReminderService(Supplier<List<Appointment>> appointments, Clock clock, Duration window) {
        this.appointments = appointments;
        this.clock = clock;
        this.window = window;
    }

    /**
     * Starts the background thread. It is a daemon thread, so it never keeps the program running.
     * Calling it again while running does nothing.
     *
     * @param periodMillis time between two checks; the first check runs after one period
     */
    public synchronized void start(long periodMillis) {
        if (timer != null) {
            return;
        }
        timer = new Timer("meditrack-reminders", true);
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                try {
                    checkUpcoming();
                } catch (RuntimeException e) {
                    // An exception would silently kill the Timer thread, so report it and keep going.
                    System.err.println("Reminder check failed: " + e.getMessage());
                }
            }
        }, periodMillis, periodMillis);
    }

    /** Stops the background thread. Safe to call more than once. */
    public synchronized void stop() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    /** {@return true while the background thread is scheduled} */
    public synchronized boolean isRunning() {
        return timer != null;
    }

    /**
     * Queues one reminder for every confirmed appointment that starts within the window and has not
     * been reminded yet. Safe to call from any thread.
     *
     * @return how many reminders were queued by this call
     */
    public int checkUpcoming() {
        checksRun.incrementAndGet();
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime until = now.plus(window);
        int added = 0;
        for (Appointment appointment : appointments.get()) {
            LocalDateTime start = appointment.getDateTime();
            boolean upcoming = start.isAfter(now) && !start.isAfter(until);
            // Set.add returns false if the ID is already there, so each appointment is reminded once.
            if (appointment.getStatus() == AppointmentStatus.CONFIRMED && upcoming
                    && remindedIds.add(appointment.getId())) {
                pending.add(new Reminder(appointment.getId(), format(appointment, now)));
                remindersCreated.incrementAndGet();
                added++;
            }
        }
        return added;
    }

    private static String format(Appointment appointment, LocalDateTime now) {
        long minutes = Duration.between(now, appointment.getDateTime()).toMinutes();
        return String.format("%s starts in %d h %02d min: %s with %s, %s",
                appointment.getDisplayId(), minutes / 60, minutes % 60, appointment.getPatient().getName(),
                appointment.getDoctor().getDisplayName(), DateUtil.display(appointment.getDateTime()));
    }

    /**
     * Removes and returns every queued reminder message, oldest first.
     *
     * @return the messages; empty if there are none
     */
    public List<String> drainReminders() {
        List<String> messages = new ArrayList<>();
        Reminder reminder;
        while ((reminder = pending.poll()) != null) {
            messages.add(reminder.message());
        }
        return messages;
    }

    /** {@return how many reminders were created since start-up} */
    public int getRemindersCreated() {
        return remindersCreated.get();
    }

    /** {@return how many times {@link #checkUpcoming()} has run, by either thread} */
    public int getChecksRun() {
        return checksRun.get();
    }

    @Override
    public void onAppointmentEvent(AppointmentEvent event, Appointment appointment) {
        switch (event) {
            case CONFIRMED -> checkUpcoming();
            case CANCELLED, COMPLETED -> {
                pending.removeIf(reminder -> reminder.appointmentId() == appointment.getId());
                remindedIds.remove(appointment.getId());
            }
            default -> {
                // BOOKED: nothing to do until the appointment is confirmed.
            }
        }
    }
}

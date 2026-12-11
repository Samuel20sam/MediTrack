package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.AppointmentType;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.notification.AppointmentEvent;
import com.airtribe.meditrack.notification.AppointmentObserver;
import com.airtribe.meditrack.util.AIHelper;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Books appointments and moves them through their life cycle (confirm, complete, cancel).
 *
 * <p>It is the <b>subject</b> of the Observer pattern: after every booking or status change it calls each
 * registered {@link AppointmentObserver}. The observer list is a {@link CopyOnWriteArrayList}, so an
 * observer can be added or removed while notifications are being sent.</p>
 *
 * <p>Booking is {@code synchronized}: checking that a slot is free and saving the appointment happen as
 * one step, so two threads can never book the same doctor at the same time.</p>
 */
public class AppointmentService {

    /** Earliest first, then by ID. */
    public static final Comparator<Appointment> BY_DATE_TIME =
            Comparator.comparing(Appointment::getDateTime).thenComparingInt(Appointment::getId);

    private final DataStore<Appointment> appointments;
    private final PatientService patientService;
    private final DoctorService doctorService;
    private final IdGenerator ids;
    private final Clock clock;
    private final List<AppointmentObserver> observers = new CopyOnWriteArrayList<>();

    /**
     * Creates the service.
     *
     * @param appointments   where appointments are stored
     * @param patientService looks up patients
     * @param doctorService  looks up doctors
     * @param ids            hands out appointment IDs
     * @param clock          the clock used for "now" (tests pass a fixed one)
     */
    public AppointmentService(DataStore<Appointment> appointments, PatientService patientService,
                              DoctorService doctorService, IdGenerator ids, Clock clock) {
        this.appointments = appointments;
        this.patientService = patientService;
        this.doctorService = doctorService;
        this.ids = ids;
        this.clock = clock;
    }

    /**
     * Registers an observer.
     *
     * @param observer the observer
     */
    public void addObserver(AppointmentObserver observer) {
        observers.add(Validator.requireNonNull(observer, "observer"));
    }

    /**
     * Unregisters an observer.
     *
     * @param observer the observer
     * @return true if it was registered
     */
    public boolean removeObserver(AppointmentObserver observer) {
        return observers.remove(observer);
    }

    private void notifyObservers(AppointmentEvent event, Appointment appointment) {
        for (AppointmentObserver observer : observers) {
            try {
                observer.onAppointmentEvent(event, appointment);
            } catch (RuntimeException e) {
                // One broken observer must not stop the others, or undo the change.
                System.err.println("An observer failed on " + event + ": " + e.getMessage());
            }
        }
    }

    /** {@return the current time from this service's clock} */
    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    /**
     * Books a new PENDING appointment.
     *
     * <p>Rules: the patient and doctor exist, the doctor is available, the time is a valid future slot
     * (see {@link Validator#validateAppointmentTime}), and neither the doctor nor the patient already
     * has an appointment at that time.</p>
     *
     * @param patientId the patient ID
     * @param doctorId  the doctor ID
     * @param dateTime  the start time
     * @param type      the kind of visit
     * @param reason    the reason or symptoms
     * @return the stored appointment
     */
    public synchronized Appointment bookAppointment(int patientId, int doctorId, LocalDateTime dateTime,
                                                    AppointmentType type, String reason) {
        Patient patient = patientService.getPatient(patientId);
        Doctor doctor = doctorService.getDoctor(doctorId);
        if (!doctor.isAvailable()) {
            throw new InvalidDataException(doctor.getDisplayName() + " is not taking new appointments");
        }
        Validator.validateAppointmentTime(dateTime, now());
        Validator.requireNonNull(type, "appointment type");
        Optional<Appointment> doctorClash = findClash(a -> a.getDoctor().getId() == doctorId, dateTime);
        if (doctorClash.isPresent()) {
            throw new InvalidDataException(doctor.getDisplayName() + " already has appointment "
                    + doctorClash.get().getDisplayId() + " at " + DateUtil.display(dateTime));
        }
        Optional<Appointment> patientClash = findClash(a -> a.getPatient().getId() == patientId, dateTime);
        if (patientClash.isPresent()) {
            throw new InvalidDataException(patient.getName() + " already has appointment "
                    + patientClash.get().getDisplayId() + " at " + DateUtil.display(dateTime));
        }
        Appointment appointment = new Appointment(ids.next(IdGenerator.IdType.APPOINTMENT), patient, doctor,
                dateTime, type, reason);
        appointments.add(appointment);
        notifyObservers(AppointmentEvent.BOOKED, appointment);
        return appointment;
    }

    private Optional<Appointment> findClash(Predicate<Appointment> sameParty, LocalDateTime dateTime) {
        return appointments.findAll(a -> sameParty.test(a) && a.getStatus().blocksSlot()
                && a.getDateTime().equals(dateTime)).stream().findFirst();
    }

    /**
     * Returns true if the doctor has nothing booked at that time.
     *
     * @param doctorId the doctor ID
     * @param dateTime the start time
     * @return true if the slot is free
     */
    public boolean isSlotFree(int doctorId, LocalDateTime dateTime) {
        return findClash(a -> a.getDoctor().getId() == doctorId, dateTime).isEmpty();
    }

    /**
     * Suggests the doctor's next free slots (delegates to {@link AIHelper#suggestSlots}).
     *
     * @param doctorId the doctor ID
     * @param fromDate the first day to look at
     * @param count    how many slots
     * @return free start times, earliest first
     */
    public List<LocalDateTime> suggestSlots(int doctorId, LocalDate fromDate, int count) {
        Doctor doctor = doctorService.getDoctor(doctorId);
        return AIHelper.suggestSlots(doctor, fromDate, count, appointments.findAll(), now());
    }

    /**
     * Returns the appointment with this ID. The checked exception forces callers to handle a missing
     * appointment.
     *
     * @param id the appointment ID
     * @return the appointment
     * @throws AppointmentNotFoundException if no appointment has this ID
     */
    public Appointment getAppointment(int id) throws AppointmentNotFoundException {
        return appointments.findById(id).orElseThrow(() -> new AppointmentNotFoundException(id));
    }

    /**
     * PENDING to CONFIRMED.
     *
     * @param id the appointment ID
     * @return the appointment
     * @throws AppointmentNotFoundException if no appointment has this ID
     */
    public Appointment confirmAppointment(int id) throws AppointmentNotFoundException {
        return changeStatus(id, AppointmentStatus.CONFIRMED, AppointmentEvent.CONFIRMED);
    }

    /**
     * CONFIRMED to COMPLETED. A completed appointment can be billed.
     *
     * @param id the appointment ID
     * @return the appointment
     * @throws AppointmentNotFoundException if no appointment has this ID
     */
    public Appointment completeAppointment(int id) throws AppointmentNotFoundException {
        return changeStatus(id, AppointmentStatus.COMPLETED, AppointmentEvent.COMPLETED);
    }

    /**
     * PENDING or CONFIRMED to CANCELLED. The slot becomes free again.
     *
     * @param id the appointment ID
     * @return the appointment
     * @throws AppointmentNotFoundException if no appointment has this ID
     */
    public Appointment cancelAppointment(int id) throws AppointmentNotFoundException {
        return changeStatus(id, AppointmentStatus.CANCELLED, AppointmentEvent.CANCELLED);
    }

    private Appointment changeStatus(int id, AppointmentStatus next, AppointmentEvent event)
            throws AppointmentNotFoundException {
        Appointment appointment;
        synchronized (this) {
            appointment = getAppointment(id);
            appointment.changeStatus(next);
        }
        notifyObservers(event, appointment);
        return appointment;
    }

    /** {@return all appointments, earliest first} */
    public List<Appointment> listAppointments() {
        List<Appointment> all = appointments.findAll();
        all.sort(BY_DATE_TIME);
        return all;
    }

    /**
     * {@return that patient's appointments, earliest first}
     *
     * @param patientId the patient ID (must exist)
     */
    public List<Appointment> getAppointmentsForPatient(int patientId) {
        patientService.getPatient(patientId);
        return appointments.findAll(a -> a.getPatient().getId() == patientId).stream()
                .sorted(BY_DATE_TIME).collect(Collectors.toList());
    }

    /**
     * {@return that doctor's appointments, earliest first}
     *
     * @param doctorId the doctor ID (must exist)
     */
    public List<Appointment> getAppointmentsForDoctor(int doctorId) {
        doctorService.getDoctor(doctorId);
        return appointments.findAll(a -> a.getDoctor().getId() == doctorId).stream()
                .sorted(BY_DATE_TIME).collect(Collectors.toList());
    }

    /**
     * {@return appointments with that status, earliest first}
     *
     * @param status the status
     */
    public List<Appointment> getAppointmentsByStatus(AppointmentStatus status) {
        return appointments.findAll(a -> a.getStatus() == status).stream()
                .sorted(BY_DATE_TIME).collect(Collectors.toList());
    }

    /** {@return PENDING and CONFIRMED appointments that start after now, earliest first} */
    public List<Appointment> getUpcomingAppointments() {
        LocalDateTime now = now();
        return appointments.findAll(a -> !a.getStatus().isFinal() && a.getDateTime().isAfter(now)).stream()
                .sorted(BY_DATE_TIME).collect(Collectors.toList());
    }

    /**
     * Deletes every cancelled appointment (cancelled appointments are never billed, so no bill points to
     * them).
     *
     * @return how many were removed
     */
    public synchronized int removeCancelledAppointments() {
        return appointments.removeIf(a -> a.getStatus() == AppointmentStatus.CANCELLED);
    }

    /** {@return the number of appointments} */
    public int count() {
        return appointments.size();
    }
}

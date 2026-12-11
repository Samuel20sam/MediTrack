package com.airtribe.meditrack;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.notification.ReminderService;
import com.airtribe.meditrack.service.AnalyticsService;
import com.airtribe.meditrack.service.AppointmentService;
import com.airtribe.meditrack.service.BillingService;
import com.airtribe.meditrack.service.DoctorService;
import com.airtribe.meditrack.service.PatientService;
import com.airtribe.meditrack.service.PersistenceService;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;

import java.time.Clock;
import java.time.Duration;

/**
 * Creates the stores and services and connects them (the "composition root"). {@link Main} and
 * {@code TestRunner} both build a {@code ClinicContext}, so they use exactly the same wiring.
 *
 * <p>Every service receives what it needs through its constructor instead of creating it, which is
 * what lets the tests pass a fixed {@link Clock}.</p>
 */
public class ClinicContext {

    private final DataStore<Doctor> doctorStore = new DataStore<>("doctor");
    private final DataStore<Patient> patientStore = new DataStore<>("patient");
    private final DataStore<Appointment> appointmentStore = new DataStore<>("appointment");
    private final DataStore<Bill> billStore = new DataStore<>("bill");

    private final DoctorService doctorService;
    private final PatientService patientService;
    private final AppointmentService appointmentService;
    private final BillingService billingService;
    private final AnalyticsService analyticsService;
    private final PersistenceService persistenceService;
    private final ReminderService reminderService;

    /** Creates a context that uses the system clock. */
    public ClinicContext() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Creates a context with a given clock.
     *
     * @param clock the clock for "now"; tests pass {@code Clock.fixed(...)}
     */
    public ClinicContext(Clock clock) {
        IdGenerator ids = IdGenerator.getInstance();
        doctorService = new DoctorService(doctorStore, appointmentStore, ids);
        patientService = new PatientService(patientStore, appointmentStore, ids);
        appointmentService = new AppointmentService(appointmentStore, patientService, doctorService, ids, clock);
        billingService = new BillingService(billStore, appointmentService, ids);
        analyticsService = new AnalyticsService(doctorService, appointmentService, billingService);
        persistenceService = new PersistenceService(doctorStore, patientStore, appointmentStore, billStore, ids);
        reminderService = new ReminderService(appointmentStore::findAll, clock,
                Duration.ofHours(Constants.REMINDER_WINDOW_HOURS));
        appointmentService.addObserver(reminderService);
    }

    /** {@return the doctor service} */
    public DoctorService getDoctorService() {
        return doctorService;
    }

    /** {@return the patient service} */
    public PatientService getPatientService() {
        return patientService;
    }

    /** {@return the appointment service} */
    public AppointmentService getAppointmentService() {
        return appointmentService;
    }

    /** {@return the billing service} */
    public BillingService getBillingService() {
        return billingService;
    }

    /** {@return the analytics service} */
    public AnalyticsService getAnalyticsService() {
        return analyticsService;
    }

    /** {@return the persistence service} */
    public PersistenceService getPersistenceService() {
        return persistenceService;
    }

    /** {@return the reminder service} */
    public ReminderService getReminderService() {
        return reminderService;
    }
}

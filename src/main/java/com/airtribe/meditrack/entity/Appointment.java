package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;

import java.time.LocalDateTime;

/**
 * A booked visit: which patient sees which doctor, when, what kind of visit, why, and its status.
 *
 * <p>The consultation fee is copied from the doctor when the appointment is created, so a later fee
 * change does not alter appointments that are already booked.</p>
 *
 * <p>{@link #clone()} is a <b>deep copy</b>: the patient and doctor objects inside are cloned too.
 * {@link #shallowCopy()} shares them, for comparison.</p>
 */
public class Appointment extends MedicalEntity implements Cloneable {

    private static final long serialVersionUID = 1L;

    /** Not final, because {@link #clone()} replaces it with a copy. */
    private Patient patient;
    /** Not final, because {@link #clone()} replaces it with a copy. */
    private Doctor doctor;
    private final LocalDateTime dateTime;
    private final AppointmentType type;
    private final String reason;
    private final double consultationFee;
    /**
     * {@code volatile}: the background reminder thread reads the status while the console thread
     * changes it, and {@code volatile} makes every change visible to the other thread at once.
     */
    private volatile AppointmentStatus status;

    /**
     * Creates a new PENDING appointment with the doctor's current fee.
     *
     * @param id       a positive ID
     * @param patient  the patient
     * @param doctor   the doctor
     * @param dateTime the start time
     * @param type     the kind of visit
     * @param reason   the reason or symptoms
     */
    public Appointment(int id, Patient patient, Doctor doctor, LocalDateTime dateTime,
                       AppointmentType type, String reason) {
        this(id, patient, doctor, dateTime, type, reason, feeOf(doctor), AppointmentStatus.PENDING);
    }

    /**
     * Creates an appointment with every value given, as when loading saved data. The start time is not
     * checked against the clock here, because saved appointments may be in the past; new bookings are
     * checked by {@code AppointmentService}.
     *
     * @param id              a positive ID
     * @param patient         the patient
     * @param doctor          the doctor
     * @param dateTime        the start time
     * @param type            the kind of visit
     * @param reason          the reason or symptoms
     * @param consultationFee the fee agreed at booking
     * @param status          the current status
     */
    public Appointment(int id, Patient patient, Doctor doctor, LocalDateTime dateTime, AppointmentType type,
                       String reason, double consultationFee, AppointmentStatus status) {
        super(id);
        this.patient = Validator.requireNonNull(patient, "patient");
        this.doctor = Validator.requireNonNull(doctor, "doctor");
        this.dateTime = Validator.requireNonNull(dateTime, "appointment time");
        this.type = Validator.requireNonNull(type, "appointment type");
        this.reason = Validator.validateText(reason, "reason", Constants.MAX_TEXT_LENGTH);
        this.consultationFee = Validator.validateFee(consultationFee);
        this.status = Validator.requireNonNull(status, "status");
    }

    /** Helper for the constructor chain: {@code this(...)} must be the first statement, so no {@code if} before it. */
    private static double feeOf(Doctor doctor) {
        return Validator.requireNonNull(doctor, "doctor").getConsultationFee();
    }

    /** {@return the patient} */
    public Patient getPatient() {
        return patient;
    }

    /** {@return the doctor} */
    public Doctor getDoctor() {
        return doctor;
    }

    /** {@return the start time} */
    public LocalDateTime getDateTime() {
        return dateTime;
    }

    /** {@return the kind of visit} */
    public AppointmentType getType() {
        return type;
    }

    /** {@return the reason or symptoms} */
    public String getReason() {
        return reason;
    }

    /** {@return the fee agreed when the appointment was booked} */
    public double getConsultationFee() {
        return consultationFee;
    }

    /** {@return the current status} */
    public AppointmentStatus getStatus() {
        return status;
    }

    /**
     * Moves the appointment to a new status, if {@link AppointmentStatus#canMoveTo} allows it.
     *
     * @param next the new status
     */
    public void changeStatus(AppointmentStatus next) {
        Validator.requireNonNull(next, "status");
        if (!status.canMoveTo(next)) {
            throw new InvalidDataException("Appointment " + getDisplayId() + " is " + status
                    + " and cannot be changed to " + next);
        }
        status = next;
    }

    @Override
    protected String getIdPrefix() {
        return "A";
    }

    @Override
    public String getSummary() {
        return String.format("%-6s %-23s %-20s %-24s %-13s %s",
                getDisplayId(), DateUtil.display(dateTime), patient.getName(), doctor.getDisplayName(),
                type.getLabel(), status);
    }

    /**
     * <b>Deep copy:</b> the patient (itself deep-copied) and the doctor are cloned too, so changing the
     * copy's patient never changes the original. The other fields are immutable and can be shared.
     *
     * @return an independent copy with the same ID
     */
    @Override
    public Appointment clone() {
        Appointment copy = shallowCopy();
        copy.patient = patient.clone();
        copy.doctor = doctor.clone();
        return copy;
    }

    /**
     * <b>Shallow copy</b>, for comparison only: the copy points to the same patient and doctor objects.
     *
     * @return a copy that shares its patient and doctor with this appointment
     */
    public Appointment shallowCopy() {
        try {
            return (Appointment) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError("Appointment implements Cloneable", e);
        }
    }
}

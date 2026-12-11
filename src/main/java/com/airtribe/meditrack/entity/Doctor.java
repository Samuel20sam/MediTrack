package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.Validator;

import java.util.List;

/**
 * A doctor: a {@link Person} with a specialization, a consultation fee, years of experience and an
 * availability flag.
 *
 * <p>Shows inheritance ({@code extends Person}), constructor chaining ({@code this(...)} and
 * {@code super(...)}), and overriding with {@code @Override}, sometimes extending the parent version
 * with {@code super.method()}.</p>
 */
public class Doctor extends Person implements Cloneable {

    private static final long serialVersionUID = 1L;

    private Specialization specialization;
    private double consultationFee;
    private int yearsOfExperience;
    private boolean available;

    /**
     * Creates a doctor with no email and no recorded experience. Chains to the full constructor.
     *
     * @param id              a positive ID
     * @param name            the full name, without "Dr."
     * @param age             the age, at least 23
     * @param phone           a 10-digit mobile number
     * @param specialization  the field
     * @param consultationFee the fee per consultation
     */
    public Doctor(int id, String name, int age, String phone, Specialization specialization, double consultationFee) {
        this(id, name, age, phone, null, specialization, consultationFee, 0);
    }

    /**
     * Creates a doctor. New doctors are available for appointments.
     *
     * @param id                a positive ID
     * @param name              the full name, without "Dr."
     * @param age               the age, at least 23
     * @param phone             a 10-digit mobile number
     * @param email             an email address, or {@code null}
     * @param specialization    the field
     * @param consultationFee   the fee per consultation
     * @param yearsOfExperience years of practice, at most (age - 23)
     */
    public Doctor(int id, String name, int age, String phone, String email,
                  Specialization specialization, double consultationFee, int yearsOfExperience) {
        super(id, name, age, phone, email);
        requireDoctorAge(age);
        this.specialization = Validator.requireNonNull(specialization, "specialization");
        this.consultationFee = Validator.validateFee(consultationFee);
        this.yearsOfExperience = Validator.validateExperience(yearsOfExperience, age);
        this.available = true;
    }

    private static void requireDoctorAge(int age) {
        if (age < Constants.MIN_DOCTOR_AGE) {
            throw new InvalidDataException("a doctor must be at least " + Constants.MIN_DOCTOR_AGE
                    + " years old, got " + age);
        }
    }

    /** {@return the field} */
    public Specialization getSpecialization() {
        return specialization;
    }

    /**
     * Sets the {@code specialization} value, after validating it.
     *
     * @param specialization the new field
     */
    public void setSpecialization(Specialization specialization) {
        this.specialization = Validator.requireNonNull(specialization, "specialization");
    }

    /** {@return the fee per consultation in rupees} */
    public double getConsultationFee() {
        return consultationFee;
    }

    /**
     * Changes the fee. Appointments already booked keep the fee they were booked with.
     *
     * @param consultationFee the new fee
     */
    public void setConsultationFee(double consultationFee) {
        this.consultationFee = Validator.validateFee(consultationFee);
    }

    /** {@return the years of practice} */
    public int getYearsOfExperience() {
        return yearsOfExperience;
    }

    /**
     * Sets the {@code yearsOfExperience} value, after validating it.
     *
     * @param yearsOfExperience the new years of practice
     */
    public void setYearsOfExperience(int yearsOfExperience) {
        this.yearsOfExperience = Validator.validateExperience(yearsOfExperience, getAge());
    }

    /** {@return true if new appointments can be booked with this doctor} */
    public boolean isAvailable() {
        return available;
    }

    /**
     * Opens or closes the doctor's diary for new bookings.
     *
     * @param available false stops new bookings; existing appointments stay
     */
    public void setAvailable(boolean available) {
        this.available = available;
    }

    /**
     * Adds the doctor rules to the parent's age check: at least 23, and old enough for the recorded
     * experience. Then calls {@code super.setAge(age)}.
     */
    @Override
    public void setAge(int age) {
        requireDoctorAge(age);
        Validator.validateExperience(yearsOfExperience, age);
        super.setAge(age);
    }

    @Override
    protected String getIdPrefix() {
        return "D";
    }

    @Override
    public String getRole() {
        return "Doctor";
    }

    @Override
    public String getDisplayName() {
        return "Dr. " + getName();
    }

    /** Extends the parent's fields with the specialization, so "cardiology" finds cardiologists. */
    @Override
    public List<String> getSearchableFields() {
        List<String> fields = super.getSearchableFields();
        fields.add(specialization.getDisplayName());
        fields.add(specialization.name());
        return fields;
    }

    @Override
    public String getSummary() {
        return String.format("%-6s %-24s %-17s %s %8.2f  %2d yrs exp  %s",
                getDisplayId(), getDisplayName(), specialization.getDisplayName(), Constants.CURRENCY,
                consultationFee, yearsOfExperience, available ? "available" : "NOT AVAILABLE");
    }

    /**
     * Returns a copy. Every field is a primitive, a String or an enum, all of which are immutable or
     * copied by value, so the copy from {@code Object.clone()} is already fully independent.
     *
     * @return an independent copy with the same ID
     */
    @Override
    public Doctor clone() {
        try {
            return (Doctor) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError("Doctor implements Cloneable", e);
        }
    }
}

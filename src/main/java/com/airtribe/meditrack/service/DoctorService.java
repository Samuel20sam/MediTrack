package com.airtribe.meditrack.service;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Create, read, update and delete doctors, with sorting, filtering and keyword search.
 *
 * <p>Doctors are sorted with {@link Comparator}s built from method references, while patients use
 * {@code Comparable}. A {@code Comparator} lets the same class be sorted in several ways.</p>
 */
public class DoctorService {

    /** Specialization (enum order), then name. */
    public static final Comparator<Doctor> BY_SPECIALIZATION =
            Comparator.comparing(Doctor::getSpecialization).thenComparing(Doctor::getName, String.CASE_INSENSITIVE_ORDER);

    /** Cheapest first, then name. */
    public static final Comparator<Doctor> BY_FEE =
            Comparator.comparingDouble(Doctor::getConsultationFee).thenComparing(Doctor::getName, String.CASE_INSENSITIVE_ORDER);

    private final DataStore<Doctor> doctors;
    private final DataStore<Appointment> appointments;
    private final IdGenerator ids;

    /**
     * Creates the service.
     *
     * @param doctors      where doctors are stored
     * @param appointments read to stop deleting a doctor who has appointments
     * @param ids          hands out doctor IDs
     */
    public DoctorService(DataStore<Doctor> doctors, DataStore<Appointment> appointments, IdGenerator ids) {
        this.doctors = doctors;
        this.appointments = appointments;
        this.ids = ids;
    }

    /**
     * Adds a doctor.
     *
     * @param name              the full name, without "Dr."
     * @param age               the age, at least 23
     * @param phone             a 10-digit mobile number
     * @param email             an email address, or {@code null}
     * @param specialization    the field
     * @param consultationFee   the fee per consultation
     * @param yearsOfExperience years of practice
     * @return the stored doctor with its new ID
     */
    public Doctor addDoctor(String name, int age, String phone, String email, Specialization specialization,
                            double consultationFee, int yearsOfExperience) {
        // Check every field before taking an ID, so a rejected doctor does not use up a number.
        Validator.validateName(name, "name");
        Validator.requireRange(age, Constants.MIN_DOCTOR_AGE, Constants.MAX_AGE, "doctor age");
        Validator.validatePhone(phone);
        Validator.validateEmail(email);
        Validator.requireNonNull(specialization, "specialization");
        Validator.validateFee(consultationFee);
        Validator.validateExperience(yearsOfExperience, age);
        Doctor doctor = new Doctor(ids.next(IdGenerator.IdType.DOCTOR), name, age, phone, email, specialization,
                consultationFee, yearsOfExperience);
        doctors.add(doctor);
        return doctor;
    }

    /**
     * {@return the doctor, or an empty Optional}
     *
     * @param id the doctor ID
     */
    public Optional<Doctor> findDoctor(int id) {
        return doctors.findById(id);
    }

    /**
     * Returns the doctor or throws if the ID is unknown.
     *
     * @param id the doctor ID
     * @return the doctor
     */
    public Doctor getDoctor(int id) {
        return doctors.findById(id).orElseThrow(() -> new InvalidDataException("No doctor with ID D" + id));
    }

    /** {@return all doctors, by specialization and then name} */
    public List<Doctor> listDoctors() {
        return sorted(BY_SPECIALIZATION);
    }

    /**
     * Returns all doctors in the given order.
     *
     * @param order the comparator, for example {@link #BY_FEE}
     * @return a new sorted list
     */
    public List<Doctor> sorted(Comparator<Doctor> order) {
        List<Doctor> all = doctors.findAll();
        all.sort(order);
        return all;
    }

    /**
     * Doctors of one specialization, cheapest first (a stream filter).
     *
     * @param specialization the field
     * @return the matching doctors
     */
    public List<Doctor> filterBySpecialization(Specialization specialization) {
        Validator.requireNonNull(specialization, "specialization");
        return doctors.findAll().stream()
                .filter(doctor -> doctor.getSpecialization() == specialization)
                .sorted(BY_FEE)
                .collect(Collectors.toList());
    }

    /** {@return doctors who accept new appointments, by specialization and then name} */
    public List<Doctor> availableDoctors() {
        return doctors.findAll().stream()
                .filter(Doctor::isAvailable)
                .sorted(BY_SPECIALIZATION)
                .collect(Collectors.toList());
    }

    /**
     * Keyword search over name, phone, email and specialization. Every word must match, so
     * "cardio mehta" finds Dr. Mehta in Cardiology.
     *
     * @param query one or more words
     * @return matching doctors, by specialization and then name
     */
    public List<Doctor> searchDoctors(String query) {
        String[] words = Validator.requireText(query, "search text").split("\\s+");
        return doctors.findAll().stream()
                .filter(doctor -> doctor.matchesAll(words))
                .sorted(BY_SPECIALIZATION)
                .collect(Collectors.toList());
    }

    /**
     * Updates a doctor. A {@code null} argument keeps the current value; an empty email removes it.
     * All new values are validated before anything changes.
     *
     * @param id                the doctor ID
     * @param phone             the new phone, or {@code null}
     * @param email             the new email, {@code ""} to remove it, or {@code null} to keep it
     * @param consultationFee   the new fee, or {@code null}
     * @param yearsOfExperience the new years of practice, or {@code null}
     * @param available         the new availability, or {@code null}
     * @return the updated doctor
     */
    public Doctor updateDoctor(int id, String phone, String email, Double consultationFee,
                               Integer yearsOfExperience, Boolean available) {
        Doctor doctor = getDoctor(id);
        String newPhone = phone == null ? doctor.getPhone() : Validator.validatePhone(phone);
        String newEmail = email == null ? doctor.getEmail() : Validator.validateEmail(email);
        double newFee = consultationFee == null ? doctor.getConsultationFee() : Validator.validateFee(consultationFee);
        int newYears = yearsOfExperience == null ? doctor.getYearsOfExperience()
                : Validator.validateExperience(yearsOfExperience, doctor.getAge());
        doctor.setPhone(newPhone);
        doctor.setEmail(newEmail);
        doctor.setConsultationFee(newFee);
        doctor.setYearsOfExperience(newYears);
        if (available != null) {
            doctor.setAvailable(available);
        }
        return doctor;
    }

    /**
     * Deletes a doctor. Not allowed while any appointment refers to them; mark the doctor as not
     * available instead.
     *
     * @param id the doctor ID
     * @return the deleted doctor
     */
    public Doctor deleteDoctor(int id) {
        Doctor doctor = getDoctor(id);
        int count = appointments.findAll(a -> a.getDoctor().getId() == id).size();
        if (count > 0) {
            throw new InvalidDataException(doctor.getDisplayName() + " has " + count
                    + " appointment(s) on record and cannot be deleted; mark them as not available instead");
        }
        doctors.remove(id);
        return doctor;
    }

    /** {@return the number of doctors} */
    public int count() {
        return doctors.size();
    }
}

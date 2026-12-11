package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.EmergencyContact;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Create, read, update and delete patients, and search them.
 *
 * <p><b>Overloading:</b> {@code searchPatient} has four versions. The compiler picks one from the
 * argument types: an {@code int} ID, a {@code String} name, two {@code int}s for an age range, or a
 * {@link Predicate} for any custom rule. (Age uses a range because {@code searchPatient(int)} is
 * already the ID search; an exact age is a range with min = max.)</p>
 */
public class PatientService {

    private final DataStore<Patient> patients;
    private final DataStore<Appointment> appointments;
    private final IdGenerator ids;

    /**
     * Creates the service.
     *
     * @param patients     where patients are stored
     * @param appointments read to stop deleting a patient who has appointments
     * @param ids          hands out patient IDs
     */
    public PatientService(DataStore<Patient> patients, DataStore<Appointment> appointments, IdGenerator ids) {
        this.patients = patients;
        this.appointments = appointments;
        this.ids = ids;
    }

    /**
     * Registers a patient without an email address.
     *
     * @param name  the full name
     * @param age   the age in years
     * @param phone a 10-digit mobile number
     * @return the stored patient with its new ID
     */
    public Patient registerPatient(String name, int age, String phone) {
        return registerPatient(name, age, phone, null);
    }

    /**
     * Registers a patient.
     *
     * @param name  the full name
     * @param age   the age in years
     * @param phone a 10-digit mobile number
     * @param email an email address, or {@code null}
     * @return the stored patient with its new ID
     */
    public Patient registerPatient(String name, int age, String phone, String email) {
        // Check every field before taking an ID, so a rejected patient does not use up a number.
        String cleanName = Validator.validateName(name, "name");
        Validator.validateAge(age);
        String cleanPhone = Validator.validatePhone(phone);
        String cleanEmail = Validator.validateEmail(email);
        Patient patient = new Patient(ids.next(IdGenerator.IdType.PATIENT), cleanName, age, cleanPhone, cleanEmail);
        patients.add(patient);
        return patient;
    }

    /**
     * Search by ID.
     *
     * @param id the patient ID
     * @return the patient, or an empty Optional
     */
    public Optional<Patient> searchPatient(int id) {
        return patients.findById(id);
    }

    /**
     * Search by name: every patient whose name contains the text, ignoring case.
     *
     * @param name the name or part of it
     * @return matching patients sorted by name
     */
    public List<Patient> searchPatient(String name) {
        String wanted = Validator.requireText(name, "name").toLowerCase(Locale.ROOT);
        return searchPatient(patient -> patient.getName().toLowerCase(Locale.ROOT).contains(wanted));
    }

    /**
     * Search by age: every patient aged {@code minAge} to {@code maxAge}, both included.
     *
     * @param minAge the youngest age
     * @param maxAge the oldest age
     * @return matching patients sorted by name
     */
    public List<Patient> searchPatient(int minAge, int maxAge) {
        Validator.validateAge(minAge);
        Validator.validateAge(maxAge);
        if (minAge > maxAge) {
            throw new InvalidDataException("minimum age " + minAge + " is greater than maximum age " + maxAge);
        }
        return searchPatient(patient -> patient.getAge() >= minAge && patient.getAge() <= maxAge);
    }

    /**
     * Search with any rule, given as a lambda, for example {@code p -> p.hasInsurance()}.
     *
     * @param condition the rule
     * @return matching patients sorted by name
     */
    public List<Patient> searchPatient(Predicate<Patient> condition) {
        return patients.findAll().stream()
                .filter(condition)
                .sorted()                       // natural order: Patient implements Comparable
                .collect(Collectors.toList());
    }

    /**
     * Returns the patient or throws if the ID is unknown.
     *
     * @param id the patient ID
     * @return the patient
     */
    public Patient getPatient(int id) {
        return patients.findById(id)
                .orElseThrow(() -> new InvalidDataException("No patient with ID P" + id));
    }

    /** {@return all patients sorted by name} */
    public List<Patient> listPatients() {
        List<Patient> all = patients.findAll();
        Collections.sort(all);
        return all;
    }

    /**
     * Updates the main details. A {@code null} argument keeps the current value; an empty email removes
     * it. All new values are validated before anything changes, so a bad value leaves the patient as it
     * was.
     *
     * @param id    the patient ID
     * @param name  the new name, or {@code null}
     * @param age   the new age, or {@code null}
     * @param phone the new phone, or {@code null}
     * @param email the new email, {@code ""} to remove it, or {@code null} to keep it
     * @return the updated patient
     */
    public Patient updatePatient(int id, String name, Integer age, String phone, String email) {
        Patient patient = getPatient(id);
        String newName = name == null ? patient.getName() : Validator.validateName(name, "name");
        int newAge = age == null ? patient.getAge() : Validator.validateAge(age);
        String newPhone = phone == null ? patient.getPhone() : Validator.validatePhone(phone);
        String newEmail = email == null ? patient.getEmail() : Validator.validateEmail(email);
        patient.setName(newName);
        patient.setAge(newAge);
        patient.setPhone(newPhone);
        patient.setEmail(newEmail);
        return patient;
    }

    /**
     * Sets or removes the insurance policy.
     *
     * @param id     the patient ID
     * @param policy the policy number; blank removes it
     * @return the updated patient
     */
    public Patient updateInsurance(int id, String policy) {
        Patient patient = getPatient(id);
        patient.setInsurancePolicyNumber(policy);
        return patient;
    }

    /**
     * Replaces the allergies.
     *
     * @param id        the patient ID
     * @param allergies the new list; empty clears it
     * @return the updated patient
     */
    public Patient updateAllergies(int id, List<String> allergies) {
        Patient patient = getPatient(id);
        patient.setAllergies(allergies);
        return patient;
    }

    /**
     * Sets or removes the emergency contact.
     *
     * @param id      the patient ID
     * @param contact the contact, or {@code null} to remove it
     * @return the updated patient
     */
    public Patient updateEmergencyContact(int id, EmergencyContact contact) {
        Patient patient = getPatient(id);
        patient.setEmergencyContact(contact);
        return patient;
    }

    /**
     * Deletes a patient. Not allowed while any appointment refers to them, so the appointment history
     * always points to a real patient.
     *
     * @param id the patient ID
     * @return the deleted patient
     */
    public Patient deletePatient(int id) {
        Patient patient = getPatient(id);
        int count = appointments.findAll(a -> a.getPatient().getId() == id).size();
        if (count > 0) {
            throw new InvalidDataException(patient.getName() + " has " + count
                    + " appointment(s) on record and cannot be deleted");
        }
        patients.remove(id);
        return patient;
    }

    /** {@return the number of patients} */
    public int count() {
        return patients.size();
    }
}

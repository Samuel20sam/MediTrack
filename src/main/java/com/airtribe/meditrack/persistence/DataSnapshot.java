package com.airtribe.meditrack.persistence;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything MediTrack holds, in one object that Java serialization writes to a single binary file.
 *
 * <p>Serialization keeps the object graph: an appointment and the patient list point to the <i>same</i>
 * patient object after reading, just as before writing. That is the main difference from the CSV
 * files, which store IDs and have to link the objects again.</p>
 */
public final class DataSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    // ArrayList (not List) so the compiler can see every field is serializable.
    private final ArrayList<Doctor> doctors;
    private final ArrayList<Patient> patients;
    private final ArrayList<Appointment> appointments;
    private final ArrayList<Bill> bills;
    private final LocalDateTime savedAt;

    /**
     * Creates the snapshot. The lists are copied.
     *
     * @param doctors      all doctors
     * @param patients     all patients
     * @param appointments all appointments
     * @param bills        all bills
     */
    public DataSnapshot(List<Doctor> doctors, List<Patient> patients, List<Appointment> appointments, List<Bill> bills) {
        this.doctors = new ArrayList<>(doctors);
        this.patients = new ArrayList<>(patients);
        this.appointments = new ArrayList<>(appointments);
        this.bills = new ArrayList<>(bills);
        this.savedAt = LocalDateTime.now();
    }

    /** {@return the doctors (read-only)} */
    public List<Doctor> getDoctors() {
        return Collections.unmodifiableList(doctors);
    }

    /** {@return the patients (read-only)} */
    public List<Patient> getPatients() {
        return Collections.unmodifiableList(patients);
    }

    /** {@return the appointments (read-only)} */
    public List<Appointment> getAppointments() {
        return Collections.unmodifiableList(appointments);
    }

    /** {@return the bills (read-only)} */
    public List<Bill> getBills() {
        return Collections.unmodifiableList(bills);
    }

    /** {@return when the snapshot was made} */
    public LocalDateTime getSavedAt() {
        return savedAt;
    }
}

package com.airtribe.meditrack.service;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.MedicalEntity;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.persistence.AppointmentCsvMapper;
import com.airtribe.meditrack.persistence.BillCsvMapper;
import com.airtribe.meditrack.persistence.DataSnapshot;
import com.airtribe.meditrack.persistence.DoctorCsvMapper;
import com.airtribe.meditrack.persistence.PatientCsvMapper;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Saves and loads all data, in two formats:
 * <ul>
 *   <li><b>CSV</b>: four readable text files ({@code doctors.csv}, {@code patients.csv},
 *       {@code appointments.csv}, {@code bills.csv}) written with {@link CSVUtil};</li>
 *   <li><b>Java serialization</b>: one binary snapshot file written with {@link ObjectOutputStream}.</li>
 * </ul>
 *
 * <p>Loading is <b>all or nothing</b>: every file is read and checked first, and the stores are replaced
 * only when everything is valid. A bad line therefore never leaves the program with half-loaded data.</p>
 *
 * <p>Every stream is opened in {@code try-with-resources}, so it is closed even when reading fails.</p>
 */
public class PersistenceService {

    /**
     * How many objects of each kind were saved or loaded.
     *
     * @param doctors      number of doctors
     * @param patients     number of patients
     * @param appointments number of appointments
     * @param bills        number of bills
     */
    public record DataCounts(int doctors, int patients, int appointments, int bills) {
        @Override
        public String toString() {
            return doctors + " doctors, " + patients + " patients, " + appointments + " appointments, "
                    + bills + " bills";
        }
    }

    private final DataStore<Doctor> doctors;
    private final DataStore<Patient> patients;
    private final DataStore<Appointment> appointments;
    private final DataStore<Bill> bills;
    private final IdGenerator ids;

    /**
     * Creates the service.
     *
     * @param doctors      the doctor store
     * @param patients     the patient store
     * @param appointments the appointment store
     * @param bills        the bill store
     * @param ids          moved past the highest loaded IDs after a load
     */
    public PersistenceService(DataStore<Doctor> doctors, DataStore<Patient> patients,
                              DataStore<Appointment> appointments, DataStore<Bill> bills, IdGenerator ids) {
        this.doctors = doctors;
        this.patients = patients;
        this.appointments = appointments;
        this.bills = bills;
        this.ids = ids;
    }

    /** {@return the current number of objects of each kind} */
    public DataCounts currentCounts() {
        return new DataCounts(doctors.size(), patients.size(), appointments.size(), bills.size());
    }

    /** {@return true if nothing is stored} */
    public boolean isEmpty() {
        return doctors.isEmpty() && patients.isEmpty() && appointments.isEmpty() && bills.isEmpty();
    }

    // ------------------------------------------------------------------ CSV

    /**
     * Writes the four CSV files into a folder, creating it if needed.
     *
     * @param directory the folder
     * @return what was written
     * @throws IOException if a file cannot be written
     */
    public DataCounts saveCsv(Path directory) throws IOException {
        List<Doctor> doctorList = doctors.findAll();
        List<Patient> patientList = patients.findAll();
        List<Appointment> appointmentList = appointments.findAll();
        List<Bill> billList = bills.findAll();
        CSVUtil.writeLines(directory.resolve(Constants.DOCTORS_FILE), new DoctorCsvMapper().toLines(doctorList));
        CSVUtil.writeLines(directory.resolve(Constants.PATIENTS_FILE), new PatientCsvMapper().toLines(patientList));
        CSVUtil.writeLines(directory.resolve(Constants.APPOINTMENTS_FILE),
                new AppointmentCsvMapper(Map.of(), Map.of()).toLines(appointmentList));
        CSVUtil.writeLines(directory.resolve(Constants.BILLS_FILE), new BillCsvMapper(Map.of()).toLines(billList));
        return new DataCounts(doctorList.size(), patientList.size(), appointmentList.size(), billList.size());
    }

    /**
     * Reads the four CSV files from a folder and replaces all current data. A missing file counts as
     * empty, but at least one file must exist.
     *
     * @param directory the folder
     * @return what was loaded
     * @throws IOException          if the folder or a file cannot be read
     * @throws InvalidDataException if a line is invalid; nothing is changed in that case
     */
    public DataCounts loadCsv(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            throw new NoSuchFileException(directory.toAbsolutePath().toString(), null, "data folder not found");
        }
        if (!Files.isDirectory(directory)) {
            throw new NotDirectoryException(directory.toAbsolutePath().toString());
        }
        List<String> doctorLines = readIfPresent(directory.resolve(Constants.DOCTORS_FILE));
        List<String> patientLines = readIfPresent(directory.resolve(Constants.PATIENTS_FILE));
        List<String> appointmentLines = readIfPresent(directory.resolve(Constants.APPOINTMENTS_FILE));
        List<String> billLines = readIfPresent(directory.resolve(Constants.BILLS_FILE));
        if (doctorLines == null && patientLines == null && appointmentLines == null && billLines == null) {
            throw new NoSuchFileException(directory.toAbsolutePath().toString(), null, "no CSV files in this folder");
        }

        // Read in dependency order: appointments need patients and doctors, bills need appointments.
        List<Doctor> doctorList = new DoctorCsvMapper().fromLines(orEmpty(doctorLines), Constants.DOCTORS_FILE);
        List<Patient> patientList = new PatientCsvMapper().fromLines(orEmpty(patientLines), Constants.PATIENTS_FILE);
        List<Appointment> appointmentList = new AppointmentCsvMapper(byId(patientList), byId(doctorList))
                .fromLines(orEmpty(appointmentLines), Constants.APPOINTMENTS_FILE);
        List<Bill> billList = new BillCsvMapper(byId(appointmentList))
                .fromLines(orEmpty(billLines), Constants.BILLS_FILE);

        replaceAll(doctorList, patientList, appointmentList, billList);
        return currentCounts();
    }

    private static List<String> readIfPresent(Path file) throws IOException {
        return Files.exists(file) ? CSVUtil.readLines(file) : null;
    }

    private static List<String> orEmpty(List<String> lines) {
        return lines == null ? Collections.emptyList() : lines;
    }

    /** Builds an ID lookup table; rejects duplicate IDs. A generic method for any entity type. */
    private static <T extends MedicalEntity> Map<Integer, T> byId(List<T> items) {
        Map<Integer, T> map = new HashMap<>();
        for (T item : items) {
            if (map.put(item.getId(), item) != null) {
                throw new InvalidDataException("duplicate ID " + item.getDisplayId());
            }
        }
        return map;
    }

    // ------------------------------------------------------------------ Serialization

    /**
     * Writes everything into one binary file with Java serialization.
     *
     * @param file the snapshot file
     * @return what was written
     * @throws IOException if the file cannot be written
     */
    public DataCounts saveSnapshot(Path file) throws IOException {
        DataSnapshot snapshot = new DataSnapshot(doctors.findAll(), patients.findAll(),
                appointments.findAll(), bills.findAll());
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (OutputStream fileOut = Files.newOutputStream(file);
             ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(fileOut))) {
            out.writeObject(snapshot);
        }
        return new DataCounts(snapshot.getDoctors().size(), snapshot.getPatients().size(),
                snapshot.getAppointments().size(), snapshot.getBills().size());
    }

    /**
     * Reads a snapshot written by {@link #saveSnapshot(Path)} and replaces all current data.
     *
     * @param file the snapshot file
     * @return what was loaded
     * @throws IOException          if the file cannot be read
     * @throws InvalidDataException if the file is not a MediTrack snapshot; nothing is changed
     */
    public DataCounts loadSnapshot(Path file) throws IOException {
        Object object;
        try (InputStream fileIn = Files.newInputStream(file);
             ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(fileIn))) {
            object = in.readObject();
        } catch (ClassNotFoundException e) {
            throw new InvalidDataException(file + " was written by an incompatible version of MediTrack", e);
        }
        if (!(object instanceof DataSnapshot snapshot)) {
            throw new InvalidDataException(file + " is not a MediTrack snapshot");
        }
        replaceAll(snapshot.getDoctors(), snapshot.getPatients(), snapshot.getAppointments(), snapshot.getBills());
        return currentCounts();
    }

    // ------------------------------------------------------------------ Shared

    /** Replaces every store. Duplicate IDs are checked before anything changes. */
    private void replaceAll(List<Doctor> doctorList, List<Patient> patientList,
                            List<Appointment> appointmentList, List<Bill> billList) {
        byId(doctorList);
        byId(patientList);
        byId(appointmentList);
        byId(billList);
        doctors.replaceAll(doctorList);
        patients.replaceAll(patientList);
        appointments.replaceAll(appointmentList);
        bills.replaceAll(billList);
        ids.ensureAbove(IdGenerator.IdType.DOCTOR, doctors.maxId());
        ids.ensureAbove(IdGenerator.IdType.PATIENT, patients.maxId());
        ids.ensureAbove(IdGenerator.IdType.APPOINTMENT, appointments.maxId());
        ids.ensureAbove(IdGenerator.IdType.BILL, bills.maxId());
    }
}

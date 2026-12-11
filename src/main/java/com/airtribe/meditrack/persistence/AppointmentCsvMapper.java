package com.airtribe.meditrack.persistence;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.AppointmentType;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;

import java.util.Map;

/**
 * Reads and writes {@code appointments.csv}. The file stores patient and doctor IDs; when reading,
 * they are turned back into the real objects, so the patients and doctors must be read first.
 */
public class AppointmentCsvMapper extends CsvMapper<Appointment> {

    private final Map<Integer, Patient> patientsById;
    private final Map<Integer, Doctor> doctorsById;

    /**
     * Creates the mapper.
     *
     * @param patientsById the patients already read, by ID
     * @param doctorsById  the doctors already read, by ID
     */
    public AppointmentCsvMapper(Map<Integer, Patient> patientsById, Map<Integer, Doctor> doctorsById) {
        this.patientsById = patientsById;
        this.doctorsById = doctorsById;
    }

    @Override
    protected String[] header() {
        return new String[] {"id", "patientId", "doctorId", "dateTime", "type", "status", "consultationFee", "reason"};
    }

    @Override
    protected String[] toFields(Appointment appointment) {
        return new String[] {
                String.valueOf(appointment.getId()),
                String.valueOf(appointment.getPatient().getId()),
                String.valueOf(appointment.getDoctor().getId()),
                DateUtil.formatDateTime(appointment.getDateTime()),
                appointment.getType().name(),
                appointment.getStatus().name(),
                String.valueOf(appointment.getConsultationFee()),
                appointment.getReason()
        };
    }

    @Override
    protected Appointment fromFields(String[] f) {
        int patientId = Validator.parseInt(f[1], "patientId");
        int doctorId = Validator.parseInt(f[2], "doctorId");
        Patient patient = patientsById.get(patientId);
        if (patient == null) {
            throw new InvalidDataException("no patient with ID P" + patientId);
        }
        Doctor doctor = doctorsById.get(doctorId);
        if (doctor == null) {
            throw new InvalidDataException("no doctor with ID D" + doctorId);
        }
        return new Appointment(
                Validator.parseInt(f[0], "id"),
                patient,
                doctor,
                DateUtil.parseDateTime(f[3]),
                Validator.parseEnum(AppointmentType.class, f[4], "type"),
                f[7],
                Validator.parseDouble(f[6], "consultationFee"),
                Validator.parseEnum(AppointmentStatus.class, f[5], "status"));
    }
}

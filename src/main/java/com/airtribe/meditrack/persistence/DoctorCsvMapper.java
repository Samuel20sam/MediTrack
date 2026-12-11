package com.airtribe.meditrack.persistence;

import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.util.Validator;

/** Reads and writes {@code doctors.csv}. */
public class DoctorCsvMapper extends CsvMapper<Doctor> {

    /** Creates the mapper. */
    public DoctorCsvMapper() {
    }

    @Override
    protected String[] header() {
        return new String[] {"id", "name", "age", "phone", "email", "specialization", "consultationFee",
                "yearsOfExperience", "available"};
    }

    @Override
    protected String[] toFields(Doctor doctor) {
        return new String[] {
                String.valueOf(doctor.getId()),
                doctor.getName(),
                String.valueOf(doctor.getAge()),
                doctor.getPhone(),
                nullToEmpty(doctor.getEmail()),
                doctor.getSpecialization().name(),
                String.valueOf(doctor.getConsultationFee()),
                String.valueOf(doctor.getYearsOfExperience()),
                String.valueOf(doctor.isAvailable())
        };
    }

    @Override
    protected Doctor fromFields(String[] f) {
        Doctor doctor = new Doctor(
                Validator.parseInt(f[0], "id"),
                f[1],
                Validator.parseInt(f[2], "age"),
                f[3],
                emptyToNull(f[4]),
                Validator.parseEnum(Specialization.class, f[5], "specialization"),
                Validator.parseDouble(f[6], "consultationFee"),
                Validator.parseInt(f[7], "yearsOfExperience"));
        doctor.setAvailable(Validator.parseBoolean(f[8], "available"));
        return doctor;
    }
}

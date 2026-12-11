package com.airtribe.meditrack.persistence;

import com.airtribe.meditrack.entity.EmergencyContact;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.Validator;

/**
 * Reads and writes {@code patients.csv}. The allergies share one column, separated by {@code ;}. The
 * emergency contact takes three columns, all empty when there is none.
 */
public class PatientCsvMapper extends CsvMapper<Patient> {

    /** Creates the mapper. */
    public PatientCsvMapper() {
    }

    @Override
    protected String[] header() {
        return new String[] {"id", "name", "age", "phone", "email", "insurancePolicy", "allergies",
                "contactName", "contactRelation", "contactPhone"};
    }

    @Override
    protected String[] toFields(Patient patient) {
        EmergencyContact contact = patient.getEmergencyContact();
        return new String[] {
                String.valueOf(patient.getId()),
                patient.getName(),
                String.valueOf(patient.getAge()),
                patient.getPhone(),
                nullToEmpty(patient.getEmail()),
                nullToEmpty(patient.getInsurancePolicyNumber()),
                CSVUtil.joinList(patient.getAllergies()),
                contact == null ? "" : contact.getName(),
                contact == null ? "" : nullToEmpty(contact.getRelation()),
                contact == null ? "" : contact.getPhone()
        };
    }

    @Override
    protected Patient fromFields(String[] f) {
        Patient patient = new Patient(
                Validator.parseInt(f[0], "id"),
                f[1],
                Validator.parseInt(f[2], "age"),
                f[3],
                emptyToNull(f[4]));
        patient.setInsurancePolicyNumber(emptyToNull(f[5]));
        patient.setAllergies(CSVUtil.splitList(f[6]));
        if (!f[7].isEmpty() || !f[9].isEmpty()) {
            patient.setEmergencyContact(new EmergencyContact(f[7], emptyToNull(f[8]), f[9]));
        }
        return patient;
    }
}

package com.airtribe.meditrack;

import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.billing.SeniorCitizenBillingStrategy;
import com.airtribe.meditrack.config.AppConfig;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.AppointmentType;
import com.airtribe.meditrack.entity.BillSummary;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.EmergencyContact;
import com.airtribe.meditrack.entity.MedicalEntity;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Person;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.interfaces.Payable;

import java.io.PrintStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Menu option 8: shows the core Java ideas of the project on small sample objects, so each one can be
 * seen working in a few lines of output. The sample objects use IDs 1 to 8 and are never stored, so
 * they do not touch the clinic's data or its ID counters.
 */
public final class ConceptsDemo {

    private ConceptsDemo() {
    }

    /**
     * Runs every demonstration.
     *
     * @param out where to print
     */
    public static void run(PrintStream out) {
        Doctor doctor = new Doctor(1, "Meera Iyer", 45, "9876500001", "meera@meditrack.in",
                Specialization.CARDIOLOGY, 1000, 18);
        Patient patient = new Patient(2, "Rahul Verma", 67, "9876500002");
        LocalDateTime time = LocalDateTime.of(2027, 1, 4, 10, 0);
        Appointment consultation = new Appointment(3, patient, doctor, time, AppointmentType.CONSULTATION, "Chest pain");
        Appointment followUp = new Appointment(4, patient, doctor, time.plusDays(7), AppointmentType.FOLLOW_UP, "Review");
        Appointment emergency = new Appointment(5, patient, doctor, time.plusDays(1), AppointmentType.EMERGENCY, "Palpitations");

        heading(out, "1. Inheritance and dynamic dispatch");
        List<Person> people = List.of(doctor, patient);          // the variable type is Person
        for (Person person : people) {
            out.printf("  %-8s getRole() = %-8s getDisplayName() = %s%n",
                    person.getClass().getSimpleName(), person.getRole(), person.getDisplayName());
        }
        out.println("  Both calls go through a Person reference; the JVM runs the Doctor or Patient override.");

        heading(out, "2. Overridden generateBill() through the Payable interface");
        List<Payable> bills = List.of(
                BillFactory.createBill(6, consultation, BillFactory.standard()),
                BillFactory.createBill(7, followUp, BillFactory.standard()),
                BillFactory.createBill(8, emergency, BillFactory.standard()));
        for (Payable payable : bills) {
            BillSummary summary = payable.generateBill();
            out.printf("  %-13s -> %-12s subtotal %8.2f  tax %7.2f  total %8.2f%n",
                    payable.getClass().getSimpleName(), summary.getBillType(), summary.getSubtotal(),
                    summary.getTax(), summary.getTotal());
        }
        out.println("  Same call, three behaviours: BillFactory picked the class from the appointment type.");

        heading(out, "3. Deep copy vs shallow copy (Cloneable)");
        patient.addAllergy("Penicillin");
        patient.setEmergencyContact(new EmergencyContact("Anita Verma", "Daughter", "9876500003"));
        Patient shallow = patient.shallowCopy();
        Patient deep = patient.clone();
        shallow.addAllergy("Dust");                              // changes the list the original also uses
        deep.addAllergy("Pollen");                               // changes only the deep copy's own list
        deep.getEmergencyContact().setPhone("9876500099");       // changes only the deep copy's own contact
        out.println("  original allergies : " + patient.getAllergies() + "   <- 'Dust' leaked in through the shallow copy");
        out.println("  shallow allergies  : " + shallow.getAllergies());
        out.println("  deep allergies     : " + deep.getAllergies());
        out.println("  original contact   : " + patient.getEmergencyContact() + "   <- unchanged by the deep copy");
        out.println("  deep == original: " + (deep == patient) + ", deep.equals(original): " + deep.equals(patient)
                + " (same class and ID)");
        Appointment copy = consultation.clone();
        copy.getPatient().setName("Changed Name");
        out.println("  Appointment.clone() also clones its patient: original patient is still '"
                + consultation.getPatient().getName() + "'");

        heading(out, "4. Immutable BillSummary");
        BillSummary summary = bills.get(0).generateBill();
        try {
            summary.getLineItems().add(new BillSummary.LineItem("Extra charge", 1));
        } catch (UnsupportedOperationException e) {
            out.println("  getLineItems().add(...) threw UnsupportedOperationException: the list cannot change.");
        }
        out.println("  BillSummary is final, all fields are final, there are no setters: safe to share across threads.");

        heading(out, "5. Static vs instance members, static blocks, Singletons");
        out.println("  MedicalEntity.getObjectsCreated() (static, one shared counter): " + MedicalEntity.getObjectsCreated());
        out.println("  doctor.getId() and patient.getId() (instance, one per object): " + doctor.getId() + ", " + patient.getId());
        AppConfig config = AppConfig.getInstance();
        out.println("  AppConfig was built by its static block at " + config.getLoadedAt().withNano(0)
                + "; getInstance() == getInstance(): " + (config == AppConfig.getInstance()));

        heading(out, "6. Primitive types and casting");
        int age = patient.getAge();
        double decades = age / 10.0;                  // int widened to double automatically
        int wholeDecades = (int) decades;             // narrowing cast: the fraction is dropped
        long paise = Math.round(944.456 * 100);       // Math.round(double) returns a long
        double rupees = paise / 100.0;                // long widened to double
        char nextGrade = (char) ('A' + 2);            // char arithmetic gives an int; cast back to char
        byte overflow = (byte) 130;                   // 130 does not fit in a byte (-128..127): it wraps
        out.printf("  int %d / 10.0 = double %.1f; (int) %.1f = %d%n", age, decades, decades, wholeDecades);
        out.printf("  Math.round(944.456 * 100) = long %d; / 100.0 = double %.2f%n", paise, rupees);
        out.printf("  (char) ('A' + 2) = '%c'; (byte) 130 = %d%n", nextGrade, overflow);

        heading(out, "7. Enum state machine (AppointmentStatus)");
        for (AppointmentStatus from : AppointmentStatus.values()) {
            List<AppointmentStatus> allowed = new ArrayList<>();
            for (AppointmentStatus to : AppointmentStatus.values()) {
                if (from.canMoveTo(to)) {
                    allowed.add(to);
                }
            }
            out.printf("  %-9s -> %s%n", from, allowed.isEmpty() ? "(final)" : allowed);
        }

        heading(out, "8. Class loaders (see docs/JVM_Report.md)");
        out.println("  com.airtribe.meditrack.Main -> " + Main.class.getClassLoader().getName() + " class loader");
        out.println("  java.sql.Date               -> " + java.sql.Date.class.getClassLoader().getName() + " class loader");
        out.println("  java.lang.String            -> " + String.class.getClassLoader()
                + " (null means the bootstrap class loader)");
        out.println("  parent of the app loader    -> " + Main.class.getClassLoader().getParent().getName());

        heading(out, "9. Strategy applied to the same bill");
        BillSummary senior = BillFactory.createBill(6, consultation, new SeniorCitizenBillingStrategy()).generateBill();
        out.printf("  Standard plan total %.2f, Senior citizen plan total %.2f (patient is %d)%n",
                summary.getTotal(), senior.getTotal(), patient.getAge());
    }

    private static void heading(PrintStream out, String title) {
        out.println();
        out.println("-- " + title);
    }
}

package com.airtribe.meditrack;

import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.config.AppConfig;
import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.AppointmentType;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.EmergencyContact;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.notification.ConsoleNotificationObserver;
import com.airtribe.meditrack.service.AnalyticsService;
import com.airtribe.meditrack.service.AppointmentService;
import com.airtribe.meditrack.service.BillingService;
import com.airtribe.meditrack.service.DoctorService;
import com.airtribe.meditrack.service.PatientService;
import com.airtribe.meditrack.service.PersistenceService;
import com.airtribe.meditrack.util.AIHelper;
import com.airtribe.meditrack.util.ConsoleInput;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;

import java.io.IOException;
import java.io.PrintStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * Entry point: a menu-driven console for MediTrack.
 *
 * <p>{@code Main} only reads input, calls the services and prints results. Every business rule lives in
 * the services and entities, so the same rules apply to the menu, the CSV loader and the tests.</p>
 *
 * <p>Command-line options:</p>
 * <ul>
 *   <li>{@code --loadData}: load the CSV files from the data folder at start-up;</li>
 *   <li>{@code --echo-input}: print every answer after its question (for piped input);</li>
 *   <li>{@code --help}: print the usage.</li>
 * </ul>
 */
public final class Main {

    /**
     * One numbered menu entry.
     *
     * @param label  the text shown
     * @param action what it does
     */
    private record MenuItem(String label, Action action) {
    }

    /** A menu action. It may throw checked exceptions; {@link #perform(Action)} reports them. */
    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private static final int SUGGESTED_SLOTS = 5;

    private final ClinicContext clinic;
    private final ConsoleInput in;
    private final PrintStream out;
    private final AppConfig config = AppConfig.getInstance();

    private final PatientService patients;
    private final DoctorService doctors;
    private final AppointmentService appointments;
    private final BillingService billing;
    private final AnalyticsService analytics;
    private final PersistenceService persistence;

    /**
     * Creates the console application.
     *
     * @param clinic the services
     * @param in     where answers come from
     * @param out    where output goes
     */
    Main(ClinicContext clinic, ConsoleInput in, PrintStream out) {
        this.clinic = clinic;
        this.in = in;
        this.out = out;
        this.patients = clinic.getPatientService();
        this.doctors = clinic.getDoctorService();
        this.appointments = clinic.getAppointmentService();
        this.billing = clinic.getBillingService();
        this.analytics = clinic.getAnalyticsService();
        this.persistence = clinic.getPersistenceService();
    }

    /**
     * Starts MediTrack.
     *
     * @param args command-line options; see the class description
     */
    public static void main(String[] args) {
        boolean loadData = false;
        boolean echo = false;
        for (String arg : args) {
            switch (arg) {
                case "--loadData" -> loadData = true;
                case "--echo-input" -> echo = true;
                case "--help", "-h" -> {
                    printUsage(System.out);
                    return;
                }
                default -> {
                    System.err.println("Unknown option: " + arg);
                    printUsage(System.err);
                    System.exit(2);
                }
            }
        }
        Main app = new Main(new ClinicContext(), new ConsoleInput(System.in, System.out, echo), System.out);
        app.run(loadData);
    }

    private static void printUsage(PrintStream stream) {
        stream.println("Usage: java -cp out com.airtribe.meditrack.Main [options]");
        stream.println("  --loadData     load the saved CSV files from the data folder at start-up");
        stream.println("  --echo-input   print every answer after its question (useful with piped input)");
        stream.println("  --help         show this help");
        stream.println("System properties: -Dmeditrack.dataDir=<folder> (default: data)");
        stream.println("                   -Dmeditrack.clinicName=<name>");
    }

    /**
     * Runs the program until the user exits or the input ends.
     *
     * @param loadData true to load the CSV files first
     */
    void run(boolean loadData) {
        printBanner();
        appointments.addObserver(new ConsoleNotificationObserver(out));
        if (loadData) {
            perform(() -> {
                PersistenceService.DataCounts counts = persistence.loadCsv(config.getDataDirectory());
                out.println("Loaded " + counts + " from " + config.getDataDirectory() + "/");
            });
        } else {
            out.println("Starting with no data. Use option 7 to load saved data, or start with --loadData.");
        }
        clinic.getReminderService().checkUpcoming();
        clinic.getReminderService().start(Constants.REMINDER_CHECK_INTERVAL_MS);
        try {
            mainMenu();
        } catch (ConsoleInput.InputClosedException e) {
            out.println();
            out.println("Input ended.");
        } finally {
            clinic.getReminderService().stop();
        }
        out.println("Goodbye.");
    }

    private void printBanner() {
        out.println("==============================================================");
        out.printf(" %s %s - Clinic & Appointment Management%n", Constants.APP_NAME, Constants.APP_VERSION);
        out.printf(" %s | Java %s | %s%n", config.getClinicName(), System.getProperty("java.version"),
                DateUtil.display(appointments.now()));
        out.println("==============================================================");
    }

    // ================================================================== Menu helpers

    private void mainMenu() {
        List<MenuItem> items = List.of(
                new MenuItem("Patients", this::patientMenu),
                new MenuItem("Doctors", this::doctorMenu),
                new MenuItem("Appointments", this::appointmentMenu),
                new MenuItem("Billing", this::billingMenu),
                new MenuItem("Smart assistant (symptoms, free slots)", this::assistantMenu),
                new MenuItem("Reports and analytics", this::reportMenu),
                new MenuItem("Save and load data", this::dataMenu),
                new MenuItem("Java concepts demo", () -> ConceptsDemo.run(out)));
        while (true) {
            int choice = showMenu("MAIN MENU", items, "Exit");
            if (choice == 0) {
                if (confirmExit()) {
                    return;
                }
                continue;
            }
            perform(items.get(choice - 1).action());
        }
    }

    private void runMenu(String title, List<MenuItem> items) {
        while (true) {
            int choice = showMenu(title, items, "Back");
            if (choice == 0) {
                return;
            }
            perform(items.get(choice - 1).action());
        }
    }

    private int showMenu(String title, List<MenuItem> items, String zeroLabel) {
        printReminders();
        out.println();
        out.println("=== " + title + " ===");
        for (int i = 0; i < items.size(); i++) {
            out.printf("%2d. %s%n", i + 1, items.get(i).label());
        }
        out.printf("%2d. %s%n", 0, zeroLabel);
        return in.readInt("Choose an option: ", 0, items.size());
    }

    /** Runs an action and reports any error, so one failed action never ends the program. */
    private void perform(Action action) {
        try {
            action.run();
        } catch (ConsoleInput.InputClosedException e) {
            throw e;
        } catch (InvalidDataException | AppointmentNotFoundException e) {
            out.println("Error: " + e.getMessage());
        } catch (IOException e) {
            out.println("File error: " + e.getMessage());
        } catch (Exception e) {
            out.println("Unexpected error: " + e);
        }
    }

    private void printReminders() {
        for (String reminder : clinic.getReminderService().drainReminders()) {
            out.println("  [reminder] " + reminder);
        }
    }

    private boolean confirmExit() {
        if (!persistence.isEmpty() && in.readYesNo("Save data to " + config.getDataDirectory() + "/ before exiting? (y/n): ")) {
            perform(() -> {
                PersistenceService.DataCounts counts = persistence.saveCsv(config.getDataDirectory());
                out.println("Saved " + counts + ".");
            });
        }
        return true;
    }

    private <T> void printList(String header, List<T> items, String emptyMessage) {
        if (items.isEmpty()) {
            out.println(emptyMessage);
            return;
        }
        if (header != null) {
            out.println(header);
        }
        items.forEach(item -> out.println("  " + item));
        out.println("  (" + items.size() + " shown)");
    }

    // ================================================================== Patients

    private void patientMenu() {
        runMenu("PATIENTS", List.of(
                new MenuItem("Register a patient", this::registerPatient),
                new MenuItem("List all patients", this::listPatients),
                new MenuItem("Search by ID", this::searchPatientById),
                new MenuItem("Search by name", this::searchPatientByName),
                new MenuItem("Search by age range", this::searchPatientByAge),
                new MenuItem("Update a patient", this::updatePatient),
                new MenuItem("Delete a patient", this::deletePatient)));
    }

    private void registerPatient() {
        String name = in.readValid("Name: ", text -> Validator.validateName(text, "name"));
        int age = in.readValid("Age: ", text -> Validator.validateAge(Validator.parseInt(text, "age")));
        String phone = in.readValid("Mobile number (10 digits): ", Validator::validatePhone);
        String email = in.readOptional("Email (Enter to skip): ", Validator::validateEmail);
        String policy = in.readOptional("Insurance policy number (Enter if none): ", Validator::validatePolicyNumber);
        List<String> allergies = in.readValid("Allergies, separated by commas (Enter if none): ", Main::parseAllergies);
        EmergencyContact contact = in.readYesNo("Add an emergency contact? (y/n): ") ? readEmergencyContact() : null;

        Patient patient = patients.registerPatient(name, age, phone, email);
        patients.updateInsurance(patient.getId(), policy);
        patients.updateAllergies(patient.getId(), allergies);
        patients.updateEmergencyContact(patient.getId(), contact);
        out.println("Registered " + patient.getDisplayId() + ": " + patient.getName());
    }

    private EmergencyContact readEmergencyContact() {
        String name = in.readValid("  Contact name: ", text -> Validator.validateName(text, "contact name"));
        String relation = in.readLine("  Relation (Enter to skip): ");
        String phone = in.readValid("  Contact mobile number: ", Validator::validatePhone);
        return new EmergencyContact(name, relation, phone);
    }

    private static List<String> parseAllergies(String text) {
        List<String> allergies = new ArrayList<>();
        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                allergies.add(Validator.validateText(part, "allergy", Constants.MAX_ALLERGY_LENGTH));
            }
        }
        return allergies;
    }

    private void listPatients() {
        printList("Patients (sorted by name):", patients.listPatients(), "No patients yet.");
    }

    private void searchPatientById() {
        int id = in.readId("Patient ID (for example P1001): ");
        patients.searchPatient(id).ifPresentOrElse(this::printPatientDetails,
                () -> out.println("No patient with ID P" + id + "."));
    }

    private void printPatientDetails(Patient patient) {
        out.println("  " + patient.getSummary());
        out.println("  Email: " + (patient.getEmail() == null ? "-" : patient.getEmail())
                + " | Emergency contact: " + (patient.getEmergencyContact() == null ? "-" : patient.getEmergencyContact()));
        List<Appointment> history = appointments.getAppointmentsForPatient(patient.getId());
        printList("  Appointments:", history, "  No appointments.");
    }

    private void searchPatientByName() {
        String name = in.readRequired("Name or part of it: ");
        printList(null, patients.searchPatient(name), "No patient name contains '" + name + "'.");
    }

    private void searchPatientByAge() {
        int min = in.readInt("Minimum age: ", Constants.MIN_AGE, Constants.MAX_AGE);
        int max = in.readInt("Maximum age: ", min, Constants.MAX_AGE);
        printList(null, patients.searchPatient(min, max), "No patients aged " + min + " to " + max + ".");
    }

    private void updatePatient() {
        Patient patient = in.readValid("Patient ID: ", text -> patients.getPatient(ConsoleInput.parseId(text)));
        out.println("  " + patient.getSummary());
        out.println("Press Enter to keep a value. Type - to clear an optional value.");
        String name = in.readOptional("Name [" + patient.getName() + "]: ", text -> Validator.validateName(text, "name"));
        Integer age = in.readOptional("Age [" + patient.getAge() + "]: ",
                text -> Validator.validateAge(Validator.parseInt(text, "age")));
        String phone = in.readOptional("Mobile [" + patient.getPhone() + "]: ", Validator::validatePhone);
        String email = in.readOptional("Email [" + orDash(patient.getEmail()) + "]: ",
                text -> text.equals("-") ? "" : Validator.validateEmail(text));
        String policy = in.readOptional("Insurance policy [" + orDash(patient.getInsurancePolicyNumber()) + "]: ",
                text -> text.equals("-") ? "" : Validator.validatePolicyNumber(text));
        List<String> allergies = in.readOptional("Allergies " + patient.getAllergies() + ": ",
                text -> text.equals("-") ? List.of() : parseAllergies(text));

        patients.updatePatient(patient.getId(), name, age, phone, email);
        if (policy != null) {
            patients.updateInsurance(patient.getId(), policy);
        }
        if (allergies != null) {
            patients.updateAllergies(patient.getId(), allergies);
        }
        if (in.readYesNo("Change the emergency contact? (y/n): ")) {
            EmergencyContact contact = in.readYesNo("Remove it? (y/n): ") ? null : readEmergencyContact();
            patients.updateEmergencyContact(patient.getId(), contact);
        }
        out.println("Updated: " + patient.getSummary());
    }

    private void deletePatient() {
        Patient patient = in.readValid("Patient ID: ", text -> patients.getPatient(ConsoleInput.parseId(text)));
        out.println("  " + patient.getSummary());
        if (in.readYesNo("Delete this patient? (y/n): ")) {
            patients.deletePatient(patient.getId());
            out.println("Deleted " + patient.getDisplayId() + ".");
        }
    }

    // ================================================================== Doctors

    private void doctorMenu() {
        runMenu("DOCTORS", List.of(
                new MenuItem("Add a doctor", this::addDoctor),
                new MenuItem("List doctors by specialization", this::listDoctors),
                new MenuItem("List doctors by fee (cheapest first)", this::listDoctorsByFee),
                new MenuItem("Filter by specialization", this::filterDoctors),
                new MenuItem("Search doctors (name, phone, specialization)", this::searchDoctors),
                new MenuItem("Update a doctor", this::updateDoctor),
                new MenuItem("Delete a doctor", this::deleteDoctor)));
    }

    private void addDoctor() {
        String name = in.readValid("Name (without Dr.): ", text -> Validator.validateName(text, "name"));
        int age = in.readValid("Age: ", text -> Validator.requireRange(Validator.parseInt(text, "age"),
                Constants.MIN_DOCTOR_AGE, Constants.MAX_AGE, "doctor age"));
        String phone = in.readValid("Mobile number (10 digits): ", Validator::validatePhone);
        String email = in.readOptional("Email (Enter to skip): ", Validator::validateEmail);
        Specialization specialization = in.readChoice("Specialization", Specialization.values(),
                Specialization::getDisplayName);
        double fee = in.readValid("Consultation fee (" + Constants.CURRENCY + "): ",
                text -> Validator.validateFee(Validator.parseDouble(text, "fee")));
        int years = in.readValid("Years of experience: ",
                text -> Validator.validateExperience(Validator.parseInt(text, "experience"), age));
        Doctor doctor = doctors.addDoctor(name, age, phone, email, specialization, fee, years);
        out.println("Added " + doctor.getDisplayId() + ": " + doctor.getDisplayName());
    }

    private void listDoctors() {
        printList("Doctors (by specialization):", doctors.listDoctors(), "No doctors yet.");
    }

    private void listDoctorsByFee() {
        printList("Doctors (cheapest first):", doctors.sorted(DoctorService.BY_FEE), "No doctors yet.");
    }

    private void filterDoctors() {
        Specialization specialization = in.readChoice("Specialization", Specialization.values(),
                Specialization::getDisplayName);
        printList(null, doctors.filterBySpecialization(specialization),
                "No doctors in " + specialization.getDisplayName() + ".");
    }

    private void searchDoctors() {
        String query = in.readRequired("Search words (all must match): ");
        printList(null, doctors.searchDoctors(query), "No doctor matches '" + query + "'.");
    }

    private void updateDoctor() {
        Doctor doctor = in.readValid("Doctor ID: ", text -> doctors.getDoctor(ConsoleInput.parseId(text)));
        out.println("  " + doctor.getSummary());
        out.println("Press Enter to keep a value. Type - to clear the email.");
        String phone = in.readOptional("Mobile [" + doctor.getPhone() + "]: ", Validator::validatePhone);
        String email = in.readOptional("Email [" + orDash(doctor.getEmail()) + "]: ",
                text -> text.equals("-") ? "" : Validator.validateEmail(text));
        Double fee = in.readOptional("Consultation fee [" + doctor.getConsultationFee() + "]: ",
                text -> Validator.validateFee(Validator.parseDouble(text, "fee")));
        Integer years = in.readOptional("Years of experience [" + doctor.getYearsOfExperience() + "]: ",
                text -> Validator.validateExperience(Validator.parseInt(text, "experience"), doctor.getAge()));
        Boolean available = in.readOptional("Taking new appointments [" + (doctor.isAvailable() ? "y" : "n") + "] (y/n): ",
                ConsoleInput::parseYesNo);
        doctors.updateDoctor(doctor.getId(), phone, email, fee, years, available);
        out.println("Updated: " + doctor.getSummary());
    }

    private void deleteDoctor() {
        Doctor doctor = in.readValid("Doctor ID: ", text -> doctors.getDoctor(ConsoleInput.parseId(text)));
        out.println("  " + doctor.getSummary());
        if (in.readYesNo("Delete this doctor? (y/n): ")) {
            doctors.deleteDoctor(doctor.getId());
            out.println("Deleted " + doctor.getDisplayId() + ".");
        }
    }

    // ================================================================== Appointments

    private void appointmentMenu() {
        runMenu("APPOINTMENTS", List.of(
                new MenuItem("Book an appointment", () -> bookAppointment(null, null, null)),
                new MenuItem("List all appointments", this::listAppointments),
                new MenuItem("List upcoming appointments", this::listUpcoming),
                new MenuItem("Appointments of a patient", this::appointmentsOfPatient),
                new MenuItem("Appointments of a doctor", this::appointmentsOfDoctor),
                new MenuItem("View appointment details", this::viewAppointment),
                new MenuItem("Confirm an appointment", () -> changeStatus("Confirm", AppointmentStatus.CONFIRMED)),
                new MenuItem("Mark an appointment as completed", () -> changeStatus("Complete", AppointmentStatus.COMPLETED)),
                new MenuItem("Cancel an appointment", () -> changeStatus("Cancel", AppointmentStatus.CANCELLED)),
                new MenuItem("Remove cancelled appointments", this::removeCancelled)));
    }

    /**
     * Books an appointment. Any argument that is not {@code null} is used instead of asking, so the
     * smart assistant can hand over the doctor and the symptoms.
     */
    private void bookAppointment(Integer presetPatientId, Integer presetDoctorId, String presetReason) {
        Patient patient = presetPatientId != null ? patients.getPatient(presetPatientId)
                : in.readValid("Patient ID: ", text -> patients.getPatient(ConsoleInput.parseId(text)));
        Doctor doctor = presetDoctorId != null ? doctors.getDoctor(presetDoctorId)
                : in.readValid("Doctor ID: ", text -> requireAvailable(doctors.getDoctor(ConsoleInput.parseId(text))));
        requireAvailable(doctor);

        List<LocalDateTime> slots = appointments.suggestSlots(doctor.getId(), appointments.now().toLocalDate(), SUGGESTED_SLOTS);
        out.println("Next free slots for " + doctor.getDisplayName() + ":");
        for (int i = 0; i < slots.size(); i++) {
            out.printf("  %d. %s%n", i + 1, DateUtil.display(slots.get(i)));
        }
        LocalDateTime when = in.readValid("Pick a slot number, or type a date and time (yyyy-MM-dd HH:mm): ",
                text -> pickSlot(text, slots, doctor));
        AppointmentType type = in.readChoice("Type of visit", AppointmentType.values(), AppointmentType::getLabel);
        String reason = presetReason != null ? presetReason
                : in.readValid("Reason or symptoms: ", text -> Validator.validateText(text, "reason", Constants.MAX_TEXT_LENGTH));

        Appointment appointment = appointments.bookAppointment(patient.getId(), doctor.getId(), when, type, reason);
        out.println("Booked " + appointment.getDisplayId() + " (" + appointment.getStatus()
                + "). Confirm it from the Appointments menu.");
    }

    private static Doctor requireAvailable(Doctor doctor) {
        if (!doctor.isAvailable()) {
            throw new InvalidDataException(doctor.getDisplayName() + " is not taking new appointments");
        }
        return doctor;
    }

    private LocalDateTime pickSlot(String text, List<LocalDateTime> slots, Doctor doctor) {
        LocalDateTime when;
        if (text.matches("\\d{1,2}")) {
            int number = Integer.parseInt(text);
            if (number < 1 || number > slots.size()) {
                throw new InvalidDataException("Please choose a slot from 1 to " + slots.size() + ".");
            }
            when = slots.get(number - 1);
        } else {
            when = DateUtil.parseDateTime(text);
        }
        Validator.validateAppointmentTime(when, appointments.now());
        if (!appointments.isSlotFree(doctor.getId(), when)) {
            throw new InvalidDataException(doctor.getDisplayName() + " is already booked at " + DateUtil.display(when));
        }
        return when;
    }

    private void listAppointments() {
        printList("All appointments (earliest first):", appointments.listAppointments(), "No appointments yet.");
    }

    private void listUpcoming() {
        printList("Upcoming appointments:", appointments.getUpcomingAppointments(), "No upcoming appointments.");
    }

    private void appointmentsOfPatient() {
        int id = in.readValid("Patient ID: ", text -> patients.getPatient(ConsoleInput.parseId(text)).getId());
        printList(null, appointments.getAppointmentsForPatient(id), "No appointments for P" + id + ".");
    }

    private void appointmentsOfDoctor() {
        int id = in.readValid("Doctor ID: ", text -> doctors.getDoctor(ConsoleInput.parseId(text)).getId());
        printList(null, appointments.getAppointmentsForDoctor(id), "No appointments for D" + id + ".");
    }

    private void viewAppointment() throws AppointmentNotFoundException {
        Appointment appointment = appointments.getAppointment(in.readId("Appointment ID: "));
        out.println("  " + appointment.getSummary());
        out.println("  Reason: " + appointment.getReason());
        out.printf("  Fee agreed at booking: %s %.2f%n", Constants.CURRENCY, appointment.getConsultationFee());
        out.println("  Bill: " + billing.findBillForAppointment(appointment.getId())
                .map(Bill::getSummary).orElse("not billed"));
    }

    private void changeStatus(String verb, AppointmentStatus target) throws AppointmentNotFoundException {
        int id = in.readId(verb + " appointment ID: ");
        Appointment appointment = switch (target) {
            case CONFIRMED -> appointments.confirmAppointment(id);
            case COMPLETED -> appointments.completeAppointment(id);
            case CANCELLED -> appointments.cancelAppointment(id);
            default -> throw new IllegalArgumentException("Unsupported status " + target);
        };
        out.println(appointment.getDisplayId() + " is now " + appointment.getStatus() + ".");
        if (target == AppointmentStatus.COMPLETED) {
            out.println("It can now be billed from the Billing menu.");
        }
    }

    private void removeCancelled() {
        int removed = appointments.removeCancelledAppointments();
        out.println("Removed " + removed + " cancelled appointment(s).");
    }

    // ================================================================== Billing

    private void billingMenu() {
        runMenu("BILLING", List.of(
                new MenuItem("Generate a bill for a completed appointment", this::generateBill),
                new MenuItem("View a bill", this::viewBill),
                new MenuItem("List all bills", this::listBills),
                new MenuItem("Record a payment", this::markPaid)));
    }

    private void generateBill() throws AppointmentNotFoundException {
        Appointment appointment = appointments.getAppointment(in.readId("Appointment ID: "));
        out.println("  " + appointment.getSummary());
        List<BillingStrategy> plans = BillFactory.allStrategies();
        out.println("Billing plan:");
        out.println("  0. Best plan for this patient (chosen automatically)");
        for (int i = 0; i < plans.size(); i++) {
            out.printf("  %d. %s - for %s%n", i + 1, plans.get(i).getName(), plans.get(i).getEligibility());
        }
        int choice = in.readInt("Choose 0-" + plans.size() + ": ", 0, plans.size());
        Bill bill = choice == 0 ? billing.generateBill(appointment.getId())
                : billing.generateBill(appointment.getId(), plans.get(choice - 1));
        out.println(bill.generateBill().toPrintable());
    }

    private void viewBill() {
        Bill bill = billing.getBill(in.readId("Bill ID (for example B9001): "));
        out.println(bill.generateBill().toPrintable());
    }

    private void listBills() {
        printList("Bills:", billing.listBills(), "No bills yet.");
    }

    private void markPaid() {
        Bill bill = billing.markPaid(in.readId("Bill ID: "));
        out.printf("%s paid: %s %.2f%n", bill.getDisplayId(), Constants.CURRENCY, bill.generateBill().getTotal());
    }

    // ================================================================== Smart assistant

    private void assistantMenu() {
        runMenu("SMART ASSISTANT", List.of(
                new MenuItem("Find a doctor for symptoms", this::recommendDoctor),
                new MenuItem("Show free slots of a doctor", this::showFreeSlots),
                new MenuItem("Show the symptom keywords", this::showKeywords)));
    }

    private void recommendDoctor() {
        String symptoms = in.readValid("Describe the symptoms: ",
                text -> Validator.validateText(text, "symptoms", Constants.MAX_TEXT_LENGTH));
        Integer patientId = in.readOptional("Patient ID, to consider their age (Enter to skip): ",
                text -> patients.getPatient(ConsoleInput.parseId(text)).getId());
        int age = patientId == null ? -1 : patients.getPatient(patientId).getAge();

        AIHelper.DoctorSuggestion suggestion = AIHelper.suggestDoctors(symptoms, age, doctors.listDoctors());
        out.println("Ranking:");
        suggestion.ranking().stream().limit(3).forEach(r -> out.printf("  %-17s score %d  (%s)%n",
                r.specialization().getDisplayName(), r.score(), String.join(", ", r.reasons())));
        if (suggestion.doctors().isEmpty()) {
            out.println("No available doctor in " + suggestion.chosen().getDisplayName() + ". Please add one first.");
            return;
        }
        if (suggestion.fallback()) {
            out.println("No available doctor in the top specialization; showing " + suggestion.chosen().getDisplayName() + ".");
        }
        out.println("Recommended doctors (most experienced first):");
        List<Doctor> recommended = suggestion.doctors();
        for (int i = 0; i < recommended.size(); i++) {
            out.printf("  %d. %s%n", i + 1, recommended.get(i).getSummary());
        }
        if (in.readYesNo("Book an appointment with one of them? (y/n): ")) {
            int pick = recommended.size() == 1 ? 1 : in.readInt("Doctor number: ", 1, recommended.size());
            int pid = patientId != null ? patientId
                    : in.readValid("Patient ID: ", text -> patients.getPatient(ConsoleInput.parseId(text)).getId());
            bookAppointment(pid, recommended.get(pick - 1).getId(), symptoms);
        }
    }

    private void showFreeSlots() {
        Doctor doctor = in.readValid("Doctor ID: ", text -> doctors.getDoctor(ConsoleInput.parseId(text)));
        LocalDate from = in.readDate("From date yyyy-MM-dd (Enter for today): ", appointments.now().toLocalDate());
        List<LocalDateTime> slots = appointments.suggestSlots(doctor.getId(), from, 8);
        out.println("Free slots for " + doctor.getDisplayName() + ":");
        slots.forEach(slot -> out.println("  " + DateUtil.display(slot)));
        if (slots.isEmpty()) {
            out.println("  none in the next " + Constants.MAX_BOOKING_DAYS_AHEAD + " days");
        }
    }

    private void showKeywords() {
        AIHelper.keywordTable().forEach((specialization, words) ->
                out.printf("  %-17s %s%n", specialization.getDisplayName(), String.join(", ", words)));
        out.println("  Patients under " + Constants.CHILD_AGE_LIMIT + " also score " + Constants.CHILD_PEDIATRICS_BONUS
                + " points for Pediatrics.");
    }

    // ================================================================== Reports

    private void reportMenu() {
        runMenu("REPORTS", List.of(
                new MenuItem("Clinic overview", this::overview),
                new MenuItem("Doctors and average fee by specialization", this::specializationReport),
                new MenuItem("Appointments per doctor", this::appointmentsPerDoctor)));
    }

    private void overview() {
        out.printf("Doctors: %d | Patients: %d | Appointments: %d | Bills: %d%n",
                doctors.count(), patients.count(), appointments.count(), billing.count());
        out.println("Appointments by status: " + analytics.appointmentsByStatus());
        OptionalDouble averageFee = analytics.averageConsultationFee();
        out.println("Average consultation fee: "
                + (averageFee.isPresent() ? String.format("%s %.2f", Constants.CURRENCY, averageFee.getAsDouble()) : "-"));
        out.printf("Revenue (paid bills): %s %.2f | Outstanding (unpaid bills): %s %.2f%n",
                Constants.CURRENCY, analytics.totalRevenue(), Constants.CURRENCY, analytics.outstandingAmount());
        analytics.busiestDoctor().ifPresent(d -> out.println("Busiest doctor: " + d.getDisplayName()));
    }

    private void specializationReport() {
        Map<Specialization, Long> counts = analytics.doctorCountBySpecialization();
        Map<Specialization, Double> fees = analytics.averageFeeBySpecialization();
        if (counts.isEmpty()) {
            out.println("No doctors yet.");
            return;
        }
        out.printf("  %-17s %7s %12s%n", "Specialization", "Doctors", "Average fee");
        counts.forEach((specialization, count) -> out.printf("  %-17s %7d %12.2f%n",
                specialization.getDisplayName(), count, fees.get(specialization)));
    }

    private void appointmentsPerDoctor() {
        Map<Doctor, Long> perDoctor = analytics.appointmentsPerDoctor();
        if (perDoctor.isEmpty()) {
            out.println("No doctors yet.");
            return;
        }
        out.println("  Non-cancelled appointments per doctor (busiest first):");
        perDoctor.forEach((doctor, count) -> out.printf("  %-24s %-17s %3d%n",
                doctor.getDisplayName(), doctor.getSpecialization().getDisplayName(), count));
    }

    // ================================================================== Data

    private void dataMenu() {
        runMenu("SAVE AND LOAD", List.of(
                new MenuItem("Save to CSV files (" + config.getDataDirectory() + "/)", this::saveCsv),
                new MenuItem("Load from CSV files (replaces current data)", this::loadCsv),
                new MenuItem("Save a snapshot (Java serialization)", this::saveSnapshot),
                new MenuItem("Load a snapshot (replaces current data)", this::loadSnapshot)));
    }

    private void saveCsv() throws IOException {
        PersistenceService.DataCounts counts = persistence.saveCsv(config.getDataDirectory());
        out.println("Saved " + counts + " to " + config.getDataDirectory() + "/");
    }

    private void loadCsv() throws IOException {
        if (confirmReplace()) {
            PersistenceService.DataCounts counts = persistence.loadCsv(config.getDataDirectory());
            out.println("Loaded " + counts + " from " + config.getDataDirectory() + "/");
        }
    }

    private void saveSnapshot() throws IOException {
        PersistenceService.DataCounts counts = persistence.saveSnapshot(config.getSnapshotFile());
        out.println("Saved " + counts + " to " + config.getSnapshotFile());
    }

    private void loadSnapshot() throws IOException {
        if (confirmReplace()) {
            PersistenceService.DataCounts counts = persistence.loadSnapshot(config.getSnapshotFile());
            out.println("Loaded " + counts + " from " + config.getSnapshotFile());
        }
    }

    private boolean confirmReplace() {
        return persistence.isEmpty() || in.readYesNo("This replaces the current " + persistence.currentCounts()
                + ". Continue? (y/n): ");
    }

    private static String orDash(String value) {
        return value == null ? "-" : value;
    }
}

package com.airtribe.meditrack.test;

import com.airtribe.meditrack.ClinicContext;
import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.billing.InsuranceBillingStrategy;
import com.airtribe.meditrack.billing.SeniorCitizenBillingStrategy;
import com.airtribe.meditrack.config.AppConfig;
import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.AppointmentType;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.BillSummary;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.EmergencyBill;
import com.airtribe.meditrack.entity.EmergencyContact;
import com.airtribe.meditrack.entity.FollowUpBill;
import com.airtribe.meditrack.entity.MedicalEntity;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Person;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.interfaces.Payable;
import com.airtribe.meditrack.notification.ReminderService;
import com.airtribe.meditrack.service.AnalyticsService;
import com.airtribe.meditrack.service.AppointmentService;
import com.airtribe.meditrack.service.BillingService;
import com.airtribe.meditrack.service.DoctorService;
import com.airtribe.meditrack.service.PatientService;
import com.airtribe.meditrack.service.PersistenceService;
import com.airtribe.meditrack.util.AIHelper;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Manual tests without a test library. Each check prints PASS or FAIL; a summary follows, and the exit
 * code is 1 if anything failed.
 *
 * <p>"Now" is fixed at <b>Tuesday 1 December 2026, 08:00</b> with a {@link Clock}, so every date rule
 * gives the same answer on every day the tests are run. The tests need no network and write files only
 * to a temporary folder, which they delete.</p>
 *
 * <p>Run: {@code java -cp out com.airtribe.meditrack.test.TestRunner}</p>
 */
public final class TestRunner {

    /** Tuesday 1 December 2026, 08:00. */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 8, 0);
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    private static int passed;
    private static int failed;
    private static final List<String> FAILURES = new ArrayList<>();

    /** A test body that may throw anything. */
    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    /** A clinic with three doctors and four patients, and the ID counters reset. */
    private record Fixture(ClinicContext clinic, Doctor cardio, Doctor general, Doctor pediatric,
                           Patient young, Patient senior, Patient insured, Patient child) {
        PatientService patients() {
            return clinic.getPatientService();
        }

        DoctorService doctors() {
            return clinic.getDoctorService();
        }

        AppointmentService appointments() {
            return clinic.getAppointmentService();
        }

        BillingService billing() {
            return clinic.getBillingService();
        }
    }

    private TestRunner() {
    }

    /**
     * Runs every test group.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        long start = System.nanoTime();
        System.out.println("MediTrack TestRunner - \"now\" is fixed at " + DateUtil.display(NOW));

        section("1. Validator and DateUtil", TestRunner::testValidation);
        section("2. Encapsulation, inheritance and constructor chaining", TestRunner::testEncapsulationAndInheritance);
        section("3. Polymorphism, interfaces and overloading", TestRunner::testPolymorphism);
        section("4. Deep vs shallow copy", TestRunner::testCloning);
        section("5. Immutable BillSummary", TestRunner::testImmutability);
        section("6. Enums", TestRunner::testEnums);
        section("7. Generic DataStore<T> and iterators", TestRunner::testDataStore);
        section("8. Patient and doctor services (CRUD)", TestRunner::testPatientAndDoctorServices);
        section("9. Appointments", TestRunner::testAppointments);
        section("10. Billing (Factory + Strategy)", TestRunner::testBilling);
        section("11. Observer and TimerTask reminders", TestRunner::testObserverAndReminders);
        section("12. Smart assistant (AIHelper)", TestRunner::testAIHelper);
        section("13. Streams analytics", TestRunner::testAnalytics);
        section("14. Persistence: CSV and serialization", TestRunner::testPersistence);
        section("15. Concurrency", TestRunner::testConcurrency);
        section("16. Static members, static blocks and Singletons", TestRunner::testStaticAndSingletons);

        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println();
        System.out.println("==============================================================");
        System.out.printf("Result: %d passed, %d failed, %d total (%d ms)%n", passed, failed, passed + failed, millis);
        if (!FAILURES.isEmpty()) {
            System.out.println("Failures:");
            FAILURES.forEach(failure -> System.out.println("  - " + failure));
        }
        System.out.println("==============================================================");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ================================================================== Test groups

    private static void testValidation() {
        checkThrows("blank name is rejected", InvalidDataException.class, () -> Validator.validateName("   ", "name"));
        checkThrows("name with digits is rejected", InvalidDataException.class, () -> Validator.validateName("R2D2", "name"));
        checkEquals("name is trimmed and inner spaces collapsed", "Asha Rao", Validator.validateName("  Asha   Rao ", "name"));
        checkThrows("age 121 is rejected", InvalidDataException.class, () -> Validator.validateAge(121));
        checkEquals("phone with +91, spaces and a hyphen is normalised", "9876543210", Validator.validatePhone("+91 98765-43210"));
        checkThrows("phone starting with 5 is rejected", InvalidDataException.class, () -> Validator.validatePhone("5876543210"));
        checkThrows("9-digit phone is rejected", InvalidDataException.class, () -> Validator.validatePhone("987654321"));
        checkEquals("blank email means no email", null, Validator.validateEmail("  "));
        checkThrows("malformed email is rejected", InvalidDataException.class, () -> Validator.validateEmail("asha@"));
        InvalidDataException chained = checkThrows("non-numeric age is rejected", InvalidDataException.class,
                () -> Validator.parseInt("abc", "age"));
        check("the NumberFormatException is chained as the cause",
                chained != null && chained.getCause() instanceof NumberFormatException);
        checkThrows("fee below 100 is rejected", InvalidDataException.class, () -> Validator.validateFee(50));
        checkThrows("NaN fee is rejected", InvalidDataException.class, () -> Validator.validateFee(Double.NaN));
        checkThrows("experience above (age - 23) is rejected", InvalidDataException.class,
                () -> Validator.validateExperience(20, 40));
        checkEquals("parseEnum ignores case and accepts hyphens", AppointmentType.FOLLOW_UP,
                Validator.parseEnum(AppointmentType.class, "follow-up", "type"));
        InvalidDataException badEnum = checkThrows("unknown enum value is rejected", InvalidDataException.class,
                () -> Validator.parseEnum(AppointmentStatus.class, "DONE", "status"));
        check("the message lists the valid values", badEnum != null && badEnum.getMessage().contains("CONFIRMED"));

        checkThrows("2026-02-30 is not a real date", InvalidDataException.class, () -> DateUtil.parseDate("2026-02-30"));
        checkEquals("2028-02-29 is a real date (leap year)", LocalDate.of(2028, 2, 29), DateUtil.parseDate("2028-02-29"));
        checkEquals("a T between date and time is accepted", LocalDateTime.of(2026, 12, 2, 10, 30),
                DateUtil.parseDateTime("2026-12-02T10:30"));
        check("16:30 is the last slot and 17:00 is too late",
                DateUtil.isWithinWorkingHours(LocalTime.of(16, 30)) && !DateUtil.isWithinWorkingHours(LocalTime.of(17, 0)));
        check("08:30 is before opening", !DateUtil.isWithinWorkingHours(LocalTime.of(8, 30)));
        check("23:45 is rejected (its slot would end after midnight)", !DateUtil.isWithinWorkingHours(LocalTime.of(23, 45)));
        check("10:15 is not a slot start", !DateUtil.isOnSlotBoundary(LocalTime.of(10, 15)));
        checkEquals("a working day has 16 slots (09:00 to 16:30)", 16, DateUtil.dailySlots().size());
        check("Sunday is not a working day", !DateUtil.isWorkingDay(LocalDate.of(2026, 12, 6)));
    }

    private static void testEncapsulationAndInheritance() {
        Patient patient = new Patient(1, "Asha Rao", 30, "9876543210");
        checkEquals("the short constructor chains to the long one (email is null)", null, patient.getEmail());
        checkThrows("setAge(-1) is rejected", InvalidDataException.class, () -> patient.setAge(-1));
        checkEquals("the age is unchanged after a rejected setter", 30, patient.getAge());
        checkThrows("getAllergies() cannot be changed from outside", UnsupportedOperationException.class,
                () -> patient.getAllergies().add("Dust"));
        patient.addAllergy("Penicillin");
        patient.addAllergy("penicillin");
        checkEquals("a duplicate allergy (ignoring case) is not added", 1, patient.getAllergies().size());
        checkThrows("setAllergies with one blank entry is rejected", InvalidDataException.class,
                () -> patient.setAllergies(Arrays.asList("Dust", " ")));
        checkEquals("...and the allergies are unchanged", List.of("Penicillin"), patient.getAllergies());
        EmergencyContact contact = new EmergencyContact("Ravi Rao", "Brother", "9800000000");
        patient.setEmergencyContact(contact);
        contact.setPhone("9800000001");
        checkEquals("setEmergencyContact keeps a defensive copy", "9800000000", patient.getEmergencyContact().getPhone());

        Doctor doctor = new Doctor(2, "Vikram Mehta", 48, "9811111111", Specialization.CARDIOLOGY, 1000);
        check("the short Doctor constructor sets defaults through this(...)",
                doctor.getEmail() == null && doctor.getYearsOfExperience() == 0 && doctor.isAvailable());
        checkThrows("a 20-year-old doctor is rejected", InvalidDataException.class,
                () -> new Doctor(3, "Young Doctor", 20, "9811111112", Specialization.ENT, 500));
        checkThrows("Doctor.setAge adds the doctor rule to Person.setAge", InvalidDataException.class, () -> doctor.setAge(22));
        checkEquals("...and the age is unchanged", 48, doctor.getAge());
        check("a Doctor is a Person and a MedicalEntity", doctor instanceof Person && doctor instanceof MedicalEntity);
        checkThrows("ID 0 is rejected by MedicalEntity", InvalidDataException.class,
                () -> new Patient(0, "Asha Rao", 30, "9876543210"));
        checkEquals("display IDs carry a prefix", "P1 D2", patient.getDisplayId() + " " + doctor.getDisplayId());
    }

    private static void testPolymorphism() throws Exception {
        Fixture f = fixture();
        List<Person> people = List.of(f.cardio(), f.young());
        checkEquals("getRole() runs the subclass version through a Person reference", List.of("Doctor", "Patient"),
                people.stream().map(Person::getRole).collect(Collectors.toList()));
        checkEquals("Doctor overrides getDisplayName()", "Dr. Vikram Mehta", people.get(0).getDisplayName());
        check("Searchable: a doctor matches its specialization", f.cardio().matches("cardio"));
        check("Searchable: a patient does not match a specialization", !f.young().matches("cardio"));
        check("matchesAll needs every word", f.cardio().matchesAll("vikram", "cardiology")
                && !f.cardio().matchesAll("vikram", "dermatology"));
        check("a blank keyword matches nothing", !f.young().matches(" "));

        PatientService patients = f.patients();
        check("searchPatient(int id) finds a patient", patients.searchPatient(f.young().getId()).isPresent());
        check("searchPatient(int id) is empty for an unknown ID", patients.searchPatient(999_999).isEmpty());
        checkEquals("searchPatient(String name) is case-insensitive", List.of(f.senior()), patients.searchPatient("VERMA"));
        checkEquals("searchPatient(int minAge, int maxAge) finds seniors", List.of(f.senior()), patients.searchPatient(60, 120));
        checkEquals("searchPatient(0, 12) finds the child", List.of(f.child()), patients.searchPatient(0, 12));
        checkEquals("searchPatient(Predicate) takes a lambda", List.of(f.insured()),
                patients.searchPatient(Patient::hasInsurance));
        checkThrows("an age range with min > max is rejected", InvalidDataException.class, () -> patients.searchPatient(50, 40));

        Appointment consultation = new Appointment(1, f.young(), f.cardio(), slot(2, 10, 0), AppointmentType.CONSULTATION, "Check-up");
        Appointment followUp = new Appointment(2, f.young(), f.cardio(), slot(2, 10, 30), AppointmentType.FOLLOW_UP, "Review");
        Appointment emergency = new Appointment(3, f.young(), f.cardio(), slot(2, 11, 0), AppointmentType.EMERGENCY, "Chest pain");
        List<Payable> payables = List.of(
                BillFactory.createBill(1, consultation, BillFactory.standard()),
                BillFactory.createBill(2, followUp, BillFactory.standard()),
                BillFactory.createBill(3, emergency, BillFactory.standard()));
        checkEquals("dynamic dispatch: generateBill() gives a different type per class",
                List.of("Consultation", "Follow-up", "Emergency"),
                payables.stream().map(p -> p.generateBill().getBillType()).collect(Collectors.toList()));
        checkEquals("dynamic dispatch: calculateAmount() is overridden too", List.of(1000.0, 500.0, 1500.0),
                payables.stream().map(Payable::calculateAmount).collect(Collectors.toList()));
        checkClose("Payable default method calculateTax(1000) = 180", 180.0, payables.get(0).calculateTax(1000));
        checkClose("Payable static method rounds to paise", 1234.57, Payable.roundToTwoDecimals(1234.567));
    }

    private static void testCloning() {
        Doctor doctor = new Doctor(20, "Meera Iyer", 45, "9876500001", Specialization.CARDIOLOGY, 900);
        Patient original = new Patient(10, "Neha Gupta", 34, "9812345678");
        original.addAllergy("Penicillin");
        original.setEmergencyContact(new EmergencyContact("Amit Gupta", "Husband", "9812345679"));

        Patient deep = original.clone();
        check("clone() returns a different object", deep != original);
        check("...that is equals() to the original with the same hashCode()",
                deep.equals(original) && deep.hashCode() == original.hashCode());
        deep.addAllergy("Dust");
        checkEquals("deep copy: adding an allergy to the copy leaves the original alone", List.of("Penicillin"),
                original.getAllergies());
        deep.getEmergencyContact().setPhone("9800000002");
        checkEquals("deep copy: changing the copy's contact leaves the original alone", "9812345679",
                original.getEmergencyContact().getPhone());

        Patient shallow = original.shallowCopy();
        shallow.addAllergy("Pollen");
        check("shallow copy: the original sees the copy's new allergy", original.getAllergies().contains("Pollen"));
        check("shallow copy: the contact object is shared", shallow.getEmergencyContact() == original.getEmergencyContact());

        Appointment appointment = new Appointment(30, original, doctor, slot(3, 9, 0), AppointmentType.CONSULTATION, "Fever");
        Appointment deepAppointment = appointment.clone();
        check("Appointment.clone() clones the nested patient and doctor",
                deepAppointment.getPatient() != appointment.getPatient() && deepAppointment.getDoctor() != appointment.getDoctor());
        deepAppointment.getPatient().setName("Other Name");
        checkEquals("...so renaming the copy's patient leaves the original appointment alone", "Neha Gupta",
                appointment.getPatient().getName());
        check("Appointment.shallowCopy() shares the patient", appointment.shallowCopy().getPatient() == appointment.getPatient());
        Doctor doctorCopy = doctor.clone();
        doctorCopy.setConsultationFee(2000);
        checkClose("Doctor.clone() is independent", 900, doctor.getConsultationFee());
    }

    private static void testImmutability() throws Exception {
        Fixture f = fixture();
        Appointment appointment = completedAppointment(f, f.young(), f.cardio(), slot(2, 10, 0), AppointmentType.CONSULTATION);
        Bill bill = f.billing().generateBill(appointment.getId(), BillFactory.standard());
        BillSummary summary = bill.generateBill();
        checkThrows("the line-item list cannot be changed", UnsupportedOperationException.class,
                () -> summary.getLineItems().add(new BillSummary.LineItem("Extra", 1)));
        check("BillSummary is a final class", Modifier.isFinal(BillSummary.class.getModifiers()));
        boolean allPrivateFinal = Arrays.stream(BillSummary.class.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .allMatch(field -> Modifier.isPrivate(field.getModifiers()) && Modifier.isFinal(field.getModifiers()));
        check("every BillSummary instance field is private final", allPrivateFinal);
        boolean noSetters = Arrays.stream(BillSummary.class.getDeclaredMethods())
                .map(Method::getName).noneMatch(name -> name.startsWith("set"));
        check("BillSummary has no setters", noSetters);

        List<BillSummary.LineItem> items = new ArrayList<>(List.of(new BillSummary.LineItem("Fee", 100)));
        BillSummary copy = new BillSummary(1, 2, "A", "Dr. B", "Consultation", "Standard", items, 100, 0, 18, 118, false, NOW);
        items.add(new BillSummary.LineItem("Sneaky extra", 50));
        checkEquals("the constructor copies the caller's list", 1, copy.getLineItems().size());
        checkThrows("a line item cannot be negative", InvalidDataException.class, () -> new BillSummary.LineItem("Refund", -1));

        bill.markPaid();
        check("an old summary keeps its values; a new one shows the payment", !summary.isPaid() && bill.generateBill().isPaid());
    }

    private static void testEnums() {
        check("PENDING can be confirmed or cancelled",
                AppointmentStatus.PENDING.canMoveTo(AppointmentStatus.CONFIRMED)
                        && AppointmentStatus.PENDING.canMoveTo(AppointmentStatus.CANCELLED));
        check("PENDING cannot jump to COMPLETED", !AppointmentStatus.PENDING.canMoveTo(AppointmentStatus.COMPLETED));
        check("COMPLETED and CANCELLED are final", Stream.of(AppointmentStatus.values())
                .noneMatch(next -> AppointmentStatus.COMPLETED.canMoveTo(next) || AppointmentStatus.CANCELLED.canMoveTo(next)));
        check("only CANCELLED frees the slot", !AppointmentStatus.CANCELLED.blocksSlot() && AppointmentStatus.PENDING.blocksSlot());
        checkEquals("Specialization.fromText accepts the display name", Specialization.GENERAL_MEDICINE,
                Specialization.fromText("general medicine"));
        checkEquals("Specialization.fromText accepts the constant name", Specialization.ENT, Specialization.fromText("ent"));
        checkThrows("Specialization.fromText rejects 'Cardio'", InvalidDataException.class, () -> Specialization.fromText("Cardio"));
        Doctor doctor = new Doctor(1, "Vikram Mehta", 48, "9811111111", Specialization.CARDIOLOGY, 1000);
        Patient patient = new Patient(2, "Asha Rao", 30, "9876543210");
        Appointment appointment = new Appointment(3, patient, doctor, slot(2, 10, 0), AppointmentType.CONSULTATION, "Check-up");
        checkThrows("Appointment.changeStatus enforces the state machine", InvalidDataException.class,
                () -> appointment.changeStatus(AppointmentStatus.COMPLETED));
    }

    private static void testDataStore() {
        DataStore<Patient> store = new DataStore<>("patient");
        store.add(new Patient(1, "Asha Rao", 30, "9876543210"));
        store.add(new Patient(2, "Rahul Verma", 67, "9876543211"));
        store.add(new Patient(3, "Meera Joshi", 8, "9876543212"));
        checkThrows("a duplicate ID is rejected", InvalidDataException.class,
                () -> store.add(new Patient(2, "Someone Else", 40, "9876543213")));
        store.findAll().clear();
        checkEquals("findAll() returns a copy", 3, store.size());
        int count = 0;
        for (Patient ignored : store) {                     // DataStore implements Iterable<T>
            count++;
        }
        checkEquals("for-each works because DataStore is Iterable", 3, count);
        Predicate<MedicalEntity> evenId = entity -> entity.getId() % 2 == 0;
        checkEquals("findAll(Predicate<? super T>) accepts a Predicate<MedicalEntity>", 1, store.findAll(evenId).size());
        checkEquals("maxId() is the highest ID", 3, store.maxId());
        checkEquals("removeIf (explicit Iterator.remove) removes the over-60s", 1, store.removeIf(p -> p.getAge() > 60));
        checkEquals("...leaving 2", 2, store.size());
        checkThrows("replaceAll with duplicate IDs is rejected", InvalidDataException.class,
                () -> store.replaceAll(List.of(new Patient(7, "Ana Paul", 20, "9876543214"),
                        new Patient(7, "Ana Paul", 20, "9876543214"))));
        checkEquals("...and leaves the store unchanged", 2, store.size());
        check("findById on a missing ID is empty", store.findById(42).isEmpty());
    }

    private static void testPatientAndDoctorServices() throws Exception {
        Fixture f = fixture();
        checkEquals("the first doctor is D101", 101, f.cardio().getId());
        checkEquals("the first patient is P1001", 1001, f.young().getId());
        checkThrows("getPatient on an unknown ID is rejected", InvalidDataException.class, () -> f.patients().getPatient(99));
        int nextPatientId = IdGenerator.getInstance().peek(IdGenerator.IdType.PATIENT);
        checkThrows("registering an invalid patient is rejected", InvalidDataException.class,
                () -> f.patients().registerPatient("Bad Phone", 30, "12345"));
        checkEquals("...and does not use up an ID", nextPatientId, IdGenerator.getInstance().peek(IdGenerator.IdType.PATIENT));
        checkThrows("an update with a bad phone is rejected", InvalidDataException.class,
                () -> f.patients().updatePatient(f.young().getId(), "New Name", null, "123", null));
        checkEquals("...and changes nothing, not even the valid name", "Priya Sharma", f.young().getName());
        f.patients().updatePatient(f.young().getId(), null, 30, null, "priya@example.com");
        checkEquals("updatePatient changes only the given fields", "30 priya@example.com Priya Sharma",
                f.young().getAge() + " " + f.young().getEmail() + " " + f.young().getName());
        f.patients().updatePatient(f.young().getId(), null, null, null, "");
        checkEquals("an empty email removes it", null, f.young().getEmail());

        f.appointments().bookAppointment(f.young().getId(), f.cardio().getId(), slot(2, 10, 0), AppointmentType.CONSULTATION, "Check-up");
        checkThrows("a patient with appointments cannot be deleted", InvalidDataException.class,
                () -> f.patients().deletePatient(f.young().getId()));
        checkEquals("a patient without appointments can be deleted", f.child(), f.patients().deletePatient(f.child().getId()));
        checkEquals("...leaving 3 patients", 3, f.patients().count());

        checkEquals("filterBySpecialization(CARDIOLOGY)", List.of(f.cardio()), f.doctors().filterBySpecialization(Specialization.CARDIOLOGY));
        checkEquals("sorted(BY_FEE) puts the cheapest first", f.general(), f.doctors().sorted(DoctorService.BY_FEE).get(0));
        checkEquals("searchDoctors needs every word to match", List.of(f.cardio()), f.doctors().searchDoctors("mehta cardio"));
        f.doctors().updateDoctor(f.general().getId(), null, null, 650.0, null, false);
        check("updateDoctor changes the fee and availability", f.general().getConsultationFee() == 650.0 && !f.general().isAvailable());
        checkThrows("a doctor with appointments cannot be deleted", InvalidDataException.class,
                () -> f.doctors().deleteDoctor(f.cardio().getId()));
        checkEquals("a doctor without appointments can be deleted", f.pediatric(), f.doctors().deleteDoctor(f.pediatric().getId()));
    }

    private static void testAppointments() throws Exception {
        Fixture f = fixture();
        AppointmentService service = f.appointments();
        Appointment first = service.bookAppointment(f.young().getId(), f.cardio().getId(), slot(2, 10, 0),
                AppointmentType.CONSULTATION, "Chest pain");
        check("a booking starts as PENDING with ID A5001", first.getStatus() == AppointmentStatus.PENDING && first.getId() == 5001);
        checkClose("the doctor's fee is copied into the appointment", 1000, first.getConsultationFee());

        checkThrows("a time in the past is rejected", InvalidDataException.class, () -> service.bookAppointment(
                f.senior().getId(), f.cardio().getId(), LocalDateTime.of(2026, 11, 30, 10, 0), AppointmentType.CONSULTATION, "x"));
        InvalidDataException sunday = checkThrows("a Sunday is rejected", InvalidDataException.class, () -> service.bookAppointment(
                f.senior().getId(), f.cardio().getId(), slot(6, 10, 0), AppointmentType.CONSULTATION, "x"));
        check("...with a message naming Sunday", sunday != null && sunday.getMessage().contains("Sunday"));
        checkThrows("17:00 is rejected", InvalidDataException.class, () -> service.bookAppointment(
                f.senior().getId(), f.cardio().getId(), slot(2, 17, 0), AppointmentType.CONSULTATION, "x"));
        checkThrows("10:15 is rejected", InvalidDataException.class, () -> service.bookAppointment(
                f.senior().getId(), f.cardio().getId(), slot(2, 10, 15), AppointmentType.CONSULTATION, "x"));
        checkThrows("more than 90 days ahead is rejected", InvalidDataException.class, () -> service.bookAppointment(
                f.senior().getId(), f.cardio().getId(), NOW.plusDays(91).withHour(10), AppointmentType.CONSULTATION, "x"));
        checkThrows("the same doctor and time twice is rejected", InvalidDataException.class, () -> service.bookAppointment(
                f.senior().getId(), f.cardio().getId(), slot(2, 10, 0), AppointmentType.CONSULTATION, "x"));
        checkThrows("the same patient at the same time with another doctor is rejected", InvalidDataException.class,
                () -> service.bookAppointment(f.young().getId(), f.general().getId(), slot(2, 10, 0), AppointmentType.CONSULTATION, "x"));
        checkThrows("an unknown patient is rejected", InvalidDataException.class, () -> service.bookAppointment(
                999, f.cardio().getId(), slot(2, 11, 0), AppointmentType.CONSULTATION, "x"));
        f.doctors().updateDoctor(f.pediatric().getId(), null, null, null, null, false);
        checkThrows("an unavailable doctor is rejected", InvalidDataException.class, () -> service.bookAppointment(
                f.child().getId(), f.pediatric().getId(), slot(2, 11, 0), AppointmentType.CONSULTATION, "x"));
        checkEquals("failed bookings store nothing", 1, service.count());

        AppointmentNotFoundException missing = checkThrows("getAppointment(999) throws the checked AppointmentNotFoundException",
                AppointmentNotFoundException.class, () -> service.getAppointment(999));
        checkEquals("...which carries the ID", 999, missing == null ? -1 : missing.getAppointmentId());

        service.confirmAppointment(first.getId());
        service.completeAppointment(first.getId());
        checkEquals("confirm then complete", AppointmentStatus.COMPLETED, first.getStatus());
        checkThrows("a completed appointment cannot be cancelled", InvalidDataException.class,
                () -> service.cancelAppointment(first.getId()));

        Appointment second = service.bookAppointment(f.senior().getId(), f.cardio().getId(), slot(3, 9, 0),
                AppointmentType.FOLLOW_UP, "Review");
        service.cancelAppointment(second.getId());
        checkThrows("a cancelled appointment cannot be confirmed", InvalidDataException.class,
                () -> service.confirmAppointment(second.getId()));
        Appointment rebooked = service.bookAppointment(f.insured().getId(), f.cardio().getId(), slot(3, 9, 0),
                AppointmentType.CONSULTATION, "Palpitations");
        check("a cancelled slot can be booked again", rebooked.getStatus() == AppointmentStatus.PENDING);

        f.doctors().updateDoctor(f.cardio().getId(), null, null, 1500.0, null, null);
        checkClose("changing the doctor's fee does not change a booked appointment", 1000, rebooked.getConsultationFee());

        service.bookAppointment(f.young().getId(), f.general().getId(), slot(1, 16, 30), AppointmentType.CONSULTATION, "Cold");
        List<LocalDateTime> order = service.listAppointments().stream().map(Appointment::getDateTime).collect(Collectors.toList());
        List<LocalDateTime> sorted = new ArrayList<>(order);
        sorted.sort(Comparator.naturalOrder());
        checkEquals("listAppointments() is sorted by time", sorted, order);
        checkEquals("upcoming excludes completed and cancelled", 2, service.getUpcomingAppointments().size());
        checkEquals("removeCancelledAppointments() removes 1", 1, service.removeCancelledAppointments());
        checkEquals("getAppointmentsForDoctor(cardio) after the removal", 2, service.getAppointmentsForDoctor(f.cardio().getId()).size());
    }

    private static void testBilling() throws Exception {
        Fixture f = fixture();
        BillingService billing = f.billing();
        Appointment pending = f.appointments().bookAppointment(f.young().getId(), f.cardio().getId(), slot(2, 9, 0),
                AppointmentType.CONSULTATION, "Check-up");
        checkThrows("a PENDING appointment cannot be billed", InvalidDataException.class,
                () -> billing.generateBill(pending.getId(), BillFactory.standard()));
        checkThrows("billing an unknown appointment throws AppointmentNotFoundException", AppointmentNotFoundException.class,
                () -> billing.generateBill(12345));

        f.appointments().confirmAppointment(pending.getId());
        f.appointments().completeAppointment(pending.getId());
        Bill standard = billing.generateBill(pending.getId(), BillFactory.standard());
        BillSummary s = standard.generateBill();
        check("standard consultation: 1000 + 18% tax = 1180",
                close(s.getSubtotal(), 1000) && close(s.getDiscount(), 0) && close(s.getTax(), 180) && close(s.getTotal(), 1180));
        checkEquals("the first bill is B9001", 9001, standard.getId());
        checkThrows("an appointment cannot be billed twice", InvalidDataException.class,
                () -> billing.generateBill(pending.getId(), BillFactory.standard()));

        Appointment young2 = completedAppointment(f, f.young(), f.general(), slot(2, 9, 30), AppointmentType.CONSULTATION);
        checkThrows("the senior plan is refused for a 29-year-old", InvalidDataException.class,
                () -> billing.generateBill(young2.getId(), new SeniorCitizenBillingStrategy()));

        Appointment seniorVisit = completedAppointment(f, f.senior(), f.cardio(), slot(2, 10, 0), AppointmentType.CONSULTATION);
        BillSummary senior = billing.generateBill(seniorVisit.getId(), new SeniorCitizenBillingStrategy()).generateBill();
        check("senior: 1000 - 200 (20%) = 800, + 144 tax = 944", close(senior.getDiscount(), 200) && close(senior.getTotal(), 944));

        Appointment insuredVisit = completedAppointment(f, f.insured(), f.cardio(), slot(2, 10, 30), AppointmentType.CONSULTATION);
        BillSummary insured = billing.generateBill(insuredVisit.getId(), new InsuranceBillingStrategy()).generateBill();
        check("insurance: 1000 - 700 (70%) = 300, + 54 tax = 354", close(insured.getDiscount(), 700) && close(insured.getTotal(), 354));

        Appointment followUp = completedAppointment(f, f.young(), f.cardio(), slot(2, 11, 0), AppointmentType.FOLLOW_UP);
        Bill followUpBill = billing.generateBill(followUp.getId(), BillFactory.standard());
        check("the factory makes a FollowUpBill for a follow-up visit", followUpBill instanceof FollowUpBill);
        checkClose("follow-up: 500 + 90 tax = 590", 590, followUpBill.generateBill().getTotal());

        Appointment emergency = completedAppointment(f, f.insured(), f.cardio(), slot(2, 11, 30), AppointmentType.EMERGENCY);
        Bill emergencyBill = billing.generateBill(emergency.getId());
        check("the factory makes an EmergencyBill for an emergency", emergencyBill instanceof EmergencyBill);
        checkEquals("an emergency bill has two line items", 2, emergencyBill.generateBill().getLineItems().size());
        checkEquals("generateBill(id) picks the insurance plan for an insured patient", "INSURANCE",
                emergencyBill.getBillingStrategy().getCode());
        checkClose("insured emergency: 1500 - 1050 = 450, + 81 tax = 531", 531, emergencyBill.generateBill().getTotal());

        Doctor expensive = new Doctor(900, "Costly Doctor", 60, "9800000900", Specialization.NEUROLOGY, 3000);
        Appointment big = new Appointment(901, f.insured(), expensive, slot(4, 9, 0), AppointmentType.EMERGENCY, "Seizure");
        BillSummary capped = BillFactory.createBill(902, big, new InsuranceBillingStrategy()).generateBill();
        check("insurance is capped at 1500: 4500 - 1500 = 3000, + 540 = 3540",
                close(capped.getDiscount(), 1500) && close(capped.getTotal(), 3540));

        Patient insuredSenior = new Patient(903, "Old Insured", 70, "9800000903");
        insuredSenior.setInsurancePolicyNumber("pol-9999");
        Doctor veryExpensive = new Doctor(904, "Top Surgeon", 62, "9800000904", Specialization.ORTHOPEDICS, 10_000);
        checkEquals("best plan for a 10,000 fee: senior (2000) beats capped insurance (1500)", "SENIOR_CITIZEN",
                BillFactory.bestStrategyFor(new Appointment(905, insuredSenior, veryExpensive, slot(4, 9, 0),
                        AppointmentType.CONSULTATION, "Knee")).getCode());
        checkEquals("best plan for a 1000 fee: insurance (700) beats senior (200)", "INSURANCE",
                BillFactory.bestStrategyFor(new Appointment(906, insuredSenior, f.cardio(), slot(4, 9, 0),
                        AppointmentType.CONSULTATION, "Check-up")).getCode());
        checkEquals("the policy number is stored in upper case", "POL-9999", insuredSenior.getInsurancePolicyNumber());

        billing.markPaid(standard.getId());
        check("markPaid records the payment", standard.isPaid());
        checkThrows("a bill cannot be paid twice", InvalidDataException.class, () -> billing.markPaid(standard.getId()));
        checkThrows("an unknown bill ID is rejected", InvalidDataException.class, () -> billing.getBill(1));
        BillingStrategy byCode = BillFactory.strategyFor("insurance");
        checkEquals("strategyFor ignores case", "INSURANCE", byCode.getCode());
        checkThrows("strategyFor rejects an unknown code", InvalidDataException.class, () -> BillFactory.strategyFor("GOLD"));
        check("the printable bill shows the total", standard.generateBill().toPrintable().contains("1180.00"));
    }

    private static void testObserverAndReminders() throws Exception {
        Fixture f = fixture();
        AppointmentService service = f.appointments();
        List<String> events = new ArrayList<>();
        com.airtribe.meditrack.notification.AppointmentObserver recorder =
                (event, appointment) -> events.add(event + " " + appointment.getDisplayId());
        service.addObserver(recorder);
        Appointment appointment = service.bookAppointment(f.young().getId(), f.cardio().getId(), slot(1, 10, 0),
                AppointmentType.CONSULTATION, "Check-up");
        service.confirmAppointment(appointment.getId());
        service.completeAppointment(appointment.getId());
        checkEquals("observers hear BOOKED, CONFIRMED and COMPLETED in order",
                List.of("BOOKED A5001", "CONFIRMED A5001", "COMPLETED A5001"), events);
        checkThrows("a failed booking...", InvalidDataException.class, () -> service.bookAppointment(
                f.young().getId(), f.cardio().getId(), slot(6, 10, 0), AppointmentType.CONSULTATION, "x"));
        checkEquals("...sends no event", 3, events.size());

        PrintStream realErr = System.err;
        com.airtribe.meditrack.notification.AppointmentObserver broken = (event, a) -> {
            throw new IllegalStateException("broken observer");
        };
        System.setErr(new PrintStream(OutputStream.nullOutputStream()));   // hide the service's error line
        try {
            service.addObserver(broken);
            Appointment second = service.bookAppointment(f.senior().getId(), f.cardio().getId(), slot(1, 10, 30),
                    AppointmentType.CONSULTATION, "Check-up");
            check("a throwing observer does not stop the booking or the other observers",
                    service.count() == 2 && events.contains("BOOKED " + second.getDisplayId()));
        } finally {
            service.removeObserver(broken);
            System.setErr(realErr);
        }
        service.removeObserver(recorder);
        service.bookAppointment(f.insured().getId(), f.cardio().getId(), slot(1, 11, 0), AppointmentType.CONSULTATION, "x");
        checkEquals("a removed observer hears nothing more", 4, events.size());

        // Reminders. "Now" is 1 Dec 08:00; the window is 24 hours.
        Fixture r = fixture();
        ReminderService reminders = r.clinic().getReminderService();
        Appointment soon = r.appointments().bookAppointment(r.young().getId(), r.cardio().getId(), slot(1, 10, 0),
                AppointmentType.CONSULTATION, "Check-up");
        checkEquals("a PENDING appointment gets no reminder", 0, reminders.checkUpcoming());
        r.appointments().confirmAppointment(soon.getId());          // the CONFIRMED event triggers a check
        List<String> messages = reminders.drainReminders();
        check("confirming an appointment 2 hours away queues one reminder",
                messages.size() == 1 && messages.get(0).startsWith("A5001 starts in 2 h 00 min"));
        checkEquals("the same appointment is never reminded twice", 0, reminders.checkUpcoming());
        Appointment later = r.appointments().bookAppointment(r.senior().getId(), r.cardio().getId(), slot(3, 10, 0),
                AppointmentType.CONSULTATION, "Check-up");
        r.appointments().confirmAppointment(later.getId());
        checkEquals("an appointment 2 days away gets no reminder yet", 0, reminders.drainReminders().size());
        Appointment cancelled = r.appointments().bookAppointment(r.insured().getId(), r.cardio().getId(), slot(1, 11, 0),
                AppointmentType.CONSULTATION, "Check-up");
        r.appointments().confirmAppointment(cancelled.getId());
        r.appointments().cancelAppointment(cancelled.getId());
        checkEquals("cancelling removes its queued reminder", 0, reminders.drainReminders().size());

        Doctor doctor = new Doctor(1, "Timer Doctor", 40, "9800000001", Specialization.ENT, 500);
        Patient patient = new Patient(2, "Timer Patient", 30, "9800000002");
        Appointment confirmed = new Appointment(3, patient, doctor, NOW.plusHours(3), AppointmentType.CONSULTATION,
                "Ear pain", 500, AppointmentStatus.CONFIRMED);
        ReminderService timed = new ReminderService(() -> List.of(confirmed), FIXED_CLOCK, Duration.ofHours(24));
        timed.start(20);
        long deadline = System.currentTimeMillis() + 3000;
        while (timed.getChecksRun() < 3 && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        check("the TimerTask runs on its own thread", timed.isRunning() && timed.getChecksRun() >= 3);
        timed.stop();
        check("stop() cancels the timer", !timed.isRunning());
        checkEquals("several timer checks still create only one reminder", 1, timed.getRemindersCreated());
    }

    private static void testAIHelper() throws Exception {
        List<AIHelper.Recommendation> heart = AIHelper.recommendSpecializations("Chest pain and breathless on the stairs");
        checkEquals("chest pain + breathless -> Cardiology", Specialization.CARDIOLOGY, heart.get(0).specialization());
        checkEquals("...with both keywords as the reason", List.of("chest pain", "breathless"), heart.get(0).reasons());
        checkEquals("itchy rash -> Dermatology", Specialization.DERMATOLOGY,
                AIHelper.recommendSpecializations("itchy rash on both arms").get(0).specialization());
        check("'ear' does not match inside 'heart' (whole words only)",
                AIHelper.recommendSpecializations("my heart races").stream().noneMatch(rec -> rec.specialization() == Specialization.ENT));
        checkEquals("'knee pain' counts once, not again as 'knee'", 1,
                AIHelper.recommendSpecializations("knee pain after a fall").get(0).score());
        checkEquals("fever and cough for an 8-year-old -> Pediatrics", Specialization.PEDIATRICS,
                AIHelper.recommendSpecializations("fever and cough", 8).get(0).specialization());
        checkEquals("fever and cough for an adult -> General Medicine", Specialization.GENERAL_MEDICINE,
                AIHelper.recommendSpecializations("fever and cough", 30).get(0).specialization());
        AIHelper.Recommendation unknown = AIHelper.recommendSpecializations("feeling a bit odd").get(0);
        check("no match falls back to General Medicine with score 0",
                unknown.specialization() == Specialization.GENERAL_MEDICINE && unknown.score() == 0);
        checkThrows("blank symptoms are rejected", InvalidDataException.class, () -> AIHelper.recommendSpecializations(" "));

        Fixture f = fixture();
        AIHelper.DoctorSuggestion heartDoctors = AIHelper.suggestDoctors("palpitations", 50, f.doctors().listDoctors());
        check("palpitations -> Dr. Vikram Mehta, no fallback",
                heartDoctors.doctors().equals(List.of(f.cardio())) && !heartDoctors.fallback());
        AIHelper.DoctorSuggestion skin = AIHelper.suggestDoctors("skin rash", 30, f.doctors().listDoctors());
        check("no dermatologist -> falls back to General Medicine",
                skin.fallback() && skin.chosen() == Specialization.GENERAL_MEDICINE && skin.doctors().equals(List.of(f.general())));
        f.doctors().updateDoctor(f.cardio().getId(), null, null, null, null, false);
        check("unavailable doctors are not recommended",
                !AIHelper.suggestDoctors("palpitations", 50, f.doctors().listDoctors()).doctors().contains(f.cardio()));
        f.doctors().updateDoctor(f.cardio().getId(), null, null, null, null, true);

        f.appointments().bookAppointment(f.young().getId(), f.cardio().getId(), slot(1, 9, 0), AppointmentType.CONSULTATION, "x");
        checkEquals("free slots skip the booked 09:00", List.of(slot(1, 9, 30), slot(1, 10, 0), slot(1, 10, 30)),
                f.appointments().suggestSlots(f.cardio().getId(), LocalDate.of(2026, 12, 1), 3));
        List<LocalDateTime> weekend = f.appointments().suggestSlots(f.cardio().getId(), LocalDate.of(2026, 12, 5), 17);
        checkEquals("16 Saturday slots, then Sunday is skipped, then Monday 09:00", slot(7, 9, 0), weekend.get(16));
        checkEquals("a start date in the past starts from now", slot(1, 9, 30),
                f.appointments().suggestSlots(f.cardio().getId(), LocalDate.of(2026, 11, 1), 1).get(0));
        checkEquals("the keyword table covers all 8 specializations", 8, AIHelper.keywordTable().size());
    }

    private static void testAnalytics() throws Exception {
        Fixture f = fixture();
        AnalyticsService analytics = f.clinic().getAnalyticsService();
        checkClose("average fee of 1000, 500 and 700", 733.33, round2(analytics.averageConsultationFee().orElse(0)));
        checkEquals("doctors per specialization",
                Map.of(Specialization.GENERAL_MEDICINE, 1L, Specialization.CARDIOLOGY, 1L, Specialization.PEDIATRICS, 1L),
                analytics.doctorCountBySpecialization());
        checkClose("average fee in Cardiology", 1000, analytics.averageFeeBySpecialization().get(Specialization.CARDIOLOGY));

        Appointment a1 = completedAppointment(f, f.young(), f.cardio(), slot(2, 9, 0), AppointmentType.CONSULTATION);
        completedAppointment(f, f.senior(), f.cardio(), slot(2, 9, 30), AppointmentType.CONSULTATION);
        f.appointments().bookAppointment(f.insured().getId(), f.general().getId(), slot(2, 9, 0), AppointmentType.CONSULTATION, "x");
        Appointment cancelled = f.appointments().bookAppointment(f.child().getId(), f.general().getId(), slot(2, 10, 0),
                AppointmentType.CONSULTATION, "x");
        f.appointments().cancelAppointment(cancelled.getId());

        Map<Doctor, Long> perDoctor = analytics.appointmentsPerDoctor();
        checkEquals("appointments per doctor, busiest first, cancelled ones not counted",
                List.of(f.cardio().getName() + "=2", f.general().getName() + "=1", f.pediatric().getName() + "=0"),
                perDoctor.entrySet().stream().map(e -> e.getKey().getName() + "=" + e.getValue()).collect(Collectors.toList()));
        checkEquals("busiest doctor", f.cardio(), analytics.busiestDoctor().orElse(null));
        Map<AppointmentStatus, Long> byStatus = analytics.appointmentsByStatus();
        checkEquals("appointments by status, zeros included", "{PENDING=1, CONFIRMED=0, COMPLETED=2, CANCELLED=1}",
                byStatus.toString());

        Bill paid = f.billing().generateBill(a1.getId(), BillFactory.standard());
        f.billing().markPaid(paid.getId());
        checkClose("revenue counts only paid bills", 1180, analytics.totalRevenue());
        checkClose("outstanding is 0 before the second bill", 0, analytics.outstandingAmount());

        ClinicContext empty = new ClinicContext(FIXED_CLOCK);
        check("an empty clinic has no average fee", empty.getAnalyticsService().averageConsultationFee().isEmpty());
        check("...and no busiest doctor", empty.getAnalyticsService().busiestDoctor().isEmpty());
    }

    private static void testPersistence() throws Exception {
        Path dir = Files.createTempDirectory("meditrack-test");
        try {
            Fixture f = fixture();
            f.patients().updateAllergies(f.young().getId(), List.of("Dust, mites", "Penicillin"));
            f.patients().updateEmergencyContact(f.young().getId(), new EmergencyContact("Ravi Sharma", "Brother", "9811100000"));
            f.patients().updatePatient(f.young().getId(), null, null, null, "priya@example.com");
            String trickyReason = "fever, cough; 100% sure";
            Appointment visit = completedAppointment(f, f.young(), f.cardio(), slot(2, 9, 0), AppointmentType.EMERGENCY, trickyReason);
            Bill bill = f.billing().generateBill(visit.getId(), BillFactory.standard());
            f.billing().markPaid(bill.getId());
            f.appointments().bookAppointment(f.senior().getId(), f.general().getId(), slot(3, 11, 0), AppointmentType.FOLLOW_UP, "Review");
            f.doctors().updateDoctor(f.pediatric().getId(), null, null, null, null, false);

            PersistenceService.DataCounts saved = f.clinic().getPersistenceService().saveCsv(dir);
            checkEquals("saveCsv writes everything", "3 doctors, 4 patients, 2 appointments, 1 bills", saved.toString());
            String patientsCsv = Files.readString(dir.resolve(Constants.PATIENTS_FILE));
            check("a comma inside an allergy is escaped as %2C, so split(\",\") stays safe",
                    patientsCsv.contains(",Dust%2C mites;Penicillin,"));
            check("the CSV header is written", patientsCsv.startsWith("id,name,age,phone,email"));
            check("the reason's comma and % are escaped in appointments.csv",
                    Files.readString(dir.resolve(Constants.APPOINTMENTS_FILE)).contains("fever%2C cough; 100%25 sure"));
            checkEquals("a list item may contain ; and %", List.of("a;b", "50%", "c,d"),
                    CSVUtil.splitList(CSVUtil.joinList(List.of("a;b", "50%", "c,d"))));

            IdGenerator.getInstance().reset();
            ClinicContext loaded = new ClinicContext(FIXED_CLOCK);
            PersistenceService.DataCounts counts = loaded.getPersistenceService().loadCsv(dir);
            checkEquals("loadCsv reads everything back", saved, counts);
            Patient young = loaded.getPatientService().getPatient(f.young().getId());
            checkEquals("allergies with a comma survive the round trip", List.of("Dust, mites", "Penicillin"), young.getAllergies());
            checkEquals("the emergency contact survives", "Ravi Sharma (Brother), 9811100000", String.valueOf(young.getEmergencyContact()));
            checkEquals("the email survives", "priya@example.com", young.getEmail());
            Appointment loadedVisit = loaded.getAppointmentService().getAppointment(visit.getId());
            checkEquals("a reason with , ; and % survives", trickyReason, loadedVisit.getReason());
            check("the loaded appointment points to the loaded patient object", loadedVisit.getPatient() == young);
            Bill loadedBill = loaded.getBillingService().getBill(bill.getId());
            check("the bill is rebuilt as an EmergencyBill and is still paid", loadedBill instanceof EmergencyBill && loadedBill.isPaid());
            checkClose("the bill total is recalculated identically", bill.generateBill().getTotal(), loadedBill.generateBill().getTotal());
            check("doctor availability survives", !loaded.getDoctorService().getDoctor(f.pediatric().getId()).isAvailable());
            checkEquals("after loading, new patient IDs continue after the highest one", 1005,
                    loaded.getPatientService().registerPatient("New Person", 22, "9899999999").getId());

            Path badDir = Files.createDirectories(dir.resolve("bad"));
            Files.copy(dir.resolve(Constants.DOCTORS_FILE), badDir.resolve(Constants.DOCTORS_FILE));
            List<String> lines = new ArrayList<>(Files.readAllLines(dir.resolve(Constants.PATIENTS_FILE)));
            lines.set(2, lines.get(2).replaceFirst("^(\\d+),([^,]*),(\\d+),", "$1,$2,abc,"));
            Files.write(badDir.resolve(Constants.PATIENTS_FILE), lines);
            PersistenceService.DataCounts before = loaded.getPersistenceService().currentCounts();
            InvalidDataException bad = checkThrows("a non-numeric age in patients.csv is rejected", InvalidDataException.class,
                    () -> loaded.getPersistenceService().loadCsv(badDir));
            check("...the message names the file and line 3", bad != null && bad.getMessage().startsWith("patients.csv line 3: age"));
            check("...and the cause chain ends at the NumberFormatException",
                    bad != null && bad.getCause() instanceof InvalidDataException
                            && bad.getCause().getCause() instanceof NumberFormatException);
            checkEquals("...and the current data is unchanged (all or nothing)", before, loaded.getPersistenceService().currentCounts());

            Files.write(badDir.resolve(Constants.PATIENTS_FILE), List.of(lines.get(0), "1001,Asha Rao,30"));
            InvalidDataException columns = checkThrows("a short line is rejected", InvalidDataException.class,
                    () -> loaded.getPersistenceService().loadCsv(badDir));
            check("...with the column count in the message", columns != null && columns.getMessage().contains("expected 10 columns but found 3"));

            Files.delete(badDir.resolve(Constants.PATIENTS_FILE));
            Files.copy(dir.resolve(Constants.APPOINTMENTS_FILE), badDir.resolve(Constants.APPOINTMENTS_FILE));
            InvalidDataException link = checkThrows("an appointment for an unknown patient is rejected", InvalidDataException.class,
                    () -> loaded.getPersistenceService().loadCsv(badDir));
            check("...naming the missing patient", link != null && link.getMessage().contains("no patient with ID P1001"));
            checkThrows("a missing folder is an IOException", IOException.class,
                    () -> loaded.getPersistenceService().loadCsv(dir.resolve("does-not-exist")));

            Path snapshot = dir.resolve(Constants.SNAPSHOT_FILE);
            PersistenceService.DataCounts snapSaved = f.clinic().getPersistenceService().saveSnapshot(snapshot);
            ClinicContext restored = new ClinicContext(FIXED_CLOCK);
            checkEquals("serialization round trip", snapSaved, restored.getPersistenceService().loadSnapshot(snapshot));
            Appointment restoredVisit = restored.getAppointmentService().getAppointment(visit.getId());
            check("serialization keeps object identity (appointment and store share one patient)",
                    restoredVisit.getPatient() == restored.getPatientService().getPatient(f.young().getId()));
            checkEquals("the billing strategy is serialized with the bill", "STANDARD",
                    restored.getBillingService().getBill(bill.getId()).getBillingStrategy().getCode());

            Path notSnapshot = dir.resolve("not-a-snapshot.ser");
            try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(notSnapshot))) {
                out.writeObject("just a string");
            }
            checkThrows("a file holding another object is rejected", InvalidDataException.class,
                    () -> restored.getPersistenceService().loadSnapshot(notSnapshot));

            String tricky = "a,b;c%d\ne";
            checkEquals("CSVUtil escape/unescape round trip", tricky, CSVUtil.unescape(CSVUtil.escape(tricky)));
            checkEquals("split(\",\", -1) keeps trailing empty values", 3, CSVUtil.splitLine("a,b,").length);
            checkThrows("an unknown escape sequence is rejected", InvalidDataException.class, () -> CSVUtil.unescape("%ZZ"));
        } finally {
            deleteRecursively(dir);
        }
    }

    private static void testConcurrency() throws Exception {
        IdGenerator ids = IdGenerator.getInstance();
        Set<Integer> seen = ConcurrentHashMap.newKeySet();
        runInThreads(8, () -> {
            for (int i = 0; i < 1000; i++) {
                seen.add(ids.next(IdGenerator.IdType.BILL));
            }
        });
        checkEquals("8 threads x 1000 IDs from AtomicInteger are all unique", 8000, seen.size());

        Set<Integer> instances = ConcurrentHashMap.newKeySet();
        runInThreads(8, () -> instances.add(System.identityHashCode(IdGenerator.getInstance())));
        checkEquals("the lazy Singleton gives every thread the same instance", 1, instances.size());

        DataStore<Patient> store = new DataStore<>("patient");
        AtomicInteger nextId = new AtomicInteger(1);
        runInThreads(8, () -> {
            for (int i = 0; i < 250; i++) {
                store.add(new Patient(nextId.getAndIncrement(), "Thread Patient", 30, "9800000000"));
            }
        });
        checkEquals("8 threads adding 250 patients each to a synchronized DataStore", 2000, store.size());

        Fixture f = fixture();
        List<Integer> patientIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            patientIds.add(f.patients().registerPatient("Racer " + (char) ('A' + i), 30, "98000000" + (10 + i)).getId());
        }
        AtomicInteger booked = new AtomicInteger();
        AtomicInteger refused = new AtomicInteger();
        AtomicInteger index = new AtomicInteger();
        runInThreads(8, () -> {
            int patientId = patientIds.get(index.getAndIncrement());
            try {
                f.appointments().bookAppointment(patientId, f.cardio().getId(), slot(2, 10, 0), AppointmentType.CONSULTATION, "x");
                booked.incrementAndGet();
            } catch (InvalidDataException e) {
                refused.incrementAndGet();
            }
        });
        check("8 threads booking the same slot: exactly 1 succeeds, 7 are refused", booked.get() == 1 && refused.get() == 7);
    }

    private static void testStaticAndSingletons() {
        AppConfig config = AppConfig.getInstance();
        check("AppConfig.getInstance() always returns the same object", config == AppConfig.getInstance());
        check("the AppConfig static block filled in the values", config.getClinicName() != null && config.getLoadedAt() != null);
        int before = MedicalEntity.getObjectsCreated();
        new Patient(1, "Static Counter", 30, "9800000000");
        checkEquals("the static counter is shared by every entity", before + 1, MedicalEntity.getObjectsCreated());
        try {
            Field field = MedicalEntity.class.getDeclaredField("OBJECTS_CREATED");
            check("OBJECTS_CREATED is static (one per class), id is not (one per object)",
                    Modifier.isStatic(field.getModifiers())
                            && !Modifier.isStatic(MedicalEntity.class.getDeclaredField("id").getModifiers()));
        } catch (NoSuchFieldException e) {
            check("MedicalEntity fields exist: " + e.getMessage(), false);
        }
        check("Constants cannot be instantiated (private constructor)",
                Arrays.stream(Constants.class.getDeclaredConstructors()).allMatch(c -> Modifier.isPrivate(c.getModifiers())));
    }

    // ================================================================== Fixtures and helpers

    private static Fixture fixture() {
        IdGenerator.getInstance().reset();
        ClinicContext clinic = new ClinicContext(FIXED_CLOCK);
        DoctorService doctors = clinic.getDoctorService();
        PatientService patients = clinic.getPatientService();
        Doctor cardio = doctors.addDoctor("Vikram Mehta", 48, "9811111111", "vikram@meditrack.in",
                Specialization.CARDIOLOGY, 1000, 20);
        Doctor general = doctors.addDoctor("Asha Nair", 35, "9822222222", null, Specialization.GENERAL_MEDICINE, 500, 8);
        Doctor pediatric = doctors.addDoctor("Kiran Rao", 40, "9833333333", null, Specialization.PEDIATRICS, 700, 12);
        Patient young = patients.registerPatient("Priya Sharma", 29, "9844444444");
        Patient senior = patients.registerPatient("Rahul Verma", 67, "9855555555");
        Patient insured = patients.registerPatient("Arjun Das", 41, "9866666666");
        patients.updateInsurance(insured.getId(), "POL-12345");
        Patient child = patients.registerPatient("Meera Joshi", 8, "9877777777");
        return new Fixture(clinic, cardio, general, pediatric, young, senior, insured, child);
    }

    /** A time on a December 2026 day. */
    private static LocalDateTime slot(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute);
    }

    private static Appointment completedAppointment(Fixture f, Patient patient, Doctor doctor, LocalDateTime when,
                                                    AppointmentType type) throws AppointmentNotFoundException {
        return completedAppointment(f, patient, doctor, when, type, "Check-up");
    }

    private static Appointment completedAppointment(Fixture f, Patient patient, Doctor doctor, LocalDateTime when,
                                                    AppointmentType type, String reason) throws AppointmentNotFoundException {
        Appointment appointment = f.appointments().bookAppointment(patient.getId(), doctor.getId(), when, type, reason);
        f.appointments().confirmAppointment(appointment.getId());
        f.appointments().completeAppointment(appointment.getId());
        return appointment;
    }

    /** Starts {@code threads} threads at the same moment and waits for all of them. */
    private static void runInThreads(int threads, Runnable task) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    task.run();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return null;
            });
        }
        ready.await();
        go.countDown();
        pool.shutdown();
        if (!pool.awaitTermination(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("threads did not finish in time");
        }
    }

    private static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            List<Path> all = paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList());
            for (Path path : all) {
                Files.delete(path);
            }
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private static boolean close(double a, double b) {
        return Math.abs(a - b) < 0.005;
    }

    // ================================================================== Mini assertion library

    private static void section(String title, ThrowingRunnable body) {
        System.out.println();
        System.out.println("== " + title);
        try {
            body.run();
        } catch (Throwable t) {
            fail(title + " stopped early: " + t);
            t.printStackTrace(System.out);
        }
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            pass(name);
        } else {
            fail(name);
        }
    }

    private static void checkEquals(String name, Object expected, Object actual) {
        if (Objects.equals(expected, actual)) {
            pass(name);
        } else {
            fail(name + " (expected <" + expected + "> but got <" + actual + ">)");
        }
    }

    private static void checkClose(String name, double expected, double actual) {
        if (close(expected, actual)) {
            pass(name);
        } else {
            fail(name + " (expected " + expected + " but got " + actual + ")");
        }
    }

    private static <T extends Throwable> T checkThrows(String name, Class<T> type, ThrowingRunnable body) {
        try {
            body.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                pass(name + "  [" + t.getMessage() + "]");
                return type.cast(t);
            }
            fail(name + " (expected " + type.getSimpleName() + " but got " + t + ")");
            return null;
        }
        fail(name + " (expected " + type.getSimpleName() + " but nothing was thrown)");
        return null;
    }

    private static void pass(String name) {
        passed++;
        System.out.println("  PASS  " + name);
    }

    private static void fail(String name) {
        failed++;
        FAILURES.add(name);
        System.out.println("  FAIL  " + name);
    }
}

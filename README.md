# MediTrack

MediTrack is a clinic and appointment management system written in plain Core Java 17. It keeps patients, doctors, appointments and bills; books appointments with a full set of rules (clinic hours, no double booking, a status life cycle); bills each visit by type and by the patient's best discount plan; recommends a doctor from a description of symptoms; reminds patients of confirmed appointments from a background thread; and saves everything to CSV files or a Java serialization snapshot.

It is built for the Airtribe Backend Java track (Module 10) to practise JVM basics, packages, encapsulation, inheritance, polymorphism, abstract classes and interfaces, deep and shallow copies, immutability, enums, static initialisation, collections and generics, exceptions, file I/O and serialization, threads, design patterns (Singleton, Factory, Strategy, Observer, Template Method), streams and lambdas, and testing without a test library.

Everything runs in a numbered console menu. It needs only a JDK: no build tool, no library, no database, no network.

## Contents

- [Features](#features)
- [Requirements](#requirements)
- [How to compile and run](#how-to-compile-and-run)
- [Example session](#example-session)
- [Sample data](#sample-data)
- [Project structure](#project-structure)
- [Class diagrams](#class-diagrams)
- [Rules](#rules)
- [Billing](#billing)
- [Smart assistant](#smart-assistant)
- [Design patterns](#design-patterns)
- [Testing](#testing)
- [Documentation](#documentation)
- [Where each requirement is demonstrated](#where-each-requirement-is-demonstrated)
- [Notes and limits](#notes-and-limits)

## Features

| Area | What you can do |
|---|---|
| **Patients** | Register, list (sorted by name), search by ID, name, age range or any rule, update, delete. A patient has allergies, an optional emergency contact and an optional insurance policy. |
| **Doctors** | Add, list by specialization or by fee, filter by specialization, keyword search ("cardio mehta"), update fee and availability, delete. |
| **Appointments** | Book with suggested free slots, confirm, complete, cancel, list (all, upcoming, per patient, per doctor), view details, remove cancelled ones. |
| **Billing** | Bill a completed visit. The bill type follows the visit type (consultation, follow-up at half price, emergency with a 50% surcharge); the discount follows the plan (standard, senior citizen, insurance), chosen by hand or automatically. 18% tax. Printable receipt; record payments. |
| **Smart assistant** | Describe symptoms and get the matching specialization, the reasons, and available doctors; book straight from the recommendation. Show any doctor's next free slots. |
| **Notifications and reminders** | Every booking and status change prints a notification (Observer). A background `TimerTask` queues a reminder for each confirmed appointment that starts within 24 hours. |
| **Reports** | Clinic overview, doctors and average fee per specialization, appointments per doctor, status breakdown, revenue and outstanding amounts, all built with streams. |
| **Save and load** | CSV files in `data/` (load at start-up with `--loadData`) and a Java serialization snapshot. Loading is all or nothing. |
| **Java concepts demo** | Menu option 8 shows dynamic dispatch, overridden `generateBill()`, deep vs shallow copy, immutability, static vs instance members, casting, the enum state machine and the class loaders, on sample objects. |

## Requirements

- **JDK 17 or newer.** Built and tested with Eclipse Temurin 21.0.13 (LTS), compiling with `--release 17`. Check with `java -version` and `javac -version`.
- Nothing else: no Maven or Gradle, no libraries, no internet.

Step-by-step installation, with screenshots, is in [docs/Setup_Instructions.md](docs/Setup_Instructions.md).

## How to compile and run

Run these from the project root (the folder that contains `src` and `data`). They compile everything into an `out` folder, run the tests, and start MediTrack with the sample data.

**PowerShell (Windows)**

```powershell
javac --release 17 -d out (Get-ChildItem -Recurse src -Filter *.java).FullName
java -cp out com.airtribe.meditrack.test.TestRunner
java -cp out com.airtribe.meditrack.Main --loadData
```

**Command Prompt (Windows)**

```bat
dir /s /b src\*.java > sources.txt
javac --release 17 -d out @sources.txt
java -cp out com.airtribe.meditrack.test.TestRunner
java -cp out com.airtribe.meditrack.Main --loadData
```

**Bash (macOS / Linux / Git Bash)**

```bash
javac --release 17 -d out $(find src -name "*.java")
java -cp out com.airtribe.meditrack.test.TestRunner
java -cp out com.airtribe.meditrack.Main --loadData
```

**IDE (IntelliJ IDEA / VS Code):** open the folder, mark `src/main/java` as the sources root, and run `com.airtribe.meditrack.Main` (add `--loadData` as a program argument) or `com.airtribe.meditrack.test.TestRunner`. The working directory must be the project folder, so that `data/` is found.

| Option | Effect |
|---|---|
| `--loadData` | Load `data/*.csv` at start-up. Without it MediTrack starts empty. |
| `--echo-input` | Print every answer after its question. Use it when piping answers from a file, so the output reads like a session. |
| `--help` | Print the usage. |
| `-Dmeditrack.dataDir=<folder>` | JVM option (before `-cp`): use another data folder. Default `data`. |
| `-Dmeditrack.clinicName=<name>` | JVM option: the clinic name in the banner. |

- `TestRunner` prints `PASS` or `FAIL` for each of its 238 checks and a summary. Its exit code is 1 if any check fails.
- `Main` exits with option 0, which offers to save to `data/` first. Ending the input (Ctrl+Z then Enter on Windows, Ctrl+D elsewhere) also exits cleanly.

## Example session

A real run, shortened: `...` marks repeated menus left out, and `<-` notes are not program output. It was started with `--loadData` on Friday 11 December 2026 at 15:08, so the reminder and the free slots depend on that time. The answers were piped in with `--echo-input`, which is why they appear after each question.

```text
==============================================================
 MediTrack 1.0.0 - Clinic & Appointment Management
 MediTrack Clinic | Java 21.0.13.1 | Fri 11 Dec 2026, 15:08
==============================================================
Loaded 8 doctors, 6 patients, 8 appointments, 3 bills from data/
  [reminder] A5008 starts in 18 h 51 min: Neha Gupta with Dr. Deepa Iyer, Sat 12 Dec 2026, 10:00

=== MAIN MENU ===
 1. Patients
 2. Doctors
 3. Appointments
 4. Billing
 5. Smart assistant (symptoms, free slots)
 6. Reports and analytics
 7. Save and load data
 8. Java concepts demo
 0. Exit
Choose an option: 3
...
Choose an option: 2                                                   <- List all appointments
All appointments (earliest first):
  A5001  Mon 07 Dec 2026, 09:00  Priya Sharma         Dr. Asha Nair            Consultation  COMPLETED
  A5002  Tue 08 Dec 2026, 10:00  Rahul Verma          Dr. Vikram Mehta         Consultation  COMPLETED
  A5003  Wed 09 Dec 2026, 11:00  Arjun Das            Dr. Arvind Menon         Emergency     COMPLETED
  A5007  Thu 10 Dec 2026, 12:00  Priya Sharma         Dr. Rohan Pillai         Consultation  CANCELLED
  A5008  Sat 12 Dec 2026, 10:00  Neha Gupta           Dr. Deepa Iyer           Consultation  CONFIRMED
  A5004  Mon 14 Dec 2026, 10:30  Meera Joshi          Dr. Kiran Rao            Consultation  CONFIRMED
  A5005  Tue 15 Dec 2026, 15:00  Neha Gupta           Dr. Sneha Kulkarni       Consultation  PENDING
  A5006  Wed 16 Dec 2026, 09:30  Sanjay Patel         Dr. Vikram Mehta         Follow-up     CONFIRMED
  (8 shown)
...
=== SMART ASSISTANT ===
Choose an option: 1
Describe the symptoms: chest pain and breathless on stairs
Patient ID, to consider their age (Enter to skip): P1006
Ranking:
  Cardiology        score 2  (chest pain, breathless)
Recommended doctors (most experienced first):
  1. D101   Dr. Vikram Mehta         Cardiology        Rs.  1200.00  20 yrs exp  available
Book an appointment with one of them? (y/n): y
Next free slots for Dr. Vikram Mehta:
  1. Fri 11 Dec 2026, 15:30
  2. Fri 11 Dec 2026, 16:00
  3. Fri 11 Dec 2026, 16:30
  4. Sat 12 Dec 2026, 09:00
  5. Sat 12 Dec 2026, 09:30
Pick a slot number, or type a date and time (yyyy-MM-dd HH:mm): 1
Type of visit:
  1. Consultation
  2. Follow-up
  3. Emergency
Choose 1-3: 1
  [notification] A5009 booked: Sanjay Patel with Dr. Vikram Mehta on Fri 11 Dec 2026, 15:30
Booked A5009 (PENDING). Confirm it from the Appointments menu.
...
=== APPOINTMENTS ===
Choose an option: 7
Confirm appointment ID: A5009
  [notification] A5009 confirmed: Sanjay Patel with Dr. Vikram Mehta on Fri 11 Dec 2026, 15:30
A5009 is now CONFIRMED.
  [reminder] A5009 starts in 0 h 21 min: Sanjay Patel with Dr. Vikram Mehta, Fri 11 Dec 2026, 15:30
...
Choose an option: 8
Complete appointment ID: A5009
  [notification] A5009 completed: Sanjay Patel with Dr. Vikram Mehta on Fri 11 Dec 2026, 15:30
A5009 is now COMPLETED.
It can now be billed from the Billing menu.
...
=== BILLING ===
Choose an option: 1
Appointment ID: A5009
  A5009  Fri 11 Dec 2026, 15:30  Sanjay Patel         Dr. Vikram Mehta         Consultation  COMPLETED
Billing plan:
  0. Best plan for this patient (chosen automatically)
  1. Standard - for every patient
  2. Senior citizen (20% off) - for patients aged 60 or more
  3. Insurance (70%, max Rs. 1500) - for patients with an insurance policy
Choose 0-3: 0                                     <- Sanjay is 72 and insured: insurance (840) beats senior (240)
--------------------------------------------------------
 MediTrack - Bill B9004
--------------------------------------------------------
 Appointment : A5009 (Consultation)
 Patient     : Sanjay Patel
 Doctor      : Dr. Vikram Mehta
 Issued      : Fri 11 Dec 2026, 15:08
 Billing plan: Insurance (70%, max Rs. 1500)
--------------------------------------------------------
 Consultation fee                               1200.00
 Subtotal                                       1200.00
 Discount                                       -840.00
 Tax (18%)                                        64.80
 TOTAL                                  Rs.      424.80
 Status: UNPAID
--------------------------------------------------------
Choose an option: 4
Bill ID: B9004
B9004 paid: Rs. 424.80
...
=== REPORTS ===
Choose an option: 1
Doctors: 8 | Patients: 6 | Appointments: 9 | Bills: 4
Appointments by status: {PENDING=1, CONFIRMED=3, COMPLETED=4, CANCELLED=1}
Average consultation fee: Rs. 850.00
Revenue (paid bills): Rs. 1545.80 | Outstanding (unpaid bills): Rs. 1132.80
Busiest doctor: Dr. Vikram Mehta
...
=== PATIENTS ===
Choose an option: 1
Name: Kavya Reddy
Age: abc
  age must be a whole number: 'abc'                                   <- every answer is checked, then asked again
Age: 31
Mobile number (10 digits): 12345
  phone must be a 10-digit mobile number starting with 6, 7, 8 or 9: '12345'
Mobile number (10 digits): 9876543216
Email (Enter to skip):
Insurance policy number (Enter if none):
Allergies, separated by commas (Enter if none): Peanuts, Latex
Add an emergency contact? (y/n): n
Registered P1007: Kavya Reddy
...
Choose an option: 5
Minimum age: 60
Maximum age: 120
  P1002  Rahul Verma             67 yrs  9876543211  allergies: none               insurance: none
  P1006  Sanjay Patel            72 yrs  9876543215  allergies: none               insurance: STAR-4455
  (2 shown)
...
=== MAIN MENU ===
Choose an option: 0
Save data to data/ before exiting? (y/n): n
Goodbye.
```

### Java concepts demo (menu option 8)

```text
-- 1. Inheritance and dynamic dispatch
  Doctor   getRole() = Doctor   getDisplayName() = Dr. Meera Iyer
  Patient  getRole() = Patient  getDisplayName() = Rahul Verma
  Both calls go through a Person reference; the JVM runs the Doctor or Patient override.

-- 2. Overridden generateBill() through the Payable interface
  Bill          -> Consultation subtotal  1000.00  tax  180.00  total  1180.00
  FollowUpBill  -> Follow-up    subtotal   500.00  tax   90.00  total   590.00
  EmergencyBill -> Emergency    subtotal  1500.00  tax  270.00  total  1770.00
  Same call, three behaviours: BillFactory picked the class from the appointment type.

-- 3. Deep copy vs shallow copy (Cloneable)
  original allergies : [Penicillin, Dust]   <- 'Dust' leaked in through the shallow copy
  shallow allergies  : [Penicillin, Dust]
  deep allergies     : [Penicillin, Pollen]
  original contact   : Anita Verma (Daughter), 9876500003   <- unchanged by the deep copy
  deep == original: false, deep.equals(original): true (same class and ID)
  Appointment.clone() also clones its patient: original patient is still 'Rahul Verma'

-- 4. Immutable BillSummary
  getLineItems().add(...) threw UnsupportedOperationException: the list cannot change.
  BillSummary is final, all fields are final, there are no setters: safe to share across threads.

-- 5. Static vs instance members, static blocks, Singletons
  MedicalEntity.getObjectsCreated() (static, one shared counter): 8
  doctor.getId() and patient.getId() (instance, one per object): 1, 2
  AppConfig was built by its static block at 2026-12-11T15:01:33; getInstance() == getInstance(): true

-- 6. Primitive types and casting
  int 67 / 10.0 = double 6.7; (int) 6.7 = 6
  Math.round(944.456 * 100) = long 94446; / 100.0 = double 944.46
  (char) ('A' + 2) = 'C'; (byte) 130 = -126

-- 7. Enum state machine (AppointmentStatus)
  PENDING   -> [CONFIRMED, CANCELLED]
  CONFIRMED -> [COMPLETED, CANCELLED]
  COMPLETED -> (final)
  CANCELLED -> (final)

-- 8. Class loaders (see docs/JVM_Report.md)
  com.airtribe.meditrack.Main -> app class loader
  java.sql.Date               -> platform class loader
  java.lang.String            -> null (null means the bootstrap class loader)
  parent of the app loader    -> platform

-- 9. Strategy applied to the same bill
  Standard plan total 1180.00, Senior citizen plan total 944.00 (patient is 67)
```

## Sample data

`data/` holds a small clinic, loaded with `--loadData`. Saving (option 7, or "y" at exit) overwrites these files.

| File | Content |
|---|---|
| `doctors.csv` | 8 doctors, one per specialization, D101 to D108 |
| `patients.csv` | 6 patients, P1001 to P1006: Priya (allergic to penicillin, with an emergency contact), Rahul (67, senior), Arjun (insured), Meera (8, a child), Neha, Sanjay (72, senior and insured) |
| `appointments.csv` | 8 appointments in December 2026, A5001 to A5008, covering every status and visit type |
| `bills.csv` | 3 bills, B9001 to B9003: standard (paid), senior citizen (unpaid), insurance on an emergency visit (paid) |

A CSV line looks like this. Commas inside a value are written as `%2C`, so `String.split(",")` always splits correctly:

```text
id,name,age,phone,email,insurancePolicy,allergies,contactName,contactRelation,contactPhone
1001,Priya Sharma,29,9876543210,priya.sharma@example.com,,Penicillin,Ravi Sharma,Brother,9876500001
```

## Project structure

```text
MediTrack/
├── README.md
├── .gitignore                    out/, .idea/, *.iml, *.ser
├── data/                         sample clinic: doctors.csv, patients.csv, appointments.csv, bills.csv
├── docs/
│   ├── Setup_Instructions.md     install the JDK, compile, run, IDE setup, with screenshots
│   ├── JVM_Report.md             class loader, memory areas, execution engine, JIT vs interpreter, WORA
│   ├── Design_Decisions.md       why the code is built the way it is
│   ├── images/                   screenshots used by Setup_Instructions.md
│   └── javadoc/                  generated API documentation (open index.html)
└── src/main/java/com/airtribe/meditrack/
    ├── Main.java                 the menu-driven console UI; --loadData, --echo-input, --help
    ├── ClinicContext.java        creates and connects the stores and services
    ├── ConceptsDemo.java         menu option 8: the Java concepts on sample objects
    ├── constants/    Constants (tax rate, clinic hours, limits, ID ranges, file names)
    ├── config/       AppConfig (eager Singleton, static block)
    ├── entity/       MedicalEntity (abstract), Person (abstract), Doctor, Patient, EmergencyContact,
    │                 Appointment, Bill, FollowUpBill, EmergencyBill, BillSummary (immutable),
    │                 Specialization, AppointmentStatus, AppointmentType (enums)
    ├── interfaces/   Searchable, Payable (with default and static methods)
    ├── service/      PatientService, DoctorService, AppointmentService, BillingService,
    │                 AnalyticsService (streams), PersistenceService (CSV + serialization)
    ├── billing/      BillingStrategy and 3 strategies (Strategy), BillFactory (Factory)
    ├── notification/ AppointmentObserver, AppointmentEvent, ConsoleNotificationObserver,
    │                 ReminderService (Observer + Timer/TimerTask)
    ├── persistence/  CsvMapper (Template Method), 4 mappers, DataSnapshot (serialization)
    ├── exception/    AppointmentNotFoundException (checked), InvalidDataException (unchecked)
    ├── util/         Validator, DateUtil, CSVUtil, IdGenerator (lazy Singleton), DataStore<T>,
    │                 AIHelper (rule-based assistant), ConsoleInput
    └── test/         TestRunner (238 checks, no JUnit), JitDemo (for the JVM report)
```

The brief's packages are all there. Two differences from its tree: the package `interface` is called **`interfaces`**, because `interface` is a reserved word and cannot be a package name; and four packages were added (`config`, `billing`, `notification`, `persistence`) so each package keeps one job. [Design_Decisions.md](docs/Design_Decisions.md#1-packages-and-structure) explains both.

## Class diagrams

The diagrams are written in [Mermaid](https://mermaid.js.org/), which GitHub draws automatically. In other editors you may need a Markdown preview with Mermaid support.

### Entities and interfaces

```mermaid
classDiagram
    direction TB

    class MedicalEntity {
        <<abstract>>
        -int id
        -LocalDateTime createdAt
        -AtomicInteger OBJECTS_CREATED$
        +getId() int
        +getDisplayId() String
        #getIdPrefix()* String
        +getSummary()* String
        +equals(Object) boolean
        +hashCode() int
    }
    class Searchable {
        <<interface>>
        +getSearchableFields() List~String~
        +matches(String) boolean
        +matchesAll(String...) boolean
    }
    class Payable {
        <<interface>>
        +calculateAmount() double
        +generateBill() BillSummary
        +isPaid() boolean
        +calculateTax(double) double
        +roundToTwoDecimals(double)$ double
    }
    class Person {
        <<abstract>>
        -String name
        -int age
        -String phone
        -String email
        +getRole()* String
        +getDisplayName() String
    }
    class Doctor {
        -Specialization specialization
        -double consultationFee
        -int yearsOfExperience
        -boolean available
        +setAge(int) void
        +clone() Doctor
    }
    class Patient {
        -ArrayList~String~ allergies
        -EmergencyContact emergencyContact
        -String insurancePolicyNumber
        +getAllergies() List~String~
        +clone() Patient
        +shallowCopy() Patient
        +compareTo(Patient) int
    }
    class EmergencyContact {
        -String name
        -String relation
        -String phone
        +clone() EmergencyContact
    }
    class Appointment {
        -Patient patient
        -Doctor doctor
        -LocalDateTime dateTime
        -AppointmentType type
        -String reason
        -double consultationFee
        -AppointmentStatus status
        +changeStatus(AppointmentStatus) void
        +clone() Appointment
        +shallowCopy() Appointment
    }
    class Bill {
        -Appointment appointment
        -BillingStrategy billingStrategy
        -LocalDateTime issuedAt
        -boolean paid
        +getBillType() String
        +calculateAmount() double
        +generateBill() BillSummary
        #buildSummary(List~LineItem~) BillSummary
        +markPaid() void
    }
    class FollowUpBill {
        +calculateAmount() double
        +generateBill() BillSummary
    }
    class EmergencyBill {
        +calculateAmount() double
        +generateBill() BillSummary
    }
    class BillSummary {
        <<immutable>>
        -List~LineItem~ lineItems
        -double subtotal
        -double discount
        -double tax
        -double total
        +toPrintable() String
    }
    class AppointmentStatus {
        <<enumeration>>
        PENDING
        CONFIRMED
        COMPLETED
        CANCELLED
        +canMoveTo(AppointmentStatus) boolean
    }
    class AppointmentType {
        <<enumeration>>
        CONSULTATION
        FOLLOW_UP
        EMERGENCY
    }
    class Specialization {
        <<enumeration>>
        GENERAL_MEDICINE
        CARDIOLOGY
        ...6 more
    }

    MedicalEntity <|-- Person
    MedicalEntity <|-- Appointment
    MedicalEntity <|-- Bill
    Person <|-- Doctor
    Person <|-- Patient
    Searchable <|.. Person
    Payable <|.. Bill
    Bill <|-- FollowUpBill
    Bill <|-- EmergencyBill
    Patient *-- EmergencyContact
    Appointment --> Patient
    Appointment --> Doctor
    Appointment --> AppointmentStatus
    Appointment --> AppointmentType
    Doctor --> Specialization
    Bill --> Appointment
    Bill ..> BillSummary : generates
```

### Services and patterns

```mermaid
classDiagram
    direction TB

    class Main {
        +main(String[])$ void
    }
    class ClinicContext
    class PatientService {
        +registerPatient(String, int, String, String) Patient
        +searchPatient(int) Optional~Patient~
        +searchPatient(String) List~Patient~
        +searchPatient(int, int) List~Patient~
        +searchPatient(Predicate) List~Patient~
        +updatePatient(...) Patient
        +deletePatient(int) Patient
    }
    class DoctorService {
        +BY_SPECIALIZATION$ Comparator
        +BY_FEE$ Comparator
        +addDoctor(...) Doctor
        +filterBySpecialization(Specialization) List~Doctor~
        +searchDoctors(String) List~Doctor~
    }
    class AppointmentService {
        -List~AppointmentObserver~ observers
        +bookAppointment(int, int, LocalDateTime, AppointmentType, String) Appointment
        +confirmAppointment(int) Appointment
        +completeAppointment(int) Appointment
        +cancelAppointment(int) Appointment
        +suggestSlots(int, LocalDate, int) List~LocalDateTime~
        +addObserver(AppointmentObserver) void
    }
    class BillingService {
        +generateBill(int) Bill
        +generateBill(int, BillingStrategy) Bill
        +markPaid(int) Bill
    }
    class AnalyticsService {
        +averageFeeBySpecialization() Map
        +appointmentsPerDoctor() Map
        +totalRevenue() double
    }
    class PersistenceService {
        +saveCsv(Path) DataCounts
        +loadCsv(Path) DataCounts
        +saveSnapshot(Path) DataCounts
        +loadSnapshot(Path) DataCounts
    }
    class DataStore~T~ {
        -LinkedHashMap items
        +add(T) void
        +findById(int) Optional~T~
        +findAll(Predicate) List~T~
        +removeIf(Predicate) int
    }
    class IdGenerator {
        <<lazy singleton>>
        +getInstance()$ IdGenerator
        +next(IdType) int
    }
    class AppConfig {
        <<eager singleton>>
        +getInstance()$ AppConfig
    }
    class AppointmentObserver {
        <<interface>>
        +onAppointmentEvent(AppointmentEvent, Appointment) void
    }
    class ConsoleNotificationObserver
    class ReminderService {
        -Timer timer
        -Queue~Reminder~ pending
        +start(long) void
        +checkUpcoming() int
        +drainReminders() List~String~
    }
    class BillingStrategy {
        <<interface>>
        +calculateDiscount(double, Patient) double
        +isApplicableTo(Patient) boolean
    }
    class BillFactory {
        +createBill(int, Appointment, BillingStrategy)$ Bill
        +bestStrategyFor(Appointment)$ BillingStrategy
    }
    class CsvMapper~T~ {
        <<abstract>>
        +toLines(Collection) List~String~
        +fromLines(List, String) List~T~
        #header()* String[]
        #toFields(T)* String[]
        #fromFields(String[])* T
    }
    class AIHelper {
        +recommendSpecializations(String, int)$ List~Recommendation~
        +suggestDoctors(String, int, Collection)$ DoctorSuggestion
        +suggestSlots(...)$ List~LocalDateTime~
    }

    Main --> ClinicContext
    Main --> AppConfig
    ClinicContext *-- PatientService
    ClinicContext *-- DoctorService
    ClinicContext *-- AppointmentService
    ClinicContext *-- BillingService
    ClinicContext *-- AnalyticsService
    ClinicContext *-- PersistenceService
    ClinicContext *-- ReminderService
    PatientService --> DataStore
    DoctorService --> DataStore
    AppointmentService --> DataStore
    BillingService --> DataStore
    PersistenceService --> DataStore
    PatientService --> IdGenerator
    AppointmentService --> PatientService
    AppointmentService --> DoctorService
    AppointmentService o-- AppointmentObserver : notifies
    AppointmentService ..> AIHelper : free slots
    AppointmentObserver <|.. ConsoleNotificationObserver
    AppointmentObserver <|.. ReminderService
    BillingService --> AppointmentService
    BillingService ..> BillFactory : creates bills
    BillFactory ..> BillingStrategy
    BillingStrategy <|.. StandardBillingStrategy
    BillingStrategy <|.. SeniorCitizenBillingStrategy
    BillingStrategy <|.. InsuranceBillingStrategy
    PersistenceService ..> CsvMapper
    CsvMapper <|-- DoctorCsvMapper
    CsvMapper <|-- PatientCsvMapper
    CsvMapper <|-- AppointmentCsvMapper
    CsvMapper <|-- BillCsvMapper
```

## Rules

Every rule lives in `Validator`, an entity, or a service, never in the menu, so the menu, the CSV loader and the tests all apply the same rules. A broken rule gives a clear message; the menu then asks again or returns to the menu.

**People**
- A name is 2 to 60 characters: letters, spaces, dots, apostrophes and hyphens, starting with a letter. Extra spaces are removed.
- Age is 0 to 120. A doctor is at least 23, and their years of experience are at most (age - 23).
- A phone is a 10-digit mobile number starting with 6 to 9. Spaces, hyphens and `+91` are accepted and removed.
- Email and insurance policy are optional; when given, they must be well formed.
- A patient or doctor who has appointments on record cannot be deleted. A doctor can be marked "not available" instead, which stops new bookings.

**Appointments**
- The patient and the doctor must exist, and the doctor must be available.
- The time must be in the future, at most 90 days ahead, not on Sunday, start between 09:00 and 16:30, and be on the hour or the half hour (30-minute slots).
- Neither the doctor nor the patient may already have a non-cancelled appointment at that time. A cancelled slot can be booked again.
- Status moves only PENDING to CONFIRMED to COMPLETED; PENDING and CONFIRMED can also become CANCELLED. COMPLETED and CANCELLED are final.
- The consultation fee is fixed when the appointment is booked.

**Bills**
- Only a COMPLETED appointment can be billed, and only once.
- A billing plan must apply to the patient (senior citizen: 60 or older; insurance: has a policy).
- A bill can be paid once.

**Files**
- A CSV file must start with the expected header and every line must have the right number of columns. Any error names the file and the line, and nothing is loaded.
- After loading, new IDs continue after the highest loaded ID.

## Billing

Subtotal (from the bill type), then the discount (from the plan), then 18% tax on the rest:

| Bill type (from the appointment type) | Subtotal |
|---|---|
| `Bill` (consultation) | the consultation fee |
| `FollowUpBill` (follow-up) | 50% of the fee |
| `EmergencyBill` (emergency) | the fee + a 50% surcharge |

| Plan | Discount | Who can use it |
|---|---|---|
| Standard | none | everyone |
| Senior citizen | 20% of the subtotal | patients aged 60 or more |
| Insurance | 70% of the subtotal, at most Rs. 1500 | patients with a policy number |

Worked examples with a fee of Rs. 1000 (all checked by `TestRunner`):

| Visit | Plan | Subtotal | Discount | Tax | Total |
|---|---|---|---|---|---|
| Consultation | Standard | 1000 | 0 | 180 | **1180** |
| Consultation | Senior citizen | 1000 | 200 | 144 | **944** |
| Consultation | Insurance | 1000 | 700 | 54 | **354** |
| Follow-up | Standard | 500 | 0 | 90 | **590** |
| Emergency | Insurance | 1500 | 1050 | 81 | **531** |
| Emergency, fee 3000 | Insurance | 4500 | 1500 (cap) | 540 | **3540** |

"Best plan" (option 0 when billing) calculates every plan the patient can use and picks the largest discount. For an insured 70-year-old it is insurance on a Rs. 1000 fee (700 against 200), but the senior discount on a Rs. 10,000 fee (2000 against the 1500 cap).

## Smart assistant

A rule-based assistant (`AIHelper`), so every answer can be explained:

1. Each specialization has symptom keywords, for example Cardiology: *chest pain, palpitations, breathless, blood pressure, heart, bp...* Option 3 in the assistant menu lists them all.
2. Keywords match **whole words**, longest first: "ear" does not match "heart", and "knee pain" is not counted again as "knee".
3. Each matched keyword is 1 point. A patient under 14 adds 3 points to Pediatrics.
4. The best-scoring specialization with an **available** doctor wins; its doctors are listed most experienced first, then cheapest. With no match, General Medicine is suggested.
5. You can book straight away: the symptoms become the appointment's reason, and the doctor's next 5 free slots are offered (working days and hours only, skipping booked slots and past times).

| Symptoms | Result |
|---|---|
| "chest pain and breathless on stairs" | Cardiology, score 2 (chest pain, breathless) |
| "itchy rash on both arms" | Dermatology |
| "fever and cough", patient aged 8 | Pediatrics (3 + 0) beats General Medicine (2) |
| "fever and cough", patient aged 30 | General Medicine |
| "feeling a bit odd" | General Medicine, score 0, "no specific symptom matched" |

## Design patterns

| Pattern | Where | Why |
|---|---|---|
| **Singleton** (eager) | `AppConfig` | Created once in a static block; the JVM makes class initialisation thread-safe, so `getInstance()` needs no lock. |
| **Singleton** (lazy) | `IdGenerator` | Created on first use, with double-checked locking on a `volatile` field. One generator, so IDs are never repeated. |
| **Factory** | `BillFactory` | Chooses `Bill`, `FollowUpBill` or `EmergencyBill` from the appointment type, finds a plan by code, and picks the best plan for a patient. Callers never name a bill class. |
| **Strategy** | `BillingStrategy` + 3 plans | The discount rule is swappable without touching any bill class. |
| **Observer** | `AppointmentService` (subject), `AppointmentObserver`, `ConsoleNotificationObserver`, `ReminderService` | New reactions to bookings are added without changing the service. |
| **Template Method** | `CsvMapper` | The steps of reading and writing a CSV file are fixed in `final` methods; each mapper supplies only its columns. |

SOLID, with examples, is in [Design_Decisions.md](docs/Design_Decisions.md#15-solid).

## Testing

`TestRunner` is a hand-written test runner (the brief says no JUnit) with 238 checks in 16 groups:

| Group | What it checks |
|---|---|
| 1. Validator and DateUtil | every input rule, strict dates and leap years, clinic hours (including a time near midnight), exception chaining |
| 2. Encapsulation, inheritance | rejected setters leave the object unchanged, read-only lists, defensive copies, constructor chaining, `Doctor.setAge` override |
| 3. Polymorphism and overloading | dynamic dispatch on `Person` and `Payable`, all four `searchPatient` overloads, default and static interface methods |
| 4. Deep vs shallow copy | changes through a deep copy stay in the copy; changes through a shallow copy reach the original |
| 5. Immutable BillSummary | final class, private final fields and no setters (checked with reflection), copied list, unmodifiable list |
| 6. Enums | the status state machine, `Specialization.fromText` |
| 7. DataStore\<T\> | duplicates, copies, `Iterable`, `Predicate<? super T>`, `Iterator.remove`, all-or-nothing `replaceAll` |
| 8. CRUD services | IDs, all-or-nothing updates, delete protection, sorting, filtering, search |
| 9. Appointments | every booking rule, the checked `AppointmentNotFoundException`, status changes, fee fixed at booking |
| 10. Billing | the worked examples above, factory classes, best plan, eligibility, paying once |
| 11. Observer and reminders | event order, a broken observer, removing an observer, 24-hour window, no duplicates, the real `Timer` thread |
| 12. Smart assistant | keyword matching, child bonus, fallback, unavailable doctors, slot suggestions across a Sunday |
| 13. Streams analytics | averages, groupings, per-doctor counts, revenue |
| 14. Persistence | CSV round trip with commas, semicolons and `%` in values; bad lines with file, line and cause chain; nothing loaded on error; serialization keeps object identity |
| 15. Concurrency | 8,000 unique IDs from 8 threads, one Singleton instance, a synchronized store, 8 threads booking one slot (exactly 1 wins) |
| 16. Static members and Singletons | static vs instance fields, static blocks, private constructors |

"Now" is fixed at Tuesday 1 December 2026, 08:00 with a `Clock`, so the results never depend on the day the tests are run. The tests write only to a temporary folder and delete it.

```text
== 9. Appointments
  PASS  a booking starts as PENDING with ID A5001
  PASS  the doctor's fee is copied into the appointment
  PASS  a time in the past is rejected  [appointment time must be in the future: Mon 30 Nov 2026, 10:00]
  PASS  a Sunday is rejected  [the clinic is closed on Sundays]
...
==============================================================
Result: 238 passed, 0 failed, 238 total (450 ms)
==============================================================
```

## Documentation

| Document | Content |
|---|---|
| [docs/Setup_Instructions.md](docs/Setup_Instructions.md) | Installing the JDK, `JAVA_HOME` and `PATH`, compiling and running in each shell, IDE setup, troubleshooting, with screenshots |
| [docs/JVM_Report.md](docs/JVM_Report.md) | Class loader (with a real class-loading log), runtime data areas, execution engine (with real bytecode and JIT logs), JIT vs interpreter timings, Write Once Run Anywhere |
| [docs/Design_Decisions.md](docs/Design_Decisions.md) | Why the code is built the way it is, alternatives, and limits |
| [docs/javadoc/index.html](docs/javadoc/index.html) | Generated JavaDoc for every class. Open it in a browser after cloning (GitHub shows the HTML source, not the page). |

## Where each requirement is demonstrated

| Brief item | Where to look |
|---|---|
| **1. Environment setup and JVM** | |
| Install and configure Java, with screenshots | [docs/Setup_Instructions.md](docs/Setup_Instructions.md), `docs/images/` |
| Class loader, runtime data areas, execution engine, JIT vs interpreter, WORA | [docs/JVM_Report.md](docs/JVM_Report.md); menu option 8 prints the class loaders; `test/JitDemo` |
| **2. Packages and Java basics** | |
| Base package and sub-packages | `com.airtribe.meditrack` with `entity`, `service`, `util`, `exception`, `interfaces`, `constants`, `test`, see [Project structure](#project-structure) |
| Access modifiers | `private` fields everywhere; `protected` constructors in `Person` and `MedicalEntity`, `protected` hooks in `Bill` and `CsvMapper`; `private` constructors in `Constants`, `Validator`, the Singletons |
| Static vs instance scope | `MedicalEntity.OBJECTS_CREATED` (static) vs `id` (instance); demo section 5; `TestRunner` group 16 |
| Static blocks and initialisation | `AppConfig`, `DateUtil` (daily slots), `AIHelper` (keyword patterns) |
| Primitive types and casting | `Payable.roundToTwoDecimals` (`long` to `double`), `Bill.percent` (`(int)` cast), demo section 6; the bytecode in the JVM report |
| **3. Core OOP** | |
| Encapsulation: private fields, getters/setters | every entity; setters validate; `getAllergies()` is read-only; `setEmergencyContact` copies |
| Centralised validation | `util/Validator`, used by constructors, setters, services, CSV loading and the menu |
| Inheritance: Person to Doctor, Patient | `entity/Person`, `Doctor`, `Patient` |
| `super`, `this`, constructor chaining | `Doctor(…6 args)` calls `this(…8 args)`, which calls `super(…)`; `Patient`, `Person`, `Appointment` likewise |
| Overloading `searchPatient()` by ID, name, age | `PatientService.searchPatient(int)`, `(String)`, `(int, int)`, plus `(Predicate)` |
| Overriding `generateBill()` | `Bill`, `FollowUpBill`, `EmergencyBill` |
| Dynamic dispatch | `List<Person>` and `List<Payable>` in `ConceptsDemo` and `TestRunner` group 3; `Searchable.matches` uses `Doctor`'s override of `getSearchableFields` |
| Abstract class `MedicalEntity` | `entity/MedicalEntity` (also `Person`, `CsvMapper`) |
| Interfaces `Payable`, `Searchable` with default methods | `interfaces/Payable` (default `calculateTax`, static `roundToTwoDecimals`), `interfaces/Searchable` (default `matches`, `matchesAll`); also `BillingStrategy` |
| Deep vs shallow copy, `Cloneable` for Patient and Appointment | `Patient.clone()` / `shallowCopy()`, `Appointment.clone()` / `shallowCopy()`; demo section 3; `TestRunner` group 4 |
| Immutable `BillSummary` | `entity/BillSummary`; demo section 4; `TestRunner` group 5 |
| Enums `Specialization`, `AppointmentStatus` | `entity/Specialization`, `entity/AppointmentStatus` (with its state machine), plus `AppointmentType` |
| Static blocks for config or counters | `AppConfig`, `DateUtil`, `AIHelper` |
| **4. Application logic** | |
| CRUD for patients and doctors | `PatientService`, `DoctorService`; menu options 1 and 2 |
| Appointments: create, view, cancel, with `AppointmentStatus` | `AppointmentService`; menu option 3 |
| Billing: Bill object, taxes, billing strategies | `entity/Bill` and subclasses, `billing/*`, `BillingService`; menu option 4 |
| Search for doctors and patients | `PatientService.searchPatient(...)`, `DoctorService.searchDoctors` / `filterBySpecialization` |
| Menu-driven console UI in `Main.java` | `Main` |
| `ArrayList`, `HashMap`, generic `DataStore<T>` | `util/DataStore` (`LinkedHashMap`), `ArrayList` throughout, `HashMap` in `PersistenceService`, `EnumMap` in `AnalyticsService` and `IdGenerator` |
| **5. Bonus features (all four done)** | |
| A. File I/O: CSV and serialization, try-with-resources, `CSVUtil` with `split(",")`, `--loadData` | `util/CSVUtil`, `persistence/*`, `service/PersistenceService`, `data/`, `Main --loadData`; menu option 7 |
| B. Singleton (eager and lazy), Factory, Observer | `AppConfig`, `IdGenerator`, `BillFactory`, `notification/*` |
| C. AI feature: doctor by symptoms, slot suggestions | `util/AIHelper`; menu option 5 |
| D. Streams and lambdas: filter by specialization, average fee, appointments per doctor | `DoctorService.filterBySpecialization`, `service/AnalyticsService`; menu option 6 |
| **Learning objectives** | |
| Collections, generics, comparators, iterators, `equals`/`hashCode` | `DataStore<T extends MedicalEntity>` (bounded type, wildcards, `Iterable`, `Iterator.remove`); `DoctorService.BY_FEE` (`Comparator`), `Patient implements Comparable`; `MedicalEntity.equals`/`hashCode` |
| Exceptions: custom, chaining, try-with-resources | `exception/*` (one checked, one unchecked); `Validator.parseInt`, `CsvMapper.fromLines` (chaining); `CSVUtil`, `PersistenceService` (try-with-resources); multi-catch in `Main.perform` |
| Concurrency: threads, synchronization, `AtomicInteger`, `TimerTask` | `ReminderService` (`Timer`, `TimerTask`, concurrent queue), `IdGenerator` (`AtomicInteger`), synchronized `DataStore` and booking, `volatile` status; `TestRunner` group 15 |
| Template Method | `persistence/CsvMapper` |
| Testing, JavaDoc, command-line usage | `test/TestRunner`; JavaDoc on every public class and method, HTML in `docs/javadoc`; `--loadData`, `--echo-input`, `--help` |

## Notes and limits

- Data lives in memory while the program runs and is written to disk only when you save (menu option 7, or "y" when exiting).
- The snapshot file (`data/meditrack.ser`) is binary and tied to the class versions, so it is not committed; the CSV files are.
- Money uses `double`, rounded to paise at every step, rather than `BigDecimal` ([why](docs/Design_Decisions.md#7-billing)).
- An appointment cannot be rescheduled (cancel and book again), every visit is one 30-minute slot, and all doctors share the clinic's hours.
- There are no user accounts or permissions.

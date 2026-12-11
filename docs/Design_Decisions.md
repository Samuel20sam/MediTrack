# Design Decisions

The choices made while building MediTrack, why each was made, and what was considered instead. The headings follow the order of the brief.

## Contents

- [1. Packages and structure](#1-packages-and-structure)
- [2. The class hierarchy](#2-the-class-hierarchy)
- [3. IDs and overloaded search](#3-ids-and-overloaded-search)
- [4. Validation and encapsulation](#4-validation-and-encapsulation)
- [5. Exceptions](#5-exceptions)
- [6. Appointments](#6-appointments)
- [7. Billing](#7-billing)
- [8. Cloning](#8-cloning)
- [9. Immutability](#9-immutability)
- [10. Singletons and static initialisation](#10-singletons-and-static-initialisation)
- [11. Notifications and concurrency](#11-notifications-and-concurrency)
- [12. Persistence](#12-persistence)
- [13. The smart assistant](#13-the-smart-assistant)
- [14. Testing](#14-testing)
- [15. SOLID](#15-solid)
- [16. Limits and possible next steps](#16-limits-and-possible-next-steps)

## 1. Packages and structure

**The brief's layout is followed, with one forced change.** The brief names a package `interface`, but `interface` is a reserved word in Java, so `package com.airtribe.meditrack.interface;` does not compile. The package is called **`interfaces`**.

**`test` lives in `src/main/java`**, as the brief's tree shows, so `TestRunner` is compiled with everything else and run with the same `-cp out`. In a Maven or Gradle project it would go to `src/test/java`.

**Four packages were added**, each for one job that does not fit the brief's packages:

| Package | Why it exists |
|---|---|
| `config` | `AppConfig`, the eager Singleton the brief asks for. `constants` holds fixed values; `config` holds values decided when the program starts. |
| `billing` | The Strategy and Factory classes. They are not entities, and putting them in `service` would mix "how to calculate" with "what the clinic does". |
| `notification` | The Observer interface, its two observers, and the reminder timer. |
| `persistence` | The CSV mappers and the serialization snapshot. `CSVUtil` stays in `util` as the brief says; it only reads, writes and splits lines, while the mappers know what the columns mean. |

**`ClinicContext`** creates every store and service and connects them. `Main` and `TestRunner` both use it, so the tests run against exactly the same wiring as the program.

## 2. The class hierarchy

```text
MedicalEntity (abstract: id, createdAt, equals/hashCode, getSummary())
├── Person (abstract: name, age, phone, email; Searchable)
│   ├── Doctor
│   └── Patient
├── Appointment
└── Bill (Payable)
    ├── FollowUpBill
    └── EmergencyBill
```

- **`MedicalEntity` is the common base of everything stored**, not only of people. That lets the generic `DataStore<T extends MedicalEntity>` call `getId()` on any item, and gives one `equals`/`hashCode` for all of them.
- **Equality is "same class and same ID".** Two `Patient` objects with ID 1001 are equal even if one is a clone. A `Doctor` and a `Patient` can never be equal, because `getClass()` is compared rather than `instanceof`, so `equals` stays symmetric.
- **`Person` is abstract**: there is no plain "person" at the clinic. It forces `getRole()` on its subclasses, which is how dynamic dispatch is shown.
- **Constructors call `Validator` directly, never the setters.** Calling an overridable method from a constructor is risky: `Doctor` overrides `setAge`, and that override would run before `Doctor`'s own fields were set.

## 3. IDs and overloaded search

**IDs are `int`s with a letter only for display** (D101, P1001, A5001, B9001). Each entity type has its own counter in `IdGenerator`, starting at a different number, so an ID can be read at a glance and typed in either form (`P1001` or `1001`).

The brief asks for `searchPatient()` **overloaded by ID, name and age**. With an `int` ID, `searchPatient(int id)` and `searchPatient(int age)` would have the same signature, which Java does not allow. (With `String` IDs, name and ID would clash in the same way.) So the overloads are:

| Signature | Meaning |
|---|---|
| `searchPatient(int id)` | by ID, returns `Optional<Patient>` |
| `searchPatient(String name)` | by name, case-insensitive "contains" |
| `searchPatient(int minAge, int maxAge)` | by age range; an exact age is `(30, 30)` |
| `searchPatient(Predicate<Patient> rule)` | any rule as a lambda, for example `Patient::hasInsurance` |

The services check every field **before** taking an ID, so a rejected registration does not leave a gap in the numbering.

## 4. Validation and encapsulation

- **One `Validator` class holds every rule.** Constructors, setters, the services, the CSV loader and the console all call it, so "a phone is 10 digits starting with 6 to 9" is written once.
- **Each validator returns the cleaned value** (trimmed, `+91` removed, email lower-cased), so `this.phone = Validator.validatePhone(phone)` validates and normalises in one line.
- **Updates are all-or-nothing.** `PatientService.updatePatient` validates every new value into local variables first and only then calls the setters. An update with a good name and a bad phone changes nothing.
- **No internal mutable state leaks out.** `getAllergies()` returns a read-only view; `setEmergencyContact()` stores a copy; `DataStore.findAll()` returns a new list.
- **The console validates each answer as it is typed** (`ConsoleInput.readValid`) and asks again, so one typo does not throw away a whole form.

## 5. Exceptions

| Exception | Kind | Why |
|---|---|---|
| `InvalidDataException` | **unchecked** (`RuntimeException`) | Bad input can come from anywhere (a constructor, a setter, a CSV line), and the caller can usually only show the message. A checked exception would have to be declared on almost every method, including inside lambdas, where checked exceptions are awkward. |
| `AppointmentNotFoundException` | **checked** (`Exception`) | Looking up an appointment by ID is a normal operation that can fail, and every caller should decide what to do about it. Being checked, it cannot be forgotten: `getAppointment`, `confirmAppointment`, `generateBill` and the others declare `throws AppointmentNotFoundException`. |

**Chaining keeps the cause.** `Validator.parseInt` wraps the `NumberFormatException`; `DateUtil.parseDate` wraps the `DateTimeParseException`; `CsvMapper` wraps any error in "`patients.csv line 3: ...`". So a bad CSV file gives an error with three levels: file and line, then the field, then the original Java exception. `TestRunner` checks the whole chain.

**`Main.perform` catches errors per action** (with a multi-catch for the two custom exceptions), so a failed action prints `Error: ...` and the menu carries on. Only the end of input stops the program, and it does so cleanly.

## 6. Appointments

- **An appointment holds references to its `Patient` and `Doctor`**, not just their IDs. Code reads `appointment.getPatient().getName()` without a lookup, and a patient's new phone number is seen everywhere at once. The CSV files store IDs, and the loader links the objects again.
- **The fee is copied at booking time.** If a doctor's fee goes from 1000 to 1500, an appointment booked at 1000 is still billed at 1000.
- **The status is an enum that knows its own rules.** `AppointmentStatus.canMoveTo(next)` is the only place that defines PENDING to CONFIRMED to COMPLETED, with CANCELLED possible from the first two. `Appointment.changeStatus` refuses anything else.
- **Booking rules:** in the future, at most 90 days ahead, not on Sunday, between 09:00 and 16:30, on a 30-minute boundary; the doctor is available; neither the doctor nor the patient has another non-cancelled appointment at that time. A cancelled slot can be booked again.
- **Deleting is restricted.** A patient or doctor with appointments on record cannot be deleted, so history never points at a missing person; a doctor can be marked "not available" instead. Only cancelled appointments can be removed, and since they are never billed, no bill points at a removed appointment.

## 7. Billing

Billing combines two independent choices:

| Question | Decided by | Pattern | Options |
|---|---|---|---|
| *What* is charged? | the appointment type | **Factory** (`BillFactory.createBill`) | `Bill` (full fee), `FollowUpBill` (half), `EmergencyBill` (fee + 50%) |
| *What discount* applies? | the patient | **Strategy** (`BillingStrategy`) | Standard, Senior citizen (20% off at 60+), Insurance (70%, at most Rs. 1500) |

Keeping them apart means 3 classes plus 3 strategies cover all 9 combinations, instead of 9 subclasses.

- **`generateBill()` is overridden** in `FollowUpBill` and `EmergencyBill`, each with its own line items, as the brief asks. The arithmetic (subtotal, discount, tax, total) is in `Bill.buildSummary`, which is `final`, so no subclass can calculate tax differently by mistake.
- **"Best plan" is calculated, not assumed.** `BillFactory.bestStrategyFor` tries every plan the patient is eligible for and keeps the largest discount. For an insured senior, insurance wins on a 1000 fee (700 against 200), but the senior discount wins on a 10,000 fee (2000 against the 1500 cap).
- **A plan the patient is not eligible for is refused** with a message, rather than silently giving no discount.
- **Bills store facts, not amounts.** `bills.csv` keeps the appointment, plan, issue time and paid flag; the amounts are recalculated by the bill classes. Saved totals therefore can never disagree with the rules.
- **Money is a `double`, rounded to paise** with `Payable.roundToTwoDecimals` at every step. `BigDecimal` is the professional choice for money; `double` with explicit rounding keeps the code readable for this course, and for amounts this small, rounding to paise at each step keeps every printed amount correct.
- **Tax** is 18% of the amount after the discount, set in `Constants.TAX_RATE`.

## 8. Cloning

The brief asks for `Cloneable` on `Patient` and `Appointment` with correct deep copies.

- `Patient.clone()` calls `super.clone()` (which copies fields one by one), then replaces the two mutable fields: a new `ArrayList` of allergies and a clone of the `EmergencyContact`.
- `Appointment.clone()` clones its patient (deeply) and its doctor. `LocalDateTime`, `String`, enums and primitives are immutable, so sharing them is safe.
- `Doctor` and `EmergencyContact` are `Cloneable` too, because `Appointment` and `Patient` need to copy them. Their fields are all immutable, so `super.clone()` is already a complete copy.
- **`shallowCopy()`** exists on `Patient` and `Appointment` only to show the difference: changes through a shallow copy's list show up in the original. Menu option 8 and `TestRunner` demonstrate both.
- `clone()` overrides return the subclass type (covariant return), so no cast is needed, and they turn the impossible `CloneNotSupportedException` into an `AssertionError`.

A copy constructor (`new Patient(other)`) is usually preferred to `Cloneable` in modern Java; `Cloneable` was used because the brief asks for it.

## 9. Immutability

`BillSummary` is the immutable class: `final` class, `private final` fields, no setters, the line-item list copied with `List.copyOf` (which also makes it unmodifiable), and the line items themselves a `record`. Because it can never change, it is thread-safe and can be handed out freely. Paying a bill does not change an old summary; `generateBill()` simply returns a new one that says PAID. `TestRunner` checks all of this, partly by reflection.

## 10. Singletons and static initialisation

| Class | Kind | How |
|---|---|---|
| `AppConfig` | **eager** | `private static final AppConfig INSTANCE`, assigned in a `static { }` block. The JVM runs a class's static initialisation once and makes it thread-safe, so no lock is needed. |
| `IdGenerator` | **lazy** | created on the first `getInstance()` call, with double-checked locking on a `volatile` field: the first check avoids locking on every call, the second (inside `synchronized`) stops two threads creating two instances. |

An `enum` with one constant is the simplest thread-safe Singleton; the class versions were chosen because the brief asks for eager and lazy examples.

Other static blocks: `DateUtil` builds the 16 daily slots once, and `AIHelper` compiles all keyword patterns once.

## 11. Notifications and concurrency

**Observer.** `AppointmentService` keeps a list of `AppointmentObserver`s and calls them after a booking or status change. `ConsoleNotificationObserver` prints a notification; `ReminderService` checks for reminders. `AppointmentObserver` is a functional interface, so tests use a lambda as an observer. A throwing observer is caught and reported, so it cannot stop the others or undo the change.

**Reminders run on a background thread.** `ReminderService.start` schedules a `TimerTask` on a daemon `Timer` thread every 30 seconds. To keep the console readable, the timer thread only **queues** messages, and the console thread prints them before it shows a menu. This is a producer-consumer arrangement between two threads.

What makes it safe:

| Shared data | Protection |
|---|---|
| The `DataStore` maps | every method is `synchronized`, and `findAll()` returns a copy |
| An appointment's status, written by the console and read by the timer | `volatile`, so a change is visible to the other thread at once |
| The reminder queue and the "already reminded" set | `ConcurrentLinkedQueue` and `ConcurrentHashMap.newKeySet()` |
| Counters (IDs, reminders created) | `AtomicInteger` |
| Check-then-book | `bookAppointment` is `synchronized`; `TestRunner` starts 8 threads booking the same slot and checks that exactly 1 succeeds |
| The observer list | `CopyOnWriteArrayList`, so observers can be added during a notification |

An exception inside a `TimerTask` would silently kill the `Timer` thread, so `run()` catches and reports it.

**A `Clock` is injected** into the services. The program uses the system clock; tests use a fixed one (Tuesday 1 December 2026, 08:00), so "is this in the future?" and "is this within 24 hours?" give the same answer every day.

## 12. Persistence

**CSV is the main format**, as the brief asks: four readable files, written and read with `try-with-resources`, and split with `String.split(",")`.

- **Escaping.** A plain `split(",")` breaks on a value such as "fever, cough". Before writing, `% , CR LF` become `%25 %2C %0D %0A`; after splitting, each value is decoded. A written line therefore contains a comma only between columns. Quoting (`"fever, cough"`) is the usual CSV answer, but it cannot be read with `split(",")`.
- **Lists in one column** (allergies) are joined with `;`, and each item's own `%` and `;` are encoded first.
- **The header is checked**, blank lines are skipped, a byte-order mark is ignored, and the number of columns must match. Any error names the file and line.
- **Loading is all-or-nothing.** All four files are parsed and linked first; the stores are replaced only if everything is valid. A bad line never leaves the program with half the data.
- **After loading, `IdGenerator` continues after the highest loaded ID**, so new records never reuse an ID.
- **Template Method.** `CsvMapper` fixes the steps of reading and writing in `final` methods; each mapper supplies only its columns.

**Java serialization is the second format**: one `DataSnapshot` object holding all four lists, written with `ObjectOutputStream`. Every stored class is `Serializable` with a `serialVersionUID`. Serialization keeps object identity (an appointment and the patient list share one `Patient` object after loading), which the CSV loader has to rebuild by ID. The snapshot is binary and tied to the class versions, so `*.ser` is in `.gitignore`, while the readable CSV sample data is committed.

## 13. The smart assistant

The brief's AI feature is "rule-based doctor recommendation by symptoms" and "auto-suggest appointment slots". `AIHelper` does both with plain rules and no network:

- Each specialization has a keyword list. Keywords match **whole words only** (`\bear\b` does not match "heart"), and **longest first**, with a match removed before shorter keywords are tried, so "knee pain" is not counted again as "knee".
- Each matched keyword is worth 1 point; a patient under 14 adds 3 points to Pediatrics. Three, not two, so a child with "fever and cough" (2 points for General Medicine) still goes to a pediatrician.
- The answer shows **why** (the matched keywords), lists only **available** doctors, most experienced first, and falls back to General Medicine when nothing matches or no matching doctor is available.
- **Slot suggestions** walk forward from today through working days and slots, skipping Sundays, past times and the doctor's booked slots. The booking screen shows the next 5, so the user can type `1` instead of a date and time.

## 14. Testing

`TestRunner` is a small hand-written test runner, because the brief says "no JUnit": `check`, `checkEquals`, `checkClose` and `checkThrows`, with PASS/FAIL lines, a summary and exit code 1 on failure. It has 238 checks in 16 groups, one per topic of the brief. It needs no network, fixes the clock, and writes only to a temporary folder that it deletes afterwards.

Two problems were found and fixed while writing the tests:

1. **A semicolon was escaped twice.** The first CSV version escaped `;` both in list items and in every column, so a normal allergy list `Penicillin;Dust` was written as `Penicillin%3BDust`. It still loaded correctly, but the file was hard to read. Now only list items escape `;`.
2. **A child bonus of 2 caused a tie.** "Fever and cough" for an 8-year-old gave General Medicine 2 and Pediatrics 2, and the tie went to General Medicine. The bonus is now 3.

Running the program with input piped from PowerShell showed a third problem: PowerShell adds a byte-order mark to piped text, so the first answer was read as `?8` instead of `8`. `ConsoleInput` now removes it.

## 15. SOLID

| Principle | In MediTrack |
|---|---|
| **Single responsibility** | `Validator` only checks rules; `CSVUtil` only reads, writes and splits lines; each `CsvMapper` only converts one type; `AnalyticsService` only reports; `Main` only talks to the user. |
| **Open/closed** | A new billing plan is a new `BillingStrategy` class; a new reaction to appointments is a new `AppointmentObserver`; a new file format for an entity is a new `CsvMapper`. No existing class changes. |
| **Liskov substitution** | Any `Bill` subclass works wherever a `Bill` or `Payable` is expected; any `Person` wherever a `Person` is. `TestRunner` runs the same calls on all three bill types. |
| **Interface segregation** | `Searchable` and `Payable` are small and separate: a `Patient` is searchable but not payable; a `Bill` is payable but not searchable. |
| **Dependency inversion** | Services receive their stores, the ID generator and the `Clock` through their constructors; `ReminderService` receives a `Supplier` of appointments rather than a concrete store; bills depend on the `BillingStrategy` interface. |

## 16. Limits and possible next steps

- Data lives in memory and is saved only when asked (or when confirmed at exit). A database would replace `DataStore` and the CSV files.
- Searches scan every record, which is fine for a clinic of this size.
- An appointment cannot be rescheduled; it is cancelled and booked again.
- Every appointment is one 30-minute slot, and all doctors share the same hours.
- There are no user accounts or permissions.
- Money uses `double` with rounding rather than `BigDecimal` (see section 7).

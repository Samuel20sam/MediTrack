package com.airtribe.meditrack.constants;

import java.time.DayOfWeek;

/**
 * Application-wide constants: billing rates, clinic hours, validation limits, ID ranges and file names.
 *
 * <p>Every field is {@code public static final}. {@code static} means the value belongs to the class, so
 * there is one shared copy and no object is needed to read it. {@code final} means it can never be
 * reassigned. The class is {@code final} and its constructor is private, so it can be neither extended
 * nor instantiated.</p>
 */
public final class Constants {

    /** Not instantiable: read the constants directly, for example {@code Constants.TAX_RATE}. */
    private Constants() {
    }

    // ---------------------------------------------------------------- Application

    /** Application name, printed in the banner and on bills. */
    public static final String APP_NAME = "MediTrack";

    /** Application version. */
    public static final String APP_VERSION = "1.0.0";

    /** Currency label used when printing amounts. */
    public static final String CURRENCY = "Rs.";

    // ---------------------------------------------------------------- Billing

    /** Tax added to every bill after discounts: 18%. */
    public static final double TAX_RATE = 0.18;

    /** Extra charge on an emergency appointment: 50% of the consultation fee. */
    public static final double EMERGENCY_SURCHARGE_RATE = 0.50;

    /** A follow-up visit costs this share of the consultation fee: 50%. */
    public static final double FOLLOW_UP_RATE = 0.50;

    /** Patients of this age or older can use senior citizen billing. */
    public static final int SENIOR_CITIZEN_AGE = 60;

    /** Senior citizen discount: 20% of the subtotal. */
    public static final double SENIOR_CITIZEN_DISCOUNT_RATE = 0.20;

    /** Share of the subtotal an insurer covers: 70%. */
    public static final double INSURANCE_COVERAGE_RATE = 0.70;

    /** The most an insurer covers on one bill. */
    public static final double INSURANCE_COVERAGE_CAP = 1500.0;

    // ---------------------------------------------------------------- Clinic hours

    /** The first slot starts at 09:00. */
    public static final int OPENING_HOUR = 9;

    /** The last slot ends at 17:00, so it starts at 16:30. */
    public static final int CLOSING_HOUR = 17;

    /** Length of one appointment slot in minutes. */
    public static final int SLOT_MINUTES = 30;

    /** The clinic is closed on this day. */
    public static final DayOfWeek WEEKLY_OFF = DayOfWeek.SUNDAY;

    /** Appointments can be booked at most this many days ahead. */
    public static final int MAX_BOOKING_DAYS_AHEAD = 90;

    /** Children younger than this are matched to Pediatrics by the smart assistant. */
    public static final int CHILD_AGE_LIMIT = 14;

    /**
     * Extra points Pediatrics gets for a child. Three, so a child with two general symptoms such as
     * "fever and cough" (2 points for General Medicine) is still sent to a pediatrician.
     */
    public static final int CHILD_PEDIATRICS_BONUS = 3;

    // ---------------------------------------------------------------- Reminders

    /** A confirmed appointment gets a reminder when it starts within this many hours. */
    public static final long REMINDER_WINDOW_HOURS = 24L;

    /** How often the background reminder task checks for upcoming appointments. */
    public static final long REMINDER_CHECK_INTERVAL_MS = 30_000L;

    // ---------------------------------------------------------------- Validation limits

    /** Youngest valid age. */
    public static final int MIN_AGE = 0;

    /** Oldest valid age. */
    public static final int MAX_AGE = 120;

    /** Youngest valid age for a doctor. */
    public static final int MIN_DOCTOR_AGE = 23;

    /** Longest name allowed. */
    public static final int MAX_NAME_LENGTH = 60;

    /** Longest free text allowed, such as an appointment reason. */
    public static final int MAX_TEXT_LENGTH = 200;

    /** Longest allergy name allowed. */
    public static final int MAX_ALLERGY_LENGTH = 40;

    /** Lowest consultation fee allowed. */
    public static final double MIN_CONSULTATION_FEE = 100.0;

    /** Highest consultation fee allowed. */
    public static final double MAX_CONSULTATION_FEE = 50_000.0;

    // ---------------------------------------------------------------- First ID of each entity type

    /** Doctors are numbered from D101. */
    public static final int FIRST_DOCTOR_ID = 101;

    /** Patients are numbered from P1001. */
    public static final int FIRST_PATIENT_ID = 1001;

    /** Appointments are numbered from A5001. */
    public static final int FIRST_APPOINTMENT_ID = 5001;

    /** Bills are numbered from B9001. */
    public static final int FIRST_BILL_ID = 9001;

    // ---------------------------------------------------------------- Files

    /** Folder the CSV files and the snapshot are saved in, relative to the working directory. */
    public static final String DEFAULT_DATA_DIR = "data";

    /** CSV file with doctors. */
    public static final String DOCTORS_FILE = "doctors.csv";

    /** CSV file with patients. */
    public static final String PATIENTS_FILE = "patients.csv";

    /** CSV file with appointments. */
    public static final String APPOINTMENTS_FILE = "appointments.csv";

    /** CSV file with bills. */
    public static final String BILLS_FILE = "bills.csv";

    /** Java serialization snapshot of all data. */
    public static final String SNAPSHOT_FILE = "meditrack.ser";

    // ---------------------------------------------------------------- Formats

    /** Date format for input and files. {@code uuuu} is used so strict parsing rejects 2026-02-30. */
    public static final String DATE_PATTERN = "uuuu-MM-dd";

    /** Date and time format for input and files. */
    public static final String DATE_TIME_PATTERN = "uuuu-MM-dd HH:mm";

    /** Separator between CSV columns. */
    public static final String CSV_SEPARATOR = ",";

    /** Separator between items of a list inside one CSV column, such as allergies. */
    public static final String LIST_SEPARATOR = ";";
}

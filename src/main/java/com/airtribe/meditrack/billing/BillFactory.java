package com.airtribe.meditrack.billing;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.EmergencyBill;
import com.airtribe.meditrack.entity.FollowUpBill;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.Validator;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * <b>Factory pattern:</b> the one place that decides which {@link Bill} class to create, and which
 * {@link BillingStrategy} matches a code or suits a patient best.
 *
 * <p>Callers ask for "a bill for this appointment" and get a {@link Bill}, {@link FollowUpBill} or
 * {@link EmergencyBill} depending on the appointment type, without naming any of those classes.</p>
 */
public final class BillFactory {

    private static final BillingStrategy STANDARD = new StandardBillingStrategy();

    /** Every billing plan the clinic offers, in menu order. */
    private static final List<BillingStrategy> STRATEGIES =
            List.of(STANDARD, new SeniorCitizenBillingStrategy(), new InsuranceBillingStrategy());

    private BillFactory() {
    }

    /**
     * Creates an unpaid bill issued now, of the class that matches the appointment type.
     *
     * @param billId      a new bill ID
     * @param appointment the appointment
     * @param strategy    the billing plan
     * @return a Bill, FollowUpBill or EmergencyBill
     */
    public static Bill createBill(int billId, Appointment appointment, BillingStrategy strategy) {
        return createBill(billId, appointment, strategy, LocalDateTime.now(), false);
    }

    /**
     * Creates a bill of the class that matches the appointment type, with every value given.
     *
     * @param billId      the bill ID
     * @param appointment the appointment
     * @param strategy    the billing plan
     * @param issuedAt    when it was issued
     * @param paid        whether it has been paid
     * @return a Bill, FollowUpBill or EmergencyBill
     */
    public static Bill createBill(int billId, Appointment appointment, BillingStrategy strategy,
                                  LocalDateTime issuedAt, boolean paid) {
        Validator.requireNonNull(appointment, "appointment");
        return switch (appointment.getType()) {
            case CONSULTATION -> new Bill(billId, appointment, strategy, issuedAt, paid);
            case FOLLOW_UP -> new FollowUpBill(billId, appointment, strategy, issuedAt, paid);
            case EMERGENCY -> new EmergencyBill(billId, appointment, strategy, issuedAt, paid);
        };
    }

    /** {@return every billing plan, in menu order (an unmodifiable list)} */
    public static List<BillingStrategy> allStrategies() {
        return STRATEGIES;
    }

    /** {@return the plan with no discount} */
    public static BillingStrategy standard() {
        return STANDARD;
    }

    /**
     * Finds a plan by its code, as stored in {@code bills.csv}.
     *
     * @param code for example {@code INSURANCE}
     * @return the plan
     */
    public static BillingStrategy strategyFor(String code) {
        String value = Validator.requireText(code, "billing plan");
        return STRATEGIES.stream()
                .filter(strategy -> strategy.getCode().equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new InvalidDataException("unknown billing plan '" + value + "'"));
    }

    /**
     * Picks the plan that gives this appointment's patient the largest discount, among the plans that
     * apply to them. The subtotal comes from a temporary bill of the right type, so the bill classes stay
     * the only place where amounts are calculated.
     *
     * @param appointment the appointment to bill
     * @return the best plan; Standard if nothing else applies
     */
    public static BillingStrategy bestStrategyFor(Appointment appointment) {
        Patient patient = appointment.getPatient();
        double subtotal = createBill(appointment.getId(), appointment, STANDARD).calculateAmount();
        return STRATEGIES.stream()
                .filter(strategy -> strategy.isApplicableTo(patient))
                .max(Comparator.comparingDouble(strategy -> strategy.calculateDiscount(subtotal, patient)))
                .orElse(STANDARD);
    }
}

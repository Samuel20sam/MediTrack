package com.airtribe.meditrack.billing;

import com.airtribe.meditrack.entity.Patient;

import java.io.Serializable;

/**
 * <b>Strategy pattern:</b> how the discount on a bill is calculated. A bill holds one strategy and calls
 * it without knowing which one it is, so a new billing plan is a new class and no bill changes.
 *
 * <p>Strategies are {@link Serializable} because a bill keeps its strategy when it is saved.</p>
 */
public interface BillingStrategy extends Serializable {

    /** {@return a stable code saved in the CSV file, for example {@code SENIOR_CITIZEN}} */
    String getCode();

    /** {@return the readable name printed on the bill} */
    String getName();

    /**
     * Returns the discount for this patient. Zero if the plan does not apply to them.
     *
     * @param subtotal the amount before discount and tax
     * @param patient  the patient being billed
     * @return the discount in rupees
     */
    double calculateDiscount(double subtotal, Patient patient);

    /**
     * Returns true if the patient may use this plan. Most plans apply to everyone, so this is a
     * {@code default} method that plans with a rule override.
     *
     * @param patient the patient
     * @return true if the plan applies
     */
    default boolean isApplicableTo(Patient patient) {
        return true;
    }

    /** {@return who may use this plan, for menus} */
    default String getEligibility() {
        return "every patient";
    }
}

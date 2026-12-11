package com.airtribe.meditrack.billing;

import com.airtribe.meditrack.entity.Patient;

/** No discount: the patient pays the subtotal plus tax. */
public class StandardBillingStrategy implements BillingStrategy {

    private static final long serialVersionUID = 1L;

    /** Creates the plan. It has no state, so one instance can be shared. */
    public StandardBillingStrategy() {
    }

    @Override
    public String getCode() {
        return "STANDARD";
    }

    @Override
    public String getName() {
        return "Standard";
    }

    @Override
    public double calculateDiscount(double subtotal, Patient patient) {
        return 0.0;
    }
}

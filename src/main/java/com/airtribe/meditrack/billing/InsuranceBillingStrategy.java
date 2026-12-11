package com.airtribe.meditrack.billing;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Patient;

/** The insurer covers 70% of the subtotal, at most Rs. 1500 per bill. Only for insured patients. */
public class InsuranceBillingStrategy implements BillingStrategy {

    private static final long serialVersionUID = 1L;

    /** Creates the plan. It has no state, so one instance can be shared. */
    public InsuranceBillingStrategy() {
    }

    @Override
    public String getCode() {
        return "INSURANCE";
    }

    @Override
    public String getName() {
        return String.format("Insurance (%d%%, max %s %.0f)", Math.round(Constants.INSURANCE_COVERAGE_RATE * 100),
                Constants.CURRENCY, Constants.INSURANCE_COVERAGE_CAP);
    }

    @Override
    public double calculateDiscount(double subtotal, Patient patient) {
        if (!isApplicableTo(patient)) {
            return 0.0;
        }
        return Math.min(subtotal * Constants.INSURANCE_COVERAGE_RATE, Constants.INSURANCE_COVERAGE_CAP);
    }

    @Override
    public boolean isApplicableTo(Patient patient) {
        return patient.hasInsurance();
    }

    @Override
    public String getEligibility() {
        return "patients with an insurance policy";
    }
}

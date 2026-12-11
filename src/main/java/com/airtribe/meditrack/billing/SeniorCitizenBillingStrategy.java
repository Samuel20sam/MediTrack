package com.airtribe.meditrack.billing;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Patient;

/** 20% off the subtotal for patients aged 60 or more. */
public class SeniorCitizenBillingStrategy implements BillingStrategy {

    private static final long serialVersionUID = 1L;

    /** Creates the plan. It has no state, so one instance can be shared. */
    public SeniorCitizenBillingStrategy() {
    }

    @Override
    public String getCode() {
        return "SENIOR_CITIZEN";
    }

    @Override
    public String getName() {
        return "Senior citizen (" + Math.round(Constants.SENIOR_CITIZEN_DISCOUNT_RATE * 100) + "% off)";
    }

    @Override
    public double calculateDiscount(double subtotal, Patient patient) {
        return isApplicableTo(patient) ? subtotal * Constants.SENIOR_CITIZEN_DISCOUNT_RATE : 0.0;
    }

    @Override
    public boolean isApplicableTo(Patient patient) {
        return patient.isSeniorCitizen();
    }

    @Override
    public String getEligibility() {
        return "patients aged " + Constants.SENIOR_CITIZEN_AGE + " or more";
    }
}

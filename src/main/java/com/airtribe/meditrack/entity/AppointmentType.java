package com.airtribe.meditrack.entity;

/**
 * The kind of visit. {@link com.airtribe.meditrack.billing.BillFactory} uses it to pick the bill class.
 */
public enum AppointmentType {

    /** A normal visit, billed at the full consultation fee. */
    CONSULTATION("Consultation"),
    /** A follow-up visit, billed at half the fee. */
    FOLLOW_UP("Follow-up"),
    /** An emergency visit, billed with a 50% surcharge. */
    EMERGENCY("Emergency");

    private final String label;

    AppointmentType(String label) {
        this.label = label;
    }

    /** {@return the readable name} */
    public String getLabel() {
        return label;
    }
}

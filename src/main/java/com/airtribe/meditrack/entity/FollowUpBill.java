package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.interfaces.Payable;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The bill for a follow-up visit: half the consultation fee.
 * Overrides {@link #generateBill()} with a single reduced line.
 */
public class FollowUpBill extends Bill {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an unpaid follow-up bill issued now.
     *
     * @param id              a positive ID
     * @param appointment     the appointment being billed
     * @param billingStrategy how the discount is calculated
     */
    public FollowUpBill(int id, Appointment appointment, BillingStrategy billingStrategy) {
        super(id, appointment, billingStrategy);
    }

    /**
     * Creates a follow-up bill with every value given.
     *
     * @param id              a positive ID
     * @param appointment     the appointment being billed
     * @param billingStrategy how the discount is calculated
     * @param issuedAt        when it was issued
     * @param paid            whether it has been paid
     */
    public FollowUpBill(int id, Appointment appointment, BillingStrategy billingStrategy,
                        LocalDateTime issuedAt, boolean paid) {
        super(id, appointment, billingStrategy, issuedAt, paid);
    }

    @Override
    public String getBillType() {
        return "Follow-up";
    }

    /** Half the fee. */
    @Override
    public double calculateAmount() {
        return Payable.roundToTwoDecimals(getConsultationFee() * Constants.FOLLOW_UP_RATE);
    }

    /** One line: the reduced follow-up fee. */
    @Override
    public BillSummary generateBill() {
        String description = String.format("Follow-up visit (%s of %s %.2f)",
                percent(Constants.FOLLOW_UP_RATE), Constants.CURRENCY, getConsultationFee());
        return buildSummary(List.of(new BillSummary.LineItem(description, calculateAmount())));
    }
}

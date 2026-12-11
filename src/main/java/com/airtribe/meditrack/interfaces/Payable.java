package com.airtribe.meditrack.interfaces;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.BillSummary;

/**
 * Something a patient pays for. {@link com.airtribe.meditrack.entity.Bill} and its subclasses
 * implement it, and each subclass overrides {@link #generateBill()} with its own line items.
 *
 * <p>The tax rule is the same for everything payable, so it is a {@code default} method. The rounding
 * helper does not depend on any object, so it is a {@code static} interface method.</p>
 */
public interface Payable {

    /**
     * Returns the amount before discount and tax.
     *
     * @return the subtotal in rupees
     */
    double calculateAmount();

    /**
     * Builds the immutable bill: line items, discount, tax and total.
     *
     * @return a snapshot of the bill
     */
    BillSummary generateBill();

    /** {@return true once the bill has been paid} */
    boolean isPaid();

    /**
     * Returns the tax on an amount, rounded to paise.
     *
     * @param taxableAmount the amount after discount
     * @return the tax at {@link Constants#TAX_RATE}
     */
    default double calculateTax(double taxableAmount) {
        return roundToTwoDecimals(taxableAmount * Constants.TAX_RATE);
    }

    /**
     * Rounds an amount to two decimal places (whole paise).
     *
     * <p>{@code Math.round(double)} returns a {@code long}; dividing that {@code long} by the
     * {@code double} 100.0 widens it back to a {@code double}.</p>
     *
     * @param amount the amount to round
     * @return the rounded amount
     */
    static double roundToTwoDecimals(double amount) {
        long paise = Math.round(amount * 100.0);
        return paise / 100.0;
    }
}

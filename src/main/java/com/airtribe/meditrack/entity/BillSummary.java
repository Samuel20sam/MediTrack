package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * An <b>immutable</b> snapshot of a bill, produced by {@code generateBill()}.
 *
 * <p>How it is made immutable:</p>
 * <ul>
 *   <li>the class is {@code final}, so no subclass can add mutable state;</li>
 *   <li>every field is {@code private final} and there are no setters;</li>
 *   <li>the line-item list is copied with {@link List#copyOf}, so the caller's list can change later
 *       without affecting this object, and the stored list itself cannot be changed;</li>
 *   <li>the line items are a {@code record}, which is immutable too.</li>
 * </ul>
 * <p>An object that can never change is automatically <b>thread-safe</b>: any number of threads can read
 * it at once without locks.</p>
 */
public final class BillSummary implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * One line on the bill. A record: its fields are final and it gets a constructor, accessors,
     * {@code equals}, {@code hashCode} and {@code toString} automatically.
     *
     * @param description what is charged
     * @param amount      how much, in rupees
     */
    public record LineItem(String description, double amount) implements Serializable {

        /** Compact constructor: checks the values before the fields are set. */
        public LineItem {
            Validator.requireText(description, "line item description");
            if (Double.isNaN(amount) || amount < 0) {
                throw new InvalidDataException("line item amount must be zero or more, got " + amount);
            }
        }
    }

    private final int billId;
    private final int appointmentId;
    private final String patientName;
    private final String doctorName;
    private final String billType;
    private final String billingPlan;
    /** {@code List.copyOf} returns an unmodifiable list that is serializable, though its declared type is not. */
    @SuppressWarnings("serial")
    private final List<LineItem> lineItems;
    private final double subtotal;
    private final double discount;
    private final double tax;
    private final double total;
    private final boolean paid;
    private final LocalDateTime issuedAt;

    /**
     * Creates the snapshot. All values are fixed from here on.
     *
     * @param billId        the bill ID
     * @param appointmentId the appointment ID
     * @param patientName   the patient's name
     * @param doctorName    the doctor's display name
     * @param billType      Consultation, Follow-up or Emergency
     * @param billingPlan   the billing strategy's name
     * @param lineItems     the charges (copied)
     * @param subtotal      sum of the line items
     * @param discount      discount from the billing plan
     * @param tax           tax on (subtotal - discount)
     * @param total         amount to pay
     * @param paid          whether it has been paid
     * @param issuedAt      when the bill was issued
     */
    public BillSummary(int billId, int appointmentId, String patientName, String doctorName, String billType,
                       String billingPlan, List<LineItem> lineItems, double subtotal, double discount, double tax,
                       double total, boolean paid, LocalDateTime issuedAt) {
        this.billId = billId;
        this.appointmentId = appointmentId;
        this.patientName = patientName;
        this.doctorName = doctorName;
        this.billType = billType;
        this.billingPlan = billingPlan;
        this.lineItems = List.copyOf(lineItems);
        this.subtotal = subtotal;
        this.discount = discount;
        this.tax = tax;
        this.total = total;
        this.paid = paid;
        this.issuedAt = issuedAt;
    }

    /** {@return the bill ID} */
    public int getBillId() {
        return billId;
    }

    /** {@return the appointment ID} */
    public int getAppointmentId() {
        return appointmentId;
    }

    /** {@return the patient's name} */
    public String getPatientName() {
        return patientName;
    }

    /** {@return the doctor's display name} */
    public String getDoctorName() {
        return doctorName;
    }

    /** {@return Consultation, Follow-up or Emergency} */
    public String getBillType() {
        return billType;
    }

    /** {@return the billing plan's name} */
    public String getBillingPlan() {
        return billingPlan;
    }

    /** {@return the charges; the list cannot be changed} */
    public List<LineItem> getLineItems() {
        return lineItems;
    }

    /** {@return the sum of the line items} */
    public double getSubtotal() {
        return subtotal;
    }

    /** {@return the discount} */
    public double getDiscount() {
        return discount;
    }

    /** {@return the tax} */
    public double getTax() {
        return tax;
    }

    /** {@return the amount to pay} */
    public double getTotal() {
        return total;
    }

    /** {@return true if the bill was paid when this snapshot was made} */
    public boolean isPaid() {
        return paid;
    }

    /** {@return when the bill was issued} */
    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    /** {@return the bill as a printable receipt} */
    public String toPrintable() {
        String rule = "-".repeat(56);
        StringBuilder text = new StringBuilder();
        text.append(rule).append('\n');
        text.append(String.format(" %s - Bill B%d%n", Constants.APP_NAME, billId));
        text.append(rule).append('\n');
        text.append(String.format(" Appointment : A%d (%s)%n", appointmentId, billType));
        text.append(String.format(" Patient     : %s%n", patientName));
        text.append(String.format(" Doctor      : %s%n", doctorName));
        text.append(String.format(" Issued      : %s%n", DateUtil.display(issuedAt)));
        text.append(String.format(" Billing plan: %s%n", billingPlan));
        text.append(rule).append('\n');
        for (LineItem item : lineItems) {
            text.append(String.format(" %-42s %11.2f%n", item.description(), item.amount()));
        }
        text.append(String.format(" %-42s %11.2f%n", "Subtotal", subtotal));
        text.append(String.format(" %-42s %11.2f%n", "Discount", -discount));
        text.append(String.format(" %-42s %11.2f%n",
                "Tax (" + Math.round(Constants.TAX_RATE * 100) + "%)", tax));
        text.append(String.format(" %-38s %s %11.2f%n", "TOTAL", Constants.CURRENCY, total));
        text.append(String.format(" Status: %s%n", paid ? "PAID" : "UNPAID"));
        text.append(rule);
        return text.toString();
    }

    @Override
    public String toString() {
        return String.format("BillSummary[B%d, %s, total=%.2f, %s]", billId, billType, total, paid ? "PAID" : "UNPAID");
    }
}

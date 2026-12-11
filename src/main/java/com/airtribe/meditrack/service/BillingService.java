package com.airtribe.meditrack.service;

import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Creates bills for completed appointments and records payments.
 *
 * <p>The bill class comes from {@link BillFactory} (Factory pattern) and the discount from a
 * {@link BillingStrategy} (Strategy pattern).</p>
 */
public class BillingService {

    private final DataStore<Bill> bills;
    private final AppointmentService appointmentService;
    private final IdGenerator ids;

    /**
     * Creates the service.
     *
     * @param bills              where bills are stored
     * @param appointmentService looks up appointments
     * @param ids                hands out bill IDs
     */
    public BillingService(DataStore<Bill> bills, AppointmentService appointmentService, IdGenerator ids) {
        this.bills = bills;
        this.appointmentService = appointmentService;
        this.ids = ids;
    }

    /**
     * Bills a completed appointment with the plan that gives the patient the largest discount.
     *
     * @param appointmentId the appointment ID
     * @return the stored bill
     * @throws AppointmentNotFoundException if no appointment has this ID
     */
    public Bill generateBill(int appointmentId) throws AppointmentNotFoundException {
        Appointment appointment = appointmentService.getAppointment(appointmentId);
        return generateBill(appointmentId, BillFactory.bestStrategyFor(appointment));
    }

    /**
     * Bills a completed appointment with a chosen plan. Rules: the appointment is COMPLETED, it has no
     * bill yet, and the plan applies to the patient.
     *
     * @param appointmentId the appointment ID
     * @param strategy      the billing plan
     * @return the stored bill
     * @throws AppointmentNotFoundException if no appointment has this ID
     */
    public synchronized Bill generateBill(int appointmentId, BillingStrategy strategy)
            throws AppointmentNotFoundException {
        Validator.requireNonNull(strategy, "billing plan");
        Appointment appointment = appointmentService.getAppointment(appointmentId);
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new InvalidDataException("Only completed appointments can be billed; "
                    + appointment.getDisplayId() + " is " + appointment.getStatus());
        }
        Optional<Bill> existing = findBillForAppointment(appointmentId);
        if (existing.isPresent()) {
            throw new InvalidDataException(appointment.getDisplayId() + " is already billed as "
                    + existing.get().getDisplayId());
        }
        if (!strategy.isApplicableTo(appointment.getPatient())) {
            throw new InvalidDataException("The " + strategy.getName() + " plan is only for "
                    + strategy.getEligibility());
        }
        Bill bill = BillFactory.createBill(ids.next(IdGenerator.IdType.BILL), appointment, strategy);
        bills.add(bill);
        return bill;
    }

    /**
     * Returns the bill or throws if the ID is unknown.
     *
     * @param billId the bill ID
     * @return the bill
     */
    public Bill getBill(int billId) {
        return bills.findById(billId).orElseThrow(() -> new InvalidDataException("No bill with ID B" + billId));
    }

    /**
     * {@return its bill, or an empty Optional}
     *
     * @param appointmentId the appointment ID
     */
    public Optional<Bill> findBillForAppointment(int appointmentId) {
        return bills.findAll(bill -> bill.getAppointment().getId() == appointmentId).stream().findFirst();
    }

    /**
     * Records a payment.
     *
     * @param billId the bill ID
     * @return the bill
     */
    public synchronized Bill markPaid(int billId) {
        Bill bill = getBill(billId);
        bill.markPaid();
        return bill;
    }

    /** {@return all bills, by ID} */
    public List<Bill> listBills() {
        List<Bill> all = bills.findAll();
        all.sort(Comparator.comparingInt(Bill::getId));
        return all;
    }

    /** {@return the number of bills} */
    public int count() {
        return bills.size();
    }
}

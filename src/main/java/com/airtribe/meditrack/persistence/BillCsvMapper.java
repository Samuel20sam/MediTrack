package com.airtribe.meditrack.persistence;

import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;

import java.util.Map;

/**
 * Reads and writes {@code bills.csv}. Only the facts are stored (appointment, billing plan, issue time,
 * paid); the amounts are recalculated by the bill classes, so they can never disagree with the rules.
 * {@link BillFactory} rebuilds the right bill class from the appointment type.
 */
public class BillCsvMapper extends CsvMapper<Bill> {

    private final Map<Integer, Appointment> appointmentsById;

    /**
     * Creates the mapper.
     *
     * @param appointmentsById the appointments already read, by ID
     */
    public BillCsvMapper(Map<Integer, Appointment> appointmentsById) {
        this.appointmentsById = appointmentsById;
    }

    @Override
    protected String[] header() {
        return new String[] {"id", "appointmentId", "billingPlan", "issuedAt", "paid"};
    }

    @Override
    protected String[] toFields(Bill bill) {
        return new String[] {
                String.valueOf(bill.getId()),
                String.valueOf(bill.getAppointment().getId()),
                bill.getBillingStrategy().getCode(),
                DateUtil.formatDateTime(bill.getIssuedAt()),
                String.valueOf(bill.isPaid())
        };
    }

    @Override
    protected Bill fromFields(String[] f) {
        int appointmentId = Validator.parseInt(f[1], "appointmentId");
        Appointment appointment = appointmentsById.get(appointmentId);
        if (appointment == null) {
            throw new InvalidDataException("no appointment with ID A" + appointmentId);
        }
        return BillFactory.createBill(
                Validator.parseInt(f[0], "id"),
                appointment,
                BillFactory.strategyFor(f[2]),
                DateUtil.parseDateTime(f[3]),
                Validator.parseBoolean(f[4], "paid"));
    }
}

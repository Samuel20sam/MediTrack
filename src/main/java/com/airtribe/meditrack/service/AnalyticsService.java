package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.interfaces.Payable;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reports built with <b>streams and lambdas</b>: counts, averages, groupings and totals, each in a few
 * lines without hand-written loops.
 */
public class AnalyticsService {

    private final DoctorService doctorService;
    private final AppointmentService appointmentService;
    private final BillingService billingService;

    /**
     * Creates the service.
     *
     * @param doctorService      source of doctors
     * @param appointmentService source of appointments
     * @param billingService     source of bills
     */
    public AnalyticsService(DoctorService doctorService, AppointmentService appointmentService,
                            BillingService billingService) {
        this.doctorService = doctorService;
        this.appointmentService = appointmentService;
        this.billingService = billingService;
    }

    /** {@return the average consultation fee of all doctors, or empty if there are none} */
    public OptionalDouble averageConsultationFee() {
        return doctorService.listDoctors().stream()
                .mapToDouble(Doctor::getConsultationFee)
                .average();
    }

    /** {@return the number of doctors in each specialization that has any, in enum order} */
    public Map<Specialization, Long> doctorCountBySpecialization() {
        return doctorService.listDoctors().stream()
                .collect(Collectors.groupingBy(Doctor::getSpecialization,
                        () -> new EnumMap<>(Specialization.class), Collectors.counting()));
    }

    /** {@return the average fee in each specialization that has doctors, in enum order} */
    public Map<Specialization, Double> averageFeeBySpecialization() {
        return doctorService.listDoctors().stream()
                .collect(Collectors.groupingBy(Doctor::getSpecialization,
                        () -> new EnumMap<>(Specialization.class),
                        Collectors.averagingDouble(Doctor::getConsultationFee)));
    }

    /**
     * Counts the non-cancelled appointments of every doctor, including doctors with none.
     *
     * @return doctor to count, busiest first, then by name
     */
    public Map<Doctor, Long> appointmentsPerDoctor() {
        Map<Doctor, Long> counts = appointmentService.listAppointments().stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .collect(Collectors.groupingBy(Appointment::getDoctor, Collectors.counting()));
        return doctorService.listDoctors().stream()
                .collect(Collectors.toMap(Function.identity(), d -> counts.getOrDefault(d, 0L)))
                .entrySet().stream()
                .sorted(Map.Entry.<Doctor, Long>comparingByValue().reversed()
                        .thenComparing(entry -> entry.getKey().getName()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (first, second) -> first, LinkedHashMap::new));
    }

    /** {@return the doctor with the most non-cancelled appointments, if any doctor has one} */
    public Optional<Doctor> busiestDoctor() {
        return appointmentsPerDoctor().entrySet().stream()
                .filter(entry -> entry.getValue() > 0)
                .max(Map.Entry.<Doctor, Long>comparingByValue()
                        .thenComparing(entry -> entry.getKey().getName(), Comparator.reverseOrder()))
                .map(Map.Entry::getKey);
    }

    /** {@return the number of appointments in every status, zeros included} */
    public Map<AppointmentStatus, Long> appointmentsByStatus() {
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            counts.put(status, 0L);
        }
        appointmentService.listAppointments()
                .forEach(a -> counts.merge(a.getStatus(), 1L, Long::sum));
        return counts;
    }

    /** {@return the total of all paid bills} */
    public double totalRevenue() {
        return sumOfBills(billingService.listBills().stream().filter(Bill::isPaid).collect(Collectors.toList()));
    }

    /** {@return the total of all unpaid bills} */
    public double outstandingAmount() {
        return sumOfBills(billingService.listBills().stream().filter(b -> !b.isPaid()).collect(Collectors.toList()));
    }

    private static double sumOfBills(List<Bill> bills) {
        return Payable.roundToTwoDecimals(bills.stream()
                .mapToDouble(bill -> bill.generateBill().getTotal())
                .sum());
    }
}

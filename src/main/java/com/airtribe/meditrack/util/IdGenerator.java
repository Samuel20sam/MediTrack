package com.airtribe.meditrack.util;

import com.airtribe.meditrack.constants.Constants;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Hands out unique IDs for each kind of entity (<b>lazy Singleton</b>, thread-safe).
 *
 * <p>The instance is created the first time {@link #getInstance()} is called, not when the class is
 * loaded. Double-checked locking with a {@code volatile} field makes that safe when several threads
 * call it at once. Compare with {@link com.airtribe.meditrack.config.AppConfig}, an <i>eager</i>
 * Singleton built in a static block.</p>
 *
 * <p>Each counter is an {@link AtomicInteger}, so two threads asking for an ID at the same moment
 * always get different numbers without any lock.</p>
 */
public final class IdGenerator {

    /** The kinds of ID, each with its own counter and first number. */
    public enum IdType {
        /** Doctors: D101, D102, ... */
        DOCTOR(Constants.FIRST_DOCTOR_ID),
        /** Patients: P1001, P1002, ... */
        PATIENT(Constants.FIRST_PATIENT_ID),
        /** Appointments: A5001, A5002, ... */
        APPOINTMENT(Constants.FIRST_APPOINTMENT_ID),
        /** Bills: B9001, B9002, ... */
        BILL(Constants.FIRST_BILL_ID);

        private final int firstId;

        IdType(int firstId) {
            this.firstId = firstId;
        }

        /** {@return the first ID handed out for this type} */
        public int getFirstId() {
            return firstId;
        }
    }

    /** {@code volatile} so a fully built instance is visible to every thread. */
    private static volatile IdGenerator instance;

    /** Filled once in the constructor and never changed structurally, so it is safe to read from any thread. */
    private final Map<IdType, AtomicInteger> nextIds = new EnumMap<>(IdType.class);

    private IdGenerator() {
        for (IdType type : IdType.values()) {
            nextIds.put(type, new AtomicInteger(type.getFirstId()));
        }
    }

    /**
     * Returns the only instance, creating it on the first call.
     *
     * @return the ID generator
     */
    public static IdGenerator getInstance() {
        IdGenerator result = instance;
        if (result == null) {                       // first check, without locking
            synchronized (IdGenerator.class) {
                result = instance;
                if (result == null) {               // second check, inside the lock
                    result = new IdGenerator();
                    instance = result;
                }
            }
        }
        return result;
    }

    /**
     * Returns a new ID of the given type.
     *
     * @param type the kind of entity
     * @return an ID never handed out before (in this run)
     */
    public int next(IdType type) {
        return nextIds.get(type).getAndIncrement();
    }

    /**
     * Returns the ID {@link #next(IdType)} would hand out, without using it.
     *
     * @param type the kind of entity
     * @return the next ID
     */
    public int peek(IdType type) {
        return nextIds.get(type).get();
    }

    /**
     * Makes sure future IDs are greater than {@code usedId}. Called after loading saved data, so a new
     * patient never gets the ID of a loaded one.
     *
     * @param type   the kind of entity
     * @param usedId an ID that is already taken
     */
    public void ensureAbove(IdType type, int usedId) {
        nextIds.get(type).accumulateAndGet(usedId + 1, Math::max);
    }

    /** Sets every counter back to its first ID. Used by {@code TestRunner}. */
    public void reset() {
        for (IdType type : IdType.values()) {
            nextIds.get(type).set(type.getFirstId());
        }
    }
}

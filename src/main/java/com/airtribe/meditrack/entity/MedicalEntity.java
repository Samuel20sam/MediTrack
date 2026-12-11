package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.exception.InvalidDataException;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Common base of everything MediTrack stores: doctors, patients, appointments and bills.
 *
 * <p>It is <b>abstract</b>: there is no such thing as a plain "medical entity", only its subclasses.
 * It holds what they all share (an ID and a creation time), defines {@code equals}/{@code hashCode}
 * once, and forces each subclass to describe itself through the abstract methods
 * {@link #getIdPrefix()} and {@link #getSummary()}.</p>
 *
 * <p>It also shows <b>static versus instance</b> members: {@link #OBJECTS_CREATED} is {@code static},
 * so one counter is shared by every entity, while {@link #id} is an instance field, so each object has
 * its own.</p>
 */
public abstract class MedicalEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Static: one counter for the whole program. Static fields are not serialized. */
    private static final AtomicInteger OBJECTS_CREATED = new AtomicInteger();

    /** Instance: every entity has its own ID. */
    private final int id;
    private final LocalDateTime createdAt;

    /**
     * Called by every subclass constructor through {@code super(id)}.
     *
     * @param id a positive ID
     */
    protected MedicalEntity(int id) {
        if (id <= 0) {
            throw new InvalidDataException("ID must be a positive number, got " + id);
        }
        this.id = id;
        this.createdAt = LocalDateTime.now();
        OBJECTS_CREATED.incrementAndGet();
    }

    /** {@return the numeric ID} */
    public final int getId() {
        return id;
    }

    /** {@return the ID with its letter, for example {@code P1001}} */
    public final String getDisplayId() {
        return getIdPrefix() + id;
    }

    /** {@return when this object was created in memory} */
    public final LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Each subclass gives the letter shown before its ID.
     *
     * @return the prefix, for example "P" for a patient
     */
    protected abstract String getIdPrefix();

    /**
     * Each subclass describes itself in one line.
     *
     * @return a one-line summary
     */
    public abstract String getSummary();

    /** {@return how many entities have been created by constructors in this run (a static value)} */
    public static int getObjectsCreated() {
        return OBJECTS_CREATED.get();
    }

    /**
     * Two entities are equal when they are of the same class and have the same ID. A clone is therefore
     * {@code equals} to its original, but it is a different object ({@code !=}).
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        return id == ((MedicalEntity) other).id;
    }

    /** Consistent with {@link #equals(Object)}: built from the class name and the ID. */
    @Override
    public int hashCode() {
        return 31 * getClass().getName().hashCode() + id;
    }

    @Override
    public String toString() {
        return getSummary();
    }
}

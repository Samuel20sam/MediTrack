package com.airtribe.meditrack.util;

import com.airtribe.meditrack.entity.MedicalEntity;
import com.airtribe.meditrack.exception.InvalidDataException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * A generic in-memory store, one per entity type: {@code DataStore<Patient>}, {@code DataStore<Doctor>}
 * and so on.
 *
 * <p>The type parameter is <b>bounded</b> ({@code T extends MedicalEntity}), so the store can call
 * {@link MedicalEntity#getId()} on any item. Items are kept in a {@link LinkedHashMap} keyed by ID,
 * which gives fast lookups and keeps insertion order.</p>
 *
 * <p>Every method is {@code synchronized} because the background reminder thread reads appointments
 * while the console thread changes them. Lists returned are copies, so callers can never change the
 * store by accident.</p>
 *
 * @param <T> the entity type
 */
public class DataStore<T extends MedicalEntity> implements Iterable<T> {

    private final String entityName;
    private final Map<Integer, T> items = new LinkedHashMap<>();

    /**
     * Creates an empty store.
     *
     * @param entityName used in messages, for example "patient"
     */
    public DataStore(String entityName) {
        this.entityName = Validator.requireText(entityName, "entity name");
    }

    /**
     * Adds an item. Its ID must not be in the store yet.
     *
     * @param item the item to add
     */
    public synchronized void add(T item) {
        Validator.requireNonNull(item, entityName);
        if (items.containsKey(item.getId())) {
            throw new InvalidDataException("A " + entityName + " with ID " + item.getDisplayId() + " already exists");
        }
        items.put(item.getId(), item);
    }

    /**
     * {@return the item, or an empty Optional}
     *
     * @param id the ID to look up
     */
    public synchronized Optional<T> findById(int id) {
        return Optional.ofNullable(items.get(id));
    }

    /**
     * {@return true if an item has this ID}
     *
     * @param id the ID to look up
     */
    public synchronized boolean contains(int id) {
        return items.containsKey(id);
    }

    /** {@return a copy of all items, in insertion order} */
    public synchronized List<T> findAll() {
        return new ArrayList<>(items.values());
    }

    /**
     * Returns the items that pass a test. The wildcard {@code ? super T} lets a
     * {@code Predicate<MedicalEntity>} be used for a {@code DataStore<Patient>}.
     *
     * @param condition the test
     * @return a new list with the matching items
     */
    public synchronized List<T> findAll(Predicate<? super T> condition) {
        List<T> result = new ArrayList<>();
        for (T item : items.values()) {
            if (condition.test(item)) {
                result.add(item);
            }
        }
        return result;
    }

    /**
     * Removes the item with this ID.
     *
     * @param id the ID
     * @return the removed item, or an empty Optional if there was none
     */
    public synchronized Optional<T> remove(int id) {
        return Optional.ofNullable(items.remove(id));
    }

    /**
     * Removes every item that passes a test. Uses an explicit {@link Iterator}, because removing from
     * a collection inside a for-each loop throws {@code ConcurrentModificationException}, while
     * {@link Iterator#remove()} is the safe way.
     *
     * @param condition the test
     * @return how many items were removed
     */
    public synchronized int removeIf(Predicate<? super T> condition) {
        int removed = 0;
        Iterator<T> iterator = items.values().iterator();
        while (iterator.hasNext()) {
            if (condition.test(iterator.next())) {
                iterator.remove();
                removed++;
            }
        }
        return removed;
    }

    /**
     * Replaces the whole content in one step. Duplicate IDs are checked first, so on error the store is
     * left unchanged.
     *
     * @param newItems the new content
     */
    public synchronized void replaceAll(Collection<? extends T> newItems) {
        Map<Integer, T> replacement = new LinkedHashMap<>();
        for (T item : newItems) {
            Validator.requireNonNull(item, entityName);
            if (replacement.put(item.getId(), item) != null) {
                throw new InvalidDataException("Duplicate " + entityName + " ID " + item.getDisplayId());
            }
        }
        items.clear();
        items.putAll(replacement);
    }

    /** {@return the highest ID in the store, or 0 if it is empty} */
    public synchronized int maxId() {
        int max = 0;
        for (int id : items.keySet()) {
            max = Math.max(max, id);
        }
        return max;
    }

    /** {@return the number of items} */
    public synchronized int size() {
        return items.size();
    }

    /** {@return true if the store is empty} */
    public synchronized boolean isEmpty() {
        return items.isEmpty();
    }

    /** Removes everything. */
    public synchronized void clear() {
        items.clear();
    }

    /** {@return the entity name used in messages} */
    public String getEntityName() {
        return entityName;
    }

    /**
     * Iterates over a snapshot of the items, so a for-each loop over the store is safe even if another
     * thread changes it meanwhile.
     *
     * @return an iterator over a copy of the items
     */
    @Override
    public Iterator<T> iterator() {
        return findAll().iterator();
    }
}

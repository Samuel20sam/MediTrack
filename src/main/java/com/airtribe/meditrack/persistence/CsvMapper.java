package com.airtribe.meditrack.persistence;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.CSVUtil;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Converts objects to CSV lines and back (<b>Template Method pattern</b>).
 *
 * <p>{@link #toLines} and {@link #fromLines} are the <i>template methods</i>: they fix the steps
 * (write the header, check the header, skip blank lines, split, count the columns, report the line
 * number of any error) and are {@code final}, so no subclass can change them. Each subclass fills in
 * only the steps that differ, the abstract <i>hooks</i> {@link #header()}, {@link #toFields} and
 * {@link #fromFields}.</p>
 *
 * @param <T> the type of object in the file
 */
public abstract class CsvMapper<T> {

    /** Called by the subclass constructors. */
    protected CsvMapper() {
    }

    /** {@return the column names, written as the first line} */
    protected abstract String[] header();

    /**
     * Turns one object into its column values (not yet escaped).
     *
     * @param item the object
     * @return one value per column
     */
    protected abstract String[] toFields(T item);

    /**
     * Turns column values (already decoded) back into an object. Any exception it throws is reported with
     * the file name and line number.
     *
     * @param fields one value per column
     * @return the object
     */
    protected abstract T fromFields(String[] fields);

    /**
     * Template method: the header line, then one line per object.
     *
     * @param items the objects
     * @return the lines of the file
     */
    public final List<String> toLines(Collection<? extends T> items) {
        List<String> lines = new ArrayList<>();
        lines.add(String.join(Constants.CSV_SEPARATOR, header()));
        for (T item : items) {
            lines.add(CSVUtil.joinFields(toFields(item)));
        }
        return lines;
    }

    /**
     * Template method: checks the header, then reads every non-blank line. The first bad line stops the
     * read with an {@link InvalidDataException} that names the file and the line, and keeps the original
     * exception as its cause (exception chaining).
     *
     * @param lines  the lines of the file
     * @param source the file name, for messages
     * @return the objects, in file order
     */
    public final List<T> fromLines(List<String> lines, String source) {
        List<T> result = new ArrayList<>();
        if (lines.isEmpty()) {
            return result;
        }
        String expectedHeader = String.join(Constants.CSV_SEPARATOR, header());
        String actualHeader = lines.get(0).replace("﻿", "").trim();   // ignore a byte-order mark
        if (!actualHeader.equals(expectedHeader)) {
            throw new InvalidDataException(source + " line 1: expected the header '" + expectedHeader + "'");
        }
        int columns = header().length;
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            int lineNumber = i + 1;
            try {
                String[] fields = CSVUtil.splitLine(line);
                if (fields.length != columns) {
                    throw new InvalidDataException("expected " + columns + " columns but found " + fields.length);
                }
                result.add(fromFields(fields));
            } catch (RuntimeException e) {
                throw new InvalidDataException(source + " line " + lineNumber + ": " + e.getMessage(), e);
            }
        }
        return result;
    }

    /**
     * Turns an empty column into {@code null}.
     *
     * @param value the column value
     * @return the value, or {@code null} if it is empty
     */
    protected static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    /**
     * Turns {@code null} into an empty column.
     *
     * @param value the value
     * @return the value, or "" if it is {@code null}
     */
    protected static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

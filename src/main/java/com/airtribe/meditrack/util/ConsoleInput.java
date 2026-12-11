package com.airtribe.meditrack.util;

import com.airtribe.meditrack.exception.InvalidDataException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.function.Function;

/**
 * Reads answers from the console and asks again until the answer is valid, so one typo never throws
 * the user out of a form.
 *
 * <p>Validation is passed in as a function, for example
 * {@code readValid("Age: ", text -> Validator.validateAge(Validator.parseInt(text, "age")))}. If the
 * function throws {@link InvalidDataException}, its message is printed and the question is asked
 * again.</p>
 */
public class ConsoleInput {

    /** Thrown when the input ends (Ctrl+Z / Ctrl+D, or the end of a piped file). */
    public static final class InputClosedException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /** Creates the exception. */
        public InputClosedException() {
            super("No more input");
        }
    }

    private final BufferedReader reader;
    private final PrintStream out;
    private final boolean echo;

    /**
     * Creates the reader.
     *
     * @param in   where answers come from, usually {@code System.in}
     * @param out  where questions are printed
     * @param echo true to print every answer after its question, which makes a transcript readable
     *             when the input comes from a file
     */
    public ConsoleInput(InputStream in, PrintStream out, boolean echo) {
        this.reader = new BufferedReader(new InputStreamReader(in));
        this.out = out;
        this.echo = echo;
    }

    /**
     * Prints the prompt and reads one line.
     *
     * @param prompt the question
     * @return the answer, trimmed
     */
    public String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        String line;
        try {
            line = reader.readLine();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (line == null) {
            throw new InputClosedException();
        }
        line = line.replace("﻿", "");   // PowerShell adds a byte-order mark when piping text in
        if (echo) {
            out.println(line);
        }
        return line.trim();
    }

    /**
     * Asks until the parser accepts the answer.
     *
     * @param prompt the question
     * @param parser turns the answer into a value, or throws {@link InvalidDataException}
     * @param <T>    the value type
     * @return the value
     */
    public <T> T readValid(String prompt, Function<String, T> parser) {
        while (true) {
            String answer = readLine(prompt);
            try {
                return parser.apply(answer);
            } catch (InvalidDataException e) {
                out.println("  " + e.getMessage());
            }
        }
    }

    /**
     * Like {@link #readValid}, but an empty answer means "skip" and returns {@code null}.
     *
     * @param prompt the question
     * @param parser turns a non-empty answer into a value, or throws {@link InvalidDataException}
     * @param <T>    the value type
     * @return the value, or {@code null} if the answer was empty
     */
    public <T> T readOptional(String prompt, Function<String, T> parser) {
        while (true) {
            String answer = readLine(prompt);
            if (answer.isEmpty()) {
                return null;
            }
            try {
                return parser.apply(answer);
            } catch (InvalidDataException e) {
                out.println("  " + e.getMessage());
            }
        }
    }

    /**
     * Asks for non-empty text.
     *
     * @param prompt the question
     * @return the answer
     */
    public String readRequired(String prompt) {
        return readValid(prompt, answer -> Validator.requireText(answer, "this value"));
    }

    /**
     * Asks for a whole number between {@code min} and {@code max}.
     *
     * @param prompt the question
     * @param min    the smallest allowed
     * @param max    the largest allowed
     * @return the number
     */
    public int readInt(String prompt, int min, int max) {
        return readValid(prompt, answer -> {
            int value = Validator.parseInt(answer, "the answer");
            if (value < min || value > max) {
                throw new InvalidDataException("Please enter a number from " + min + " to " + max + ".");
            }
            return value;
        });
    }

    /**
     * Asks for an entity ID. "P1001", "p1001" and "1001" are all accepted.
     *
     * @param prompt the question
     * @return the numeric ID
     */
    public int readId(String prompt) {
        return readValid(prompt, ConsoleInput::parseId);
    }

    /**
     * Parses an ID with or without its letter prefix.
     *
     * @param text for example "P1001" or "1001"
     * @return the numeric ID
     */
    public static int parseId(String text) {
        String digits = Validator.requireText(text, "ID").replaceFirst("^[A-Za-z]+", "");
        int id = Validator.parseInt(digits, "ID");
        if (id <= 0) {
            throw new InvalidDataException("ID must be a positive number, got " + id);
        }
        return id;
    }

    /**
     * Asks a yes/no question.
     *
     * @param prompt the question
     * @return true for y/yes, false for n/no
     */
    public boolean readYesNo(String prompt) {
        return readValid(prompt, ConsoleInput::parseYesNo);
    }

    /**
     * Parses a yes/no answer.
     *
     * @param text y, yes, n or no, in any case
     * @return true for yes, false for no
     */
    public static boolean parseYesNo(String text) {
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "y", "yes" -> true;
            case "n", "no" -> false;
            default -> throw new InvalidDataException("Please answer y or n.");
        };
    }

    /**
     * Asks for a date, or returns {@code defaultDate} on an empty answer.
     *
     * @param prompt      the question
     * @param defaultDate used when the answer is empty
     * @return the date
     */
    public LocalDate readDate(String prompt, LocalDate defaultDate) {
        LocalDate date = readOptional(prompt, DateUtil::parseDate);
        return date == null ? defaultDate : date;
    }

    /**
     * Asks for a date and time in {@code yyyy-MM-dd HH:mm} format.
     *
     * @param prompt the question
     * @return the date and time
     */
    public LocalDateTime readDateTime(String prompt) {
        return readValid(prompt, DateUtil::parseDateTime);
    }

    /**
     * Prints a numbered list of enum constants and asks for one. A generic method for any enum.
     *
     * @param title   the heading
     * @param options the constants, usually {@code SomeEnum.values()}
     * @param label   how to show each constant
     * @param <E>     the enum type
     * @return the chosen constant
     */
    public <E extends Enum<E>> E readChoice(String title, E[] options, Function<E, String> label) {
        out.println(title + ":");
        for (int i = 0; i < options.length; i++) {
            out.printf("  %d. %s%n", i + 1, label.apply(options[i]));
        }
        int choice = readInt("Choose 1-" + options.length + ": ", 1, options.length);
        return options[choice - 1];
    }
}

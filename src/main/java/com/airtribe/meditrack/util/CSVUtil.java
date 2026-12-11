package com.airtribe.meditrack.util;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reads and writes CSV lines with {@code try-with-resources}, and splits lines with
 * {@code String.split(",")}.
 *
 * <p><b>Escaping:</b> a plain {@code split(",")} breaks as soon as a value contains a comma, such as the
 * reason "fever, cough". So before a value is written, the characters {@code % , CR LF} are replaced by
 * {@code %25 %2C %0D %0A}. After splitting, each value is decoded again. A written line therefore never
 * contains a raw comma inside a value, and {@code split(",")} is always safe.</p>
 *
 * <p>A list inside one column (such as allergies) is joined with {@code ;}. Each item first has its
 * {@code %} and {@code ;} replaced by {@code %25} and {@code %3B}, so an item can contain a semicolon too.</p>
 */
public final class CSVUtil {

    private CSVUtil() {
    }

    /**
     * Reads every line of a UTF-8 file. The reader is closed automatically, even if reading fails.
     *
     * @param file the file to read
     * @return the lines
     * @throws IOException if the file cannot be read
     */
    public static List<String> readLines(Path file) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        return lines;
    }

    /**
     * Writes lines to a UTF-8 file, replacing it, and creates the folder if needed. The writer is closed
     * automatically, even if writing fails.
     *
     * @param file  the file to write
     * @param lines the lines
     * @throws IOException if the file cannot be written
     */
    public static void writeLines(Path file, List<String> lines) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        }
    }

    /**
     * Splits a line with {@code String.split(",", -1)} and decodes each value. The limit {@code -1}
     * keeps trailing empty values, so {@code "a,b,"} gives three values, not two.
     *
     * @param line one CSV line
     * @return the decoded values
     */
    public static String[] splitLine(String line) {
        String[] fields = line.split(Constants.CSV_SEPARATOR, -1);
        for (int i = 0; i < fields.length; i++) {
            fields[i] = unescape(fields[i]);
        }
        return fields;
    }

    /**
     * Encodes each value and joins them with commas.
     *
     * @param fields the values; {@code null} becomes an empty value
     * @return one CSV line
     */
    public static String joinFields(String... fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                line.append(Constants.CSV_SEPARATOR);
            }
            line.append(escape(fields[i]));
        }
        return line.toString();
    }

    /**
     * Joins list items into one value with {@code ;}, encoding each item first.
     *
     * @param items the items
     * @return the joined value
     */
    public static String joinList(List<String> items) {
        List<String> encoded = new ArrayList<>();
        for (String item : items) {
            encoded.add(item.replace("%", "%25").replace(Constants.LIST_SEPARATOR, "%3B"));
        }
        return String.join(Constants.LIST_SEPARATOR, encoded);
    }

    /**
     * Splits a value made by {@link #joinList(List)} back into its items.
     *
     * @param value the joined value
     * @return the items; empty for an empty value
     */
    public static List<String> splitList(String value) {
        if (value == null || value.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> items = new ArrayList<>();
        for (String part : value.split(Constants.LIST_SEPARATOR, -1)) {
            items.add(unescape(part));
        }
        return items;
    }

    /**
     * Encodes the characters that would break a CSV line: {@code %}, the comma and line breaks.
     *
     * @param value the raw value; {@code null} becomes empty
     * @return the encoded value
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            switch (c) {
                case '%' -> out.append("%25");
                case ',' -> out.append("%2C");
                case '\r' -> out.append("%0D");
                case '\n' -> out.append("%0A");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    /**
     * Decodes a value made by {@link #escape(String)} or a list item made by {@link #joinList(List)},
     * in one pass from left to right.
     *
     * @param value the encoded value
     * @return the raw value
     */
    public static String unescape(String value) {
        if (value.indexOf('%') < 0) {
            return value;
        }
        StringBuilder out = new StringBuilder(value.length());
        int i = 0;
        while (i < value.length()) {
            char c = value.charAt(i);
            if (c == '%') {
                if (i + 3 > value.length()) {
                    throw new InvalidDataException("incomplete escape sequence at the end of '" + value + "'");
                }
                String code = value.substring(i + 1, i + 3);
                out.append(decode(code, value));
                i += 3;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static char decode(String code, String value) {
        return switch (code) {
            case "25" -> '%';
            case "2C" -> ',';
            case "3B" -> ';';
            case "0D" -> '\r';
            case "0A" -> '\n';
            default -> throw new InvalidDataException("unknown escape sequence %" + code + " in '" + value + "'");
        };
    }
}

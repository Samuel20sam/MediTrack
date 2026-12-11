package com.airtribe.meditrack.exception;

/**
 * Thrown when input or stored data breaks a rule: a blank name, an impossible date, a double booking,
 * a malformed CSV line, an unknown patient ID and so on.
 *
 * <p>It is <b>unchecked</b> (it extends {@link RuntimeException}) because bad input can come from almost
 * anywhere and the caller can rarely do more than show the message. The two-argument constructor keeps
 * the original exception as the <i>cause</i> (exception chaining), for example the
 * {@link NumberFormatException} behind "age must be a whole number".</p>
 */
public class InvalidDataException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a message for the user.
     *
     * @param message what is wrong, written so it can be shown to the user
     */
    public InvalidDataException(String message) {
        super(message);
    }

    /**
     * Creates the exception and keeps the lower-level exception that caused it.
     *
     * @param message what is wrong, written so it can be shown to the user
     * @param cause   the original exception
     */
    public InvalidDataException(String message, Throwable cause) {
        super(message, cause);
    }
}

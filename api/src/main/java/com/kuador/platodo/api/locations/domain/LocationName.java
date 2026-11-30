package com.kuador.platodo.api.locations.domain;

import java.util.regex.Pattern;

/** Rules of the name of a city or zone: 1 to 80 characters, kept with single spaces between words. */
final class LocationName {

    static final int MAX_LENGTH = 80;

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private LocationName() {
    }

    /**
     * @return {@code name} without surrounding spaces and with single spaces between words
     * @throws InvalidLocationException if it is missing, blank or longer than {@value #MAX_LENGTH} characters
     */
    static String clean(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidLocationException("name is required");
        }
        String cleaned = WHITESPACE.matcher(name.strip()).replaceAll(" ");
        if (cleaned.length() > MAX_LENGTH) {
            throw new InvalidLocationException("name has more than " + MAX_LENGTH + " characters");
        }
        return cleaned;
    }

    /**
     * @return {@code dpaCode}, or null when it is null
     * @throws InvalidLocationException if it is not made of exactly {@code digits} digits
     */
    static String checkDpaCode(String dpaCode, int digits) {
        if (dpaCode != null && !dpaCode.matches("[0-9]{" + digits + "}")) {
            throw new InvalidLocationException("dpaCode must have " + digits + " digits");
        }
        return dpaCode;
    }
}

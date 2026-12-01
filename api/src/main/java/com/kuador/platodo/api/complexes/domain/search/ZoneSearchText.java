package com.kuador.platodo.api.complexes.domain.search;

/** What the player typed to get zone suggestions (ADR-008, D6): trimmed, from 2 to 60 characters. */
public record ZoneSearchText(String value) {

    public static final int MIN_LENGTH = 2;
    public static final int MAX_LENGTH = 60;
    /** Zone suggestions listed at most. */
    public static final int MAX_SUGGESTIONS = 8;

    /** @throws InvalidSearchException if the trimmed text is shorter than 2 or longer than 60 characters */
    public ZoneSearchText {
        value = value == null ? "" : value.strip();
        int length = value.codePointCount(0, value.length());
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            throw new InvalidSearchException(
                    "`text` must have between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters.");
        }
    }
}

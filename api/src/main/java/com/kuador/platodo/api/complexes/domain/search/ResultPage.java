package com.kuador.platodo.api.complexes.domain.search;

/** Offset page of a search (ADR-008, D5): 20 complexes by default and 50 at most. */
public record ResultPage(int number, int size) {

    public static final int DEFAULT_NUMBER = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    /** @throws InvalidSearchException if the number is negative or the size is not between 1 and 50 */
    public ResultPage {
        if (number < 0) {
            throw new InvalidSearchException("`page` must be 0 or greater.");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidSearchException("`size` must be between 1 and " + MAX_SIZE + ".");
        }
    }

    /** Position of the first complex of the page. */
    public long offset() {
        return (long) number * size;
    }
}

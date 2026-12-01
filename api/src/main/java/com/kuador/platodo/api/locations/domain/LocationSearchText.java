package com.kuador.platodo.api.locations.domain;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalized form of a city or zone name, stored as {@code search_name} (ADR-008, D6): lower case, without
 * diacritics and with single spaces, so «inaq» finds «Iñaquito» without the {@code unaccent} extension. The initial
 * load of the catalog (migration V15) stores the same form; keep both in sync.
 */
public final class LocationSearchText {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private LocationSearchText() {
    }

    public static String normalize(String text) {
        String decomposed = Normalizer.normalize(text.strip(), Normalizer.Form.NFD);
        String withoutMarks = COMBINING_MARKS.matcher(decomposed).replaceAll("");
        return WHITESPACE.matcher(withoutMarks.toLowerCase(Locale.ROOT)).replaceAll(" ");
    }
}

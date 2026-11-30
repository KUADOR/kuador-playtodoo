package com.kuador.platodo.api.locations.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** D6: suggestions and uniqueness ignore case, accents and extra spaces. */
class LocationSearchTextTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Iñaquito|inaquito",
        "CALDERÓN|calderon",
        "  San   José de  Minas |san jose de minas",
        "Güayllabamba|guayllabamba",
        "Bolívar (Carchi)|bolivar (carchi)",
        "Gral. Leonidas Plaza Gutiérrez|gral. leonidas plaza gutierrez"})
    void lowerCaseWithoutDiacriticsAndWithSingleSpaces(String name, String expected) {
        assertThat(LocationSearchText.normalize(name)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"inaq|Iñaquito", "CALDE|Calderón"})
    void aTypedPrefixMatchesTheNormalizedName(String typed, String name) {
        assertThat(LocationSearchText.normalize(name)).startsWith(LocationSearchText.normalize(typed));
    }
}

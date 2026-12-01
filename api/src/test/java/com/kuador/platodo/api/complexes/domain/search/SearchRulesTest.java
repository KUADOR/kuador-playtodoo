package com.kuador.platodo.api.complexes.domain.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Rules of the search of complexes (ADR-008, D3 to D6; criteria 1 and 2 of PLATODO-97). */
class SearchRulesTest {

    private static final double EARTH_MEAN_RADIUS_KM = 6371.0088;
    private static final SearchPoint QUITO = new SearchPoint(-0.1807, -78.4678);

    @ParameterizedTest
    @CsvSource({"0, EXPANDED", "9, EXPANDED", "10, DEFAULT", "250, DEFAULT"})
    void theRadiusWidensOnlyWhenFewerThanTenAreFoundWithinTenKm(long found, NearbyRadius expected) {
        assertThat(NearbyRadius.forFoundWithinDefault(found)).isEqualTo(expected);
    }

    @Test
    void theRadiusIsTenKmWidenedToFifteen() {
        assertThat(NearbyRadius.DEFAULT.km()).isEqualTo(10);
        assertThat(NearbyRadius.DEFAULT.expanded()).isFalse();
        assertThat(NearbyRadius.EXPANDED.km()).isEqualTo(15);
        assertThat(NearbyRadius.EXPANDED.expanded()).isTrue();
    }

    /** The box filters before the exact distance, so it must contain the whole circle. */
    @ParameterizedTest
    @ValueSource(doubles = {0, 45, 90, 135, 180, 225, 270, 315})
    void theBoxContainsEveryPointOfTheCircle(double bearingDegrees) {
        for (SearchPoint center : new SearchPoint[] {QUITO, new SearchPoint(60, 10), new SearchPoint(-75, -60)}) {
            BoundingBox box = BoundingBox.around(center, NearbyRadius.EXPANDED.km());
            SearchPoint edge = destination(center, NearbyRadius.EXPANDED.km(), bearingDegrees);

            assertThat(edge.latitude()).isBetween(box.minLatitude(), box.maxLatitude());
            assertThat(edge.longitude()).isBetween(box.minLongitude(), box.maxLongitude());
        }
    }

    @Test
    void theBoxStaysSmallAroundTheCenter() {
        BoundingBox box = BoundingBox.around(QUITO, NearbyRadius.EXPANDED.km());

        assertThat(box.maxLatitude() - box.minLatitude()).isLessThan(0.3);
        assertThat(box.maxLongitude() - box.minLongitude()).isLessThan(0.3);
    }

    @Test
    void acrossTheAntimeridianOrAtAPoleTheBoxCoversEveryLongitude() {
        assertThat(BoundingBox.around(new SearchPoint(0, 179.99), 15).minLongitude()).isEqualTo(-180);
        assertThat(BoundingBox.around(new SearchPoint(89.99, 0), 15).maxLongitude()).isEqualTo(180);
    }

    @ParameterizedTest
    @CsvSource({"90.0001, 0", "-90.0001, 0", "0, 180.0001", "0, -180.0001", "NaN, 0", "0, NaN", "Infinity, 0"})
    void aPointOutOfRangeIsRejectedWithoutEchoingIt(double latitude, double longitude) {
        assertThatThrownBy(() -> new SearchPoint(latitude, longitude))
                .isInstanceOf(InvalidSearchException.class)
                .hasMessageNotContaining("0001");
    }

    @Test
    void thePointNeverPrintsItsCoordinates() {
        assertThat(QUITO.toString()).doesNotContain("0.1807").doesNotContain("78.4678");
    }

    @ParameterizedTest
    @CsvSource({"-1, 20", "0, 0", "0, 51"})
    void aPageOutOfRangeIsRejected(int number, int size) {
        assertThatThrownBy(() -> new ResultPage(number, size)).isInstanceOf(InvalidSearchException.class);
    }

    @Test
    void aPageStartsAfterThePreviousOnes() {
        assertThat(new ResultPage(0, ResultPage.DEFAULT_SIZE).offset()).isZero();
        assertThat(new ResultPage(3, ResultPage.MAX_SIZE).offset()).isEqualTo(150);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "a", " a  "})
    void aSuggestionNeedsTwoCharacters(String text) {
        assertThatThrownBy(() -> new ZoneSearchText(text)).isInstanceOf(InvalidSearchException.class);
    }

    @Test
    void aSuggestionTextIsTrimmedAndAtMostSixtyCharacters() {
        assertThat(new ZoneSearchText("  in ").value()).isEqualTo("in");
        assertThat(new ZoneSearchText("ñ".repeat(60)).value()).hasSize(60);
        assertThatThrownBy(() -> new ZoneSearchText("a".repeat(61))).isInstanceOf(InvalidSearchException.class);
        assertThatThrownBy(() -> new ZoneSearchText(null)).isInstanceOf(InvalidSearchException.class);
    }

    /** Point at {@code km} from {@code from} along the bearing, on the sphere the distance uses. */
    private static SearchPoint destination(SearchPoint from, double km, double bearingDegrees) {
        double angular = km / EARTH_MEAN_RADIUS_KM;
        double bearing = Math.toRadians(bearingDegrees);
        double latitude = Math.toRadians(from.latitude());
        double longitude = Math.toRadians(from.longitude());
        double toLatitude = Math.asin(Math.sin(latitude) * Math.cos(angular)
                + Math.cos(latitude) * Math.sin(angular) * Math.cos(bearing));
        double toLongitude = longitude + Math.atan2(Math.sin(bearing) * Math.sin(angular) * Math.cos(latitude),
                Math.cos(angular) - Math.sin(latitude) * Math.sin(toLatitude));
        return new SearchPoint(Math.toDegrees(toLatitude), Math.toDegrees(toLongitude));
    }
}

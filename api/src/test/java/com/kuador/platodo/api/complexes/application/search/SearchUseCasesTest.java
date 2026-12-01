package com.kuador.platodo.api.complexes.application.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.application.port.out.CatalogCard;
import com.kuador.platodo.api.complexes.application.port.out.NearbyComplexCatalog;
import com.kuador.platodo.api.complexes.application.port.out.ZoneComplexCatalog;
import com.kuador.platodo.api.complexes.domain.search.NearbyRadius;
import com.kuador.platodo.api.complexes.domain.search.ResultPage;
import com.kuador.platodo.api.complexes.domain.search.SearchPoint;
import com.kuador.platodo.api.complexes.domain.search.ZoneSearchText;

/** Use cases of the search (criteria 1, 2, 4 and 5 of PLATODO-97) over in-memory catalogs. */
class SearchUseCasesTest {

    private static final SearchPoint PLAYER = new SearchPoint(-0.1807, -78.4678);
    private static final ResultPage FIRST_PAGE = new ResultPage(0, ResultPage.DEFAULT_SIZE);

    private final InMemoryNearbyCatalog nearby = new InMemoryNearbyCatalog();
    private final SearchNearbyComplexes searchNearby = new SearchNearbyComplexes(nearby);

    @Test
    void tenComplexesWithinTenKmKeepTheDefaultRadius() {
        nearby.addAt(10, 9.5);
        nearby.addAt(1, 12);

        NearbyComplexes result = searchNearby.search(PLAYER, FIRST_PAGE);

        assertThat(result.radius()).isEqualTo(NearbyRadius.DEFAULT);
        assertThat(result.total()).isEqualTo(10);
        assertThat(result.complexes()).hasSize(10)
                .allSatisfy(card -> assertThat(card.distanceKm()).isLessThanOrEqualTo(BigDecimal.TEN));
        assertThat(nearby.radiiListed).containsExactly(10);
    }

    @Test
    void fewerThanTenWithinTenKmWidenToFifteenAndNeverFarther() {
        nearby.addAt(3, 4);
        nearby.addAt(2, 14.99);
        nearby.addAt(5, 15.01);

        NearbyComplexes result = searchNearby.search(PLAYER, FIRST_PAGE);

        assertThat(result.radius()).isEqualTo(NearbyRadius.EXPANDED);
        assertThat(result.radius().expanded()).isTrue();
        assertThat(result.total()).isEqualTo(5);
        assertThat(result.complexes()).hasSize(5)
                .allSatisfy(card -> assertThat(card.distanceKm()).isLessThanOrEqualTo(new BigDecimal(15)));
    }

    @Test
    void noComplexNearbyIsAnEmptyWidenedPage() {
        NearbyComplexes result = searchNearby.search(PLAYER, FIRST_PAGE);

        assertThat(result.radius()).isEqualTo(NearbyRadius.EXPANDED);
        assertThat(result.total()).isZero();
        assertThat(result.complexes()).isEmpty();
        assertThat(nearby.radiiListed).isEmpty();
    }

    @Test
    void aPageAfterTheLastOneIsEmptyWithoutListing() {
        nearby.addAt(12, 3);

        NearbyComplexes result = searchNearby.search(PLAYER, new ResultPage(1, 20));

        assertThat(result.total()).isEqualTo(12);
        assertThat(result.complexes()).isEmpty();
        assertThat(nearby.radiiListed).isEmpty();
    }

    @Test
    void aZoneThatIsNotOfferedIsNotFound() {
        UUID zone = UUID.randomUUID();
        ListComplexesByZone byZone = new ListComplexesByZone(new FixedZoneCatalog(false, List.of()));

        assertThatThrownBy(() -> byZone.list(zone, FIRST_PAGE)).isInstanceOf(ZoneNotOfferedException.class);
    }

    @Test
    void anOfferedZoneListsItsVisibleComplexes() {
        CatalogCard card = card("canchas-el-sol");
        ListComplexesByZone byZone = new ListComplexesByZone(new FixedZoneCatalog(true, List.of(card)));

        ZoneComplexes result = byZone.list(UUID.randomUUID(), FIRST_PAGE);

        assertThat(result.total()).isOne();
        assertThat(result.complexes()).containsExactly(card);
    }

    /** D6: the text is normalized like search_name and at most 8 suggestions are asked for. */
    @Test
    void suggestionsUseTheNormalizedTextAndAtMostEight() {
        List<String> asked = new ArrayList<>();
        List<Integer> limits = new ArrayList<>();
        SuggestZones suggestZones = new SuggestZones((text, limit) -> {
            asked.add(text);
            limits.add(limit);
            return List.of();
        });

        assertThat(suggestZones.suggest(new ZoneSearchText("  IÑAQ  "))).isEmpty();

        assertThat(asked).containsExactly("inaq");
        assertThat(limits).containsExactly(8);
    }

    private static CatalogCard card(String subdomain) {
        return new CatalogCard(subdomain, subdomain, "Av. Amazonas", "Quito", "Iñaquito", 2500L, 4000L,
                URI.create("https://" + subdomain + ".playtodoo.com/api/v1/public/complex/photos/1"));
    }

    private static final class InMemoryNearbyCatalog implements NearbyComplexCatalog {

        private final List<NearbyCard> complexes = new ArrayList<>();
        private final List<Integer> radiiListed = new ArrayList<>();

        void addAt(int count, double km) {
            IntStream.range(0, count).forEach(index -> complexes.add(new NearbyCard(
                    card("complex-" + complexes.size()), BigDecimal.valueOf(km))));
        }

        @Override
        public long countVisibleWithin(SearchPoint center, int radiusKm) {
            return within(radiusKm).size();
        }

        @Override
        public List<NearbyCard> visibleWithin(SearchPoint center, int radiusKm, ResultPage page) {
            radiiListed.add(radiusKm);
            return within(radiusKm).stream().skip(page.offset()).limit(page.size()).toList();
        }

        private List<NearbyCard> within(int radiusKm) {
            return complexes.stream()
                    .filter(card -> card.distanceKm().compareTo(BigDecimal.valueOf(radiusKm)) <= 0)
                    .sorted(Comparator.comparing(NearbyCard::distanceKm))
                    .toList();
        }
    }

    private record FixedZoneCatalog(boolean offered, List<CatalogCard> complexes) implements ZoneComplexCatalog {

        @Override
        public boolean isOfferedZone(UUID zoneId) {
            return offered;
        }

        @Override
        public long countVisibleInZone(UUID zoneId) {
            return complexes.size();
        }

        @Override
        public List<CatalogCard> visibleInZone(UUID zoneId, ResultPage page) {
            return complexes;
        }
    }
}

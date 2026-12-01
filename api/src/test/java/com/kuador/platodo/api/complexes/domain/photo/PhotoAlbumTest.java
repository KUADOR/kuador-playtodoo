package com.kuador.platodo.api.complexes.domain.photo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Criterion 10 of PLATODO-97: a complex has from 1 to 5 photos, and the first one is the cover. */
class PhotoAlbumTest {

    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final UUID third = UUID.randomUUID();

    @Test
    void theFirstPhotoAddedIsTheCoverAndTheNextOnesGoLast() {
        PhotoAlbum album = new PhotoAlbum(List.of()).add(first).add(second);

        assertThat(album.photoIds()).containsExactly(first, second);
        assertThat(album.cover()).contains(first);
    }

    @Test
    void aSixthPhotoIsRejected() {
        PhotoAlbum full = new PhotoAlbum(Stream.generate(UUID::randomUUID).limit(5).toList());

        assertThatThrownBy(() -> full.add(UUID.randomUUID())).isInstanceOf(PhotoLimitReachedException.class);
    }

    @Test
    void theOnlyPhotoCannotBeDeleted() {
        PhotoAlbum one = new PhotoAlbum(List.of(first));

        assertThatThrownBy(() -> one.remove(first)).isInstanceOf(PhotoMinimumRequiredException.class);
    }

    @Test
    void deletingTheCoverMakesTheNextOneTheCover() {
        PhotoAlbum album = new PhotoAlbum(List.of(first, second, third)).remove(first);

        assertThat(album.photoIds()).containsExactly(second, third);
        assertThat(album.cover()).contains(second);
    }

    @Test
    void reorderingKeepsTheCoverFirst() {
        PhotoAlbum album = new PhotoAlbum(List.of(first, second, third));

        assertThat(album.reorder(List.of(third, second, first)).photoIds()).containsExactly(first, third, second);
    }

    @Test
    void anOrderThatDoesNotListEveryPhotoOnceIsRejected() {
        PhotoAlbum album = new PhotoAlbum(List.of(first, second));

        assertThatThrownBy(() -> album.reorder(List.of(first))).isInstanceOf(InvalidPhotoOrderException.class);
        assertThatThrownBy(() -> album.reorder(List.of(first, first))).isInstanceOf(InvalidPhotoOrderException.class);
        assertThatThrownBy(() -> album.reorder(List.of(first, third))).isInstanceOf(InvalidPhotoOrderException.class);
    }

    @Test
    void choosingACoverMovesItFirstAndKeepsTheOthersInOrder() {
        PhotoAlbum album = new PhotoAlbum(List.of(first, second, third)).withCover(third);

        assertThat(album.photoIds()).containsExactly(third, first, second);
        assertThat(album.withCover(third)).isEqualTo(album);
    }

    @Test
    void anAlbumNeverHoldsMoreThanFiveOrTheSamePhotoTwice() {
        assertThatThrownBy(() -> new PhotoAlbum(Stream.generate(UUID::randomUUID).limit(6).toList()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PhotoAlbum(List.of(first, first))).isInstanceOf(IllegalArgumentException.class);
    }
}

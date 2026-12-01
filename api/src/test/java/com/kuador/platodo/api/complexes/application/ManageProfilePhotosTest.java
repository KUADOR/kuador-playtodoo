package com.kuador.platodo.api.complexes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.application.ManageProfilePhotos.UploadedPhoto;
import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos.PhotoContent;
import com.kuador.platodo.api.complexes.domain.photo.InvalidPhotoOrderException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFile;
import com.kuador.platodo.api.complexes.domain.photo.PhotoLimitReachedException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoMinimumRequiredException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoTooLargeException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoTypeNotAllowedException;

/** Criteria 10, 11 and 16 of PLATODO-97 for the photos of the complex. */
class ManageProfilePhotosTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 4, 5};

    private final PublicProfileUseCases useCases = new PublicProfileUseCases();
    private final ManageProfilePhotos photos = useCases.manageProfilePhotos();

    @Test
    void theFirstPhotoIsTheCoverIsStoredAndPublishedInTheTransaction_criterion16() {
        UploadedPhoto first = photos.upload(JPEG);
        UploadedPhoto second = photos.upload(PNG);

        assertThat(first.cover()).isTrue();
        assertThat(second.cover()).isFalse();
        assertThat(photos.list().photoIds()).containsExactly(first.photoId(), second.photoId());
        assertThat(useCases.storedPublicPhotos().find(second.photoId()))
                .get().extracting(PhotoContent::mediaType).isEqualTo("image/png");
        assertThat(useCases.events.published()).hasSize(2);
        assertThat(useCases.events.publishedOutsideATransaction()).isFalse();
        assertThat(useCases.events.last().coverPhotoUrl().toString()).endsWith("/photos/" + first.photoId());
        assertThat(useCases.records.locks()).isEqualTo(2);
    }

    @Test
    void aFileThatIsNotAnImageOrIsTooLargeIsRejectedAndNotStored_criterion11() {
        assertThatThrownBy(() -> photos.upload("%PDF-1.7".getBytes()))
                .isInstanceOf(PhotoTypeNotAllowedException.class);
        assertThatThrownBy(() -> photos.upload(new byte[(int) PhotoFile.MAX_BYTES + 1]))
                .isInstanceOf(PhotoTooLargeException.class);

        assertThat(useCases.store.count()).isZero();
        assertThat(photos.list().isEmpty()).isTrue();
        assertThat(useCases.events.published()).isEmpty();
    }

    @Test
    void aSixthPhotoIsRejectedAndNotStored_criterion10() {
        IntStream.range(0, PhotoAlbum.MAX_PHOTOS).forEach(photo -> photos.upload(JPEG));

        assertThatThrownBy(() -> photos.upload(PNG)).isInstanceOf(PhotoLimitReachedException.class);

        assertThat(useCases.store.count()).isEqualTo(PhotoAlbum.MAX_PHOTOS);
        assertThat(useCases.events.published()).hasSize(PhotoAlbum.MAX_PHOTOS);
    }

    @Test
    void theOnlyPhotoCannotBeDeleted_criterion10() {
        UUID only = photos.upload(JPEG).photoId();

        assertThatThrownBy(() -> photos.delete(only)).isInstanceOf(PhotoMinimumRequiredException.class);

        assertThat(photos.list().photoIds()).containsExactly(only);
        assertThat(useCases.store.count()).isEqualTo(1);
    }

    @Test
    void deletingTheCoverRemovesItsFileAndPublishesTheNextCover() {
        UUID cover = photos.upload(JPEG).photoId();
        UUID next = photos.upload(PNG).photoId();

        photos.delete(cover);

        assertThat(photos.list().photoIds()).containsExactly(next);
        assertThat(useCases.store.count()).isEqualTo(1);
        assertThat(useCases.events.last().coverPhotoUrl().toString()).endsWith("/photos/" + next);
    }

    @Test
    void aPhotoOfNoAlbumIsNotFound() {
        photos.upload(JPEG);
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> photos.delete(unknown)).isInstanceOf(PhotoNotFoundException.class);
        assertThatThrownBy(() -> photos.makeCover(unknown)).isInstanceOf(PhotoNotFoundException.class);
    }

    @Test
    void reorderingKeepsTheCoverAndChoosingACoverPublishesIt() {
        UUID first = photos.upload(JPEG).photoId();
        UUID second = photos.upload(PNG).photoId();
        UUID third = photos.upload(JPEG).photoId();

        assertThat(photos.reorder(List.of(third, second, first)).photoIds()).containsExactly(first, third, second);
        assertThatThrownBy(() -> photos.reorder(List.of(first))).isInstanceOf(InvalidPhotoOrderException.class);

        assertThat(photos.makeCover(second).photoIds()).containsExactly(second, first, third);
        assertThat(useCases.events.last().coverPhotoUrl().toString()).endsWith("/photos/" + second);
    }

    @Test
    void choosingTheCurrentCoverChangesNothingAndPublishesNothing() {
        UUID cover = photos.upload(JPEG).photoId();
        int published = useCases.events.published().size();

        assertThat(photos.makeCover(cover).photoIds()).containsExactly(cover);
        assertThat(useCases.events.published()).hasSize(published);
    }

    @Test
    void aStoredFileIsDeletedAgainWhenItsTransactionFails() {
        RuntimeException failure = new IllegalStateException("Simulated failure after storing the file");
        useCases.events.failOnPublish(failure);

        assertThatThrownBy(() -> photos.upload(JPEG)).isSameAs(failure);
        assertThat(useCases.store.count()).isZero();
    }

    @Test
    void onlyTheOwnerChangesPhotosAndAnAdministratorListsThem() {
        UUID cover = photos.upload(JPEG).photoId();
        useCases.editors.actAs("ADMIN");

        assertThat(photos.list().photoIds()).containsExactly(cover);
        assertThatThrownBy(() -> photos.upload(PNG)).isInstanceOf(ProfileEditorForbiddenException.class);
        assertThatThrownBy(() -> photos.makeCover(cover)).isInstanceOf(ProfileEditorForbiddenException.class);
        assertThat(useCases.store.count()).isEqualTo(1);
    }
}

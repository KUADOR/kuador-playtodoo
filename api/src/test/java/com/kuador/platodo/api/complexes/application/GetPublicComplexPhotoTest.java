package com.kuador.platodo.api.complexes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos.PhotoContent;
import com.kuador.platodo.api.complexes.support.StubPublicPhotos;
import com.kuador.platodo.api.complexes.support.StubResolvedComplex;

class GetPublicComplexPhotoTest {

    private final StubResolvedComplex complex = new StubResolvedComplex();
    private final StubPublicPhotos photos = new StubPublicPhotos();
    private final GetPublicComplexPhoto getPhoto = new GetPublicComplexPhoto(complex, photos);

    @Test
    void servesAStoredPhotoOfTheComplex() {
        PhotoContent stored = new PhotoContent(new byte[] {1, 2, 3}, "image/png");
        UUID id = photos.store(stored);

        assertThat(getPhoto.photo(id)).isEqualTo(stored);
    }

    @Test
    void aPhotoTheComplexDoesNotHaveIsNotFound() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> getPhoto.photo(unknown)).isInstanceOf(PhotoNotFoundException.class);
    }

    @Test
    void aComplexThatIsNotActiveAnswersAsUnavailable() {
        UUID id = photos.store(new PhotoContent(new byte[] {1}, "image/jpeg"));
        complex.deactivate();

        assertThatThrownBy(() -> getPhoto.photo(id)).isInstanceOf(ComplexUnavailableException.class);
    }
}

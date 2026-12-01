package com.kuador.platodo.api.complexes.infrastructure.photos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** The volume adapter of the photo store (D9 of ADR-008): one directory per complex, never shared. */
class VolumePhotoStoreTest {

    private static final TenantId COMPLEX_A = new TenantId("0c143000-0000-4000-8000-00000000000a");
    private static final TenantId COMPLEX_B = new TenantId("0c143000-0000-4000-8000-00000000000b");
    private static final byte[] CONTENT = {1, 2, 3};

    @TempDir
    private Path root;

    @Test
    void storesEachPhotoUnderItsComplexWithItsExtensionAndReadsItBack() {
        VolumePhotoStore store = new VolumePhotoStore(root);
        UUID photo = UUID.randomUUID();

        store.save(COMPLEX_A, photo, PhotoFormat.WEBP, CONTENT);

        assertThat(root.resolve(COMPLEX_A.value()).resolve(photo + ".webp")).hasBinaryContent(CONTENT);
        assertThat(store.load(COMPLEX_A, photo, PhotoFormat.WEBP)).hasValue(CONTENT);
    }

    @Test
    void aPhotoOfOneComplexIsNotFoundWithTheIdOfAnother() {
        VolumePhotoStore store = new VolumePhotoStore(root);
        UUID photo = UUID.randomUUID();
        store.save(COMPLEX_A, photo, PhotoFormat.JPEG, CONTENT);

        assertThat(store.load(COMPLEX_B, photo, PhotoFormat.JPEG)).isEmpty();
        store.delete(COMPLEX_B, photo, PhotoFormat.JPEG);
        assertThat(store.load(COMPLEX_A, photo, PhotoFormat.JPEG)).hasValue(CONTENT);
    }

    @Test
    void deletesOnePhotoAndToleratesOneThatIsNotThere() {
        VolumePhotoStore store = new VolumePhotoStore(root);
        UUID photo = UUID.randomUUID();
        store.save(COMPLEX_A, photo, PhotoFormat.PNG, CONTENT);

        store.delete(COMPLEX_A, photo, PhotoFormat.PNG);
        store.delete(COMPLEX_A, photo, PhotoFormat.PNG);

        assertThat(store.load(COMPLEX_A, photo, PhotoFormat.PNG)).isEmpty();
    }

    @Test
    void deletesEveryPhotoOfAPurgedComplexOnly() throws Exception {
        VolumePhotoStore store = new VolumePhotoStore(root);
        UUID kept = UUID.randomUUID();
        store.save(COMPLEX_A, UUID.randomUUID(), PhotoFormat.JPEG, CONTENT);
        store.save(COMPLEX_A, UUID.randomUUID(), PhotoFormat.PNG, CONTENT);
        store.save(COMPLEX_B, kept, PhotoFormat.JPEG, CONTENT);

        store.deleteAllOf(COMPLEX_A);
        store.deleteAllOf(COMPLEX_A);

        assertThat(Files.exists(root.resolve(COMPLEX_A.value()))).isFalse();
        assertThat(store.load(COMPLEX_B, kept, PhotoFormat.JPEG)).hasValue(CONTENT);
    }

    @Test
    void aTenantIdThatIsNotAUuidNeverNamesADirectory() {
        VolumePhotoStore store = new VolumePhotoStore(root);

        assertThatThrownBy(() -> store.save(new TenantId("../outside"), UUID.randomUUID(), PhotoFormat.JPEG, CONTENT))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

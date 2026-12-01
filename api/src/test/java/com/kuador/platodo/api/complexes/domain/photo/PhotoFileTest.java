package com.kuador.platodo.api.complexes.domain.photo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

/** Criterion 11 of PLATODO-97: JPG, PNG or WEBP by the file signature, up to 5 MB. */
class PhotoFileTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0x0D};
    static final byte[] WEBP = "RIFF$\u0000\u0000\u0000WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);

    @Test
    void detectsEachAllowedFormatFromItsSignature() {
        assertThat(PhotoFile.of(JPEG).format()).isEqualTo(PhotoFormat.JPEG);
        assertThat(PhotoFile.of(PNG).format()).isEqualTo(PhotoFormat.PNG);
        assertThat(PhotoFile.of(WEBP).format()).isEqualTo(PhotoFormat.WEBP);
        assertThat(PhotoFormat.WEBP.mediaType()).isEqualTo("image/webp");
    }

    @Test
    void rejectsAFileThatIsNotAnAllowedImageWhateverItsName() {
        byte[] gif = "GIF89a....".getBytes(StandardCharsets.US_ASCII);
        byte[] pdf = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
        byte[] riffButWave = "RIFF$\u0000\u0000\u0000WAVEfmt ".getBytes(StandardCharsets.ISO_8859_1);

        for (byte[] content : new byte[][] {gif, pdf, riffButWave, new byte[0], {(byte) 0xFF, (byte) 0xD8}}) {
            assertThatThrownBy(() -> PhotoFile.of(content)).isInstanceOf(PhotoTypeNotAllowedException.class);
        }
    }

    @Test
    void acceptsExactly5MbAndRejectsOneByteMore() {
        byte[] fiveMegabytes = Arrays.copyOf(JPEG, (int) PhotoFile.MAX_BYTES);
        byte[] tooLarge = Arrays.copyOf(JPEG, (int) PhotoFile.MAX_BYTES + 1);

        assertThat(PhotoFile.of(fiveMegabytes).content()).hasSize(5 * 1024 * 1024);
        assertThatThrownBy(() -> PhotoFile.of(tooLarge)).isInstanceOf(PhotoTooLargeException.class);
    }

    @Test
    void anOversizedFileIsReportedAsTooLargeEvenIfItIsNotAnImage() {
        assertThatThrownBy(() -> PhotoFile.of(new byte[(int) PhotoFile.MAX_BYTES + 1]))
                .isInstanceOf(PhotoTooLargeException.class);
        assertThatThrownBy(() -> PhotoFile.checkSize(PhotoFile.MAX_BYTES + 1))
                .isInstanceOf(PhotoTooLargeException.class);
    }

    @Test
    void theStoredFormatIsFoundAgainFromItsMediaType() {
        for (PhotoFormat format : PhotoFormat.values()) {
            assertThat(PhotoFormat.ofMediaType(format.mediaType())).isEqualTo(format);
        }
        assertThatThrownBy(() -> PhotoFormat.ofMediaType("image/gif")).isInstanceOf(IllegalArgumentException.class);
    }
}

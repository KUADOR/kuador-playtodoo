package com.kuador.platodo.api.complexes.domain.photo;

import java.util.Objects;

/**
 * An uploaded photo that passed the rules of criterion 11 of PLATODO-97: at most {@link #MAX_BYTES} and JPG, PNG or
 * WEBP by its signature. A file that breaks a rule never becomes a {@code PhotoFile}, so it is never stored.
 */
public final class PhotoFile {

    /** 5 MB. */
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private final byte[] content;
    private final PhotoFormat format;

    private PhotoFile(byte[] content, PhotoFormat format) {
        this.content = content;
        this.format = format;
    }

    /**
     * Checks the size before the type, so an oversized file is reported as such whatever it contains.
     *
     * @throws PhotoTooLargeException       if the file exceeds {@link #MAX_BYTES}
     * @throws PhotoTypeNotAllowedException if it is not JPG, PNG or WEBP by its signature
     */
    public static PhotoFile of(byte[] content) {
        Objects.requireNonNull(content, "content");
        checkSize(content.length);
        PhotoFormat format = PhotoFormat.detect(content).orElseThrow(PhotoTypeNotAllowedException::new);
        return new PhotoFile(content.clone(), format);
    }

    /**
     * Rejects a file by its declared size before reading it into memory.
     *
     * @throws PhotoTooLargeException if {@code sizeInBytes} exceeds {@link #MAX_BYTES}
     */
    public static void checkSize(long sizeInBytes) {
        if (sizeInBytes > MAX_BYTES) {
            throw new PhotoTooLargeException();
        }
    }

    public byte[] content() {
        return content.clone();
    }

    public PhotoFormat format() {
        return format;
    }
}

package com.kuador.platodo.api.complexes.infrastructure.web;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.kuador.platodo.api.complexes.application.GetPublicProfile;
import com.kuador.platodo.api.complexes.application.ManageProfilePhotos;
import com.kuador.platodo.api.complexes.application.ManageProfilePhotos.UploadedPhoto;
import com.kuador.platodo.api.complexes.application.UpdatePublicProfile;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFile;
import com.kuador.platodo.api.complexes.infrastructure.web.PublicComplexResponse.PhotoResponse;

/**
 * «Public profile» operations of {@code contracts/public-complexes.openapi.yaml}, on the host of the complex with a
 * staff token. Tenancy resolves the complex from the subdomain and rejects unknown or unavailable ones before these
 * handlers run; the use cases check the role.
 */
@RestController
class PublicProfileController {

    private static final String UPLOADED_FILE = "file";

    private final GetPublicProfile getPublicProfile;
    private final UpdatePublicProfile updatePublicProfile;
    private final ManageProfilePhotos photos;

    PublicProfileController(GetPublicProfile getPublicProfile, UpdatePublicProfile updatePublicProfile,
            ManageProfilePhotos photos) {
        this.getPublicProfile = getPublicProfile;
        this.updatePublicProfile = updatePublicProfile;
        this.photos = photos;
    }

    @GetMapping(PublicComplexPaths.PUBLIC_PROFILE)
    PublicProfileResponse profile() {
        return PublicProfileResponse.of(getPublicProfile.profile());
    }

    @PutMapping(PublicComplexPaths.PUBLIC_PROFILE)
    PublicProfileResponse update(@RequestBody UpdatePublicProfileRequest request) {
        return PublicProfileResponse.of(updatePublicProfile.update(request.toCommand()));
    }

    @GetMapping(PublicComplexPaths.PROFILE_PHOTOS)
    PhotoListResponse photos() {
        return PhotoListResponse.of(photos.list());
    }

    /** The declared size is checked before the file is read into memory. */
    @PostMapping(PublicComplexPaths.PROFILE_PHOTOS)
    ResponseEntity<PhotoResponse> upload(@RequestPart(UPLOADED_FILE) MultipartFile file) {
        PhotoFile.checkSize(file.getSize());
        UploadedPhoto uploaded = photos.upload(contentOf(file));
        String url = PhotoLinks.onCurrentHost(uploaded.photoId());
        return ResponseEntity.created(URI.create(url))
                .body(new PhotoResponse(uploaded.photoId(), url, uploaded.cover()));
    }

    @DeleteMapping(PublicComplexPaths.PROFILE_PHOTO)
    ResponseEntity<Void> delete(@PathVariable UUID photoId) {
        photos.delete(photoId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping(PublicComplexPaths.PROFILE_PHOTO_ORDER)
    PhotoListResponse reorder(@RequestBody ReorderPhotosRequest request) {
        return PhotoListResponse.of(photos.reorder(request.requiredPhotoIds()));
    }

    @PutMapping(PublicComplexPaths.PROFILE_PHOTO_COVER)
    PhotoListResponse makeCover(@PathVariable UUID photoId) {
        return PhotoListResponse.of(photos.makeCover(photoId));
    }

    private static byte[] contentOf(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException error) {
            throw new UncheckedIOException("Could not read the uploaded photo", error);
        }
    }
}

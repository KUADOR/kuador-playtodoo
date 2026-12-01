package com.kuador.platodo.api.complexes.application;

import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos;
import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos.PhotoContent;
import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;

/** A photo of the complex resolved from the subdomain, for the public detail and the catalog cover. */
public class GetPublicComplexPhoto {

    private final ResolvedComplex complex;
    private final PublicPhotos photos;

    public GetPublicComplexPhoto(ResolvedComplex complex, PublicPhotos photos) {
        this.complex = complex;
        this.photos = photos;
    }

    /**
     * @throws ComplexUnavailableException if the complex is not active
     * @throws PhotoNotFoundException      if the complex has no photo with this id
     */
    public PhotoContent photo(UUID photoId) {
        ActiveComplex.require(complex);
        return photos.find(photoId).orElseThrow(() -> new PhotoNotFoundException(photoId));
    }
}

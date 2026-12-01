package com.kuador.platodo.api.complexes.application;

import java.util.List;
import java.util.Optional;

import com.kuador.platodo.api.complexes.application.port.out.LocationCatalog;
import com.kuador.platodo.api.complexes.application.port.out.LocationCatalog.Placement;
import com.kuador.platodo.api.complexes.application.port.out.PhotoRecords;
import com.kuador.platodo.api.complexes.application.port.out.ProfileStore;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles;
import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;
import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;
import com.kuador.platodo.api.complexes.domain.profile.MissingProfileItem;

/**
 * Reads the public profile of the resolved complex from its own schema, with the current names of its city and zone:
 * as the owner sees it ({@link #view()}) and as the public detail shows it ({@link #current()}). Checks no
 * permission: the use cases that expose it do.
 */
public final class PublicProfileReader implements PublicProfiles {

    private final ResolvedComplex complex;
    private final ProfileStore profiles;
    private final PhotoRecords photos;
    private final LocationCatalog locations;

    public PublicProfileReader(ResolvedComplex complex, ProfileStore profiles, PhotoRecords photos,
            LocationCatalog locations) {
        this.complex = complex;
        this.profiles = profiles;
        this.photos = photos;
        this.locations = locations;
    }

    /** Empty while the complex has neither a saved profile nor photos. */
    @Override
    public Optional<PublicProfile> current() {
        Optional<ComplexProfile> profile = profiles.find();
        PhotoAlbum album = photos.album();
        if (profile.isEmpty() && album.isEmpty()) {
            return Optional.empty();
        }
        Optional<Placement> placement = profile.flatMap(this::placementOf);
        return Optional.of(new PublicProfile(
                profile.map(ComplexProfile::name).orElse(null),
                profile.map(ComplexProfile::address).orElse(null),
                profile.map(ComplexProfile::neighborhood).orElse(null),
                profile.map(ComplexProfile::location).orElse(null),
                placement.map(Placement::city).orElse(null),
                placement.map(Placement::zone).orElse(null),
                album.photoIds()));
    }

    public PublicProfileView view() {
        Optional<ComplexProfile> profile = profiles.find();
        Optional<Placement> placement = profile.flatMap(this::placementOf);
        String name = profile.map(ComplexProfile::name).orElseGet(complex::displayName);
        List<MissingProfileItem> missing = MissingProfileItem.of(
                name,
                profile.map(ComplexProfile::address).orElse(null),
                profile.map(ComplexProfile::location).orElse(null),
                profile.map(ComplexProfile::zoneId).orElse(null),
                !photos.album().isEmpty());
        return new PublicProfileView(
                name,
                profile.map(ComplexProfile::address).orElse(null),
                profile.map(ComplexProfile::neighborhood).orElse(null),
                profile.map(ComplexProfile::location).orElse(null),
                placement.map(Placement::city).orElse(null),
                placement.map(Placement::zone).orElse(null),
                missing,
                missing.isEmpty() && complex.isActive());
    }

    private Optional<Placement> placementOf(ComplexProfile profile) {
        return locations.find(profile.cityId(), profile.zoneId());
    }
}

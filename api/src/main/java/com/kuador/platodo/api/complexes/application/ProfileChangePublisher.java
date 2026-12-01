package com.kuador.platodo.api.complexes.application;

import java.net.URI;
import java.time.Clock;
import java.util.LongSummaryStatistics;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.ComplexIdentity;
import com.kuador.platodo.api.complexes.application.port.out.PhotoRecords;
import com.kuador.platodo.api.complexes.application.port.out.PhotoUrls;
import com.kuador.platodo.api.complexes.application.port.out.ProfileEvents;
import com.kuador.platodo.api.complexes.application.port.out.ProfileStore;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts.PublicCourt;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.HourlyPriceRange;
import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;
import com.kuador.platodo.api.complexes.domain.profile.MissingProfileItem;

/**
 * Publishes the full public snapshot of the resolved complex as {@link PublicProfileChanged}, after a change of its
 * profile or photos and inside the transaction of that change (ADR-008): profile, cover photo URL and the range of the
 * hourly prices of its active courts. The catalog applies it only after the commit.
 */
public final class ProfileChangePublisher {

    private final ProfileStore profiles;
    private final PhotoRecords photos;
    private final PublicCourts courts;
    private final ComplexIdentity complex;
    private final PhotoUrls photoUrls;
    private final ProfileEvents events;
    private final Clock clock;

    public ProfileChangePublisher(ProfileStore profiles, PhotoRecords photos, PublicCourts courts,
            ComplexIdentity complex, PhotoUrls photoUrls, ProfileEvents events, Clock clock) {
        this.profiles = profiles;
        this.photos = photos;
        this.courts = courts;
        this.complex = complex;
        this.photoUrls = photoUrls;
        this.events = events;
        this.clock = clock;
    }

    /** Must run inside the transaction of the change. */
    public void publishCurrent() {
        Optional<ComplexProfile> profile = profiles.find();
        PhotoAlbum album = photos.album();
        String subdomain = complex.subdomain();
        URI cover = album.cover().map(photoId -> photoUrls.of(subdomain, photoId)).orElse(null);
        String name = profile.map(ComplexProfile::name).orElse(null);
        String address = profile.map(ComplexProfile::address).orElse(null);
        GeoPoint location = profile.map(ComplexProfile::location).orElse(null);
        UUID zoneId = profile.map(ComplexProfile::zoneId).orElse(null);
        boolean complete = MissingProfileItem.of(name, address, location, zoneId, cover != null).isEmpty();
        events.publish(new PublicProfileChanged(complex.tenant(), subdomain, name, address, location,
                profile.map(ComplexProfile::cityId).orElse(null), zoneId, hourlyPrices(), cover, complete,
                clock.instant()));
    }

    /** Null when no active court has a price. */
    private HourlyPriceRange hourlyPrices() {
        LongSummaryStatistics prices = courts.activeCourts().stream()
                .map(PublicCourt::pricePerHourCents)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .summaryStatistics();
        return prices.getCount() == 0 ? null : new HourlyPriceRange(prices.getMin(), prices.getMax());
    }
}

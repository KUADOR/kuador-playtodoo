package com.kuador.platodo.api.complexes.application;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.kuador.platodo.api.complexes.support.PublicProfileFakes.FakePhotoUrls;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.FixedComplexIdentity;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.FixedProfileEditors;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.InMemoryPhotoRecords;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.InMemoryPhotoStore;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.InMemoryProfileStore;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.RecordingProfileEvents;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.RecordingTransactions;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.StubLocationCatalog;
import com.kuador.platodo.api.complexes.support.StubPublicCourts;
import com.kuador.platodo.api.complexes.support.StubResolvedComplex;

/** The public profile use cases of one complex wired on in-memory doubles. */
final class PublicProfileUseCases {

    static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");

    final FixedProfileEditors editors = new FixedProfileEditors();
    final StubResolvedComplex complex = new StubResolvedComplex();
    final InMemoryProfileStore profiles = new InMemoryProfileStore();
    final InMemoryPhotoRecords records = new InMemoryPhotoRecords();
    final InMemoryPhotoStore store = new InMemoryPhotoStore();
    final StubPublicCourts courts = new StubPublicCourts();
    final RecordingTransactions transactions = new RecordingTransactions();
    final RecordingProfileEvents events = new RecordingProfileEvents(transactions);
    final StubLocationCatalog locations = new StubLocationCatalog();
    final PublicProfileReader reader = new PublicProfileReader(complex, profiles, records, locations);

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final FixedComplexIdentity identity = new FixedComplexIdentity();
    private final ProfileChangePublisher publisher = new ProfileChangePublisher(profiles, records, courts, identity,
            new FakePhotoUrls(), events, clock);

    GetPublicProfile getPublicProfile() {
        return new GetPublicProfile(editors, reader);
    }

    UpdatePublicProfile updatePublicProfile() {
        return new UpdatePublicProfile(editors, locations, profiles, publisher, reader, transactions, clock);
    }

    ManageProfilePhotos manageProfilePhotos() {
        return new ManageProfilePhotos(editors, identity, records, store, publisher, transactions, clock);
    }

    StoredPublicPhotos storedPublicPhotos() {
        return new StoredPublicPhotos(identity, records, store);
    }
}

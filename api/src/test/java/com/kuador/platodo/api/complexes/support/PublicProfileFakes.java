package com.kuador.platodo.api.complexes.support;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

import com.kuador.platodo.api.complexes.application.ProfileEditorForbiddenException;
import com.kuador.platodo.api.complexes.application.ProfileEditorNotAuthenticatedException;
import com.kuador.platodo.api.complexes.application.port.out.ComplexIdentity;
import com.kuador.platodo.api.complexes.application.port.out.LocationCatalog;
import com.kuador.platodo.api.complexes.application.port.out.PhotoRecords;
import com.kuador.platodo.api.complexes.application.port.out.PhotoStore;
import com.kuador.platodo.api.complexes.application.port.out.PhotoUrls;
import com.kuador.platodo.api.complexes.application.port.out.ProfileEditors;
import com.kuador.platodo.api.complexes.application.port.out.ProfileEvents;
import com.kuador.platodo.api.complexes.application.port.out.ProfileStore;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;
import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;
import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** In-memory doubles of the ports of the public profile, for the use case tests of one complex. */
public final class PublicProfileFakes {

    public static final TenantId TENANT = new TenantId("0c143000-0000-4000-8000-00000000000a");
    public static final String SUBDOMAIN = "canchas-el-sol";

    private PublicProfileFakes() {
    }

    /** Runs callbacks directly and tells whether one is running, so a double can check it is called inside one. */
    public static final class RecordingTransactions implements TransactionOperations {

        private boolean active;
        private int committed;

        @Override
        public <T> T execute(TransactionCallback<T> action) {
            TransactionStatus status = new SimpleTransactionStatus();
            active = true;
            try {
                T result = action.doInTransaction(status);
                committed++;
                return result;
            } finally {
                active = false;
            }
        }

        public boolean active() {
            return active;
        }

        public int committed() {
            return committed;
        }
    }

    public static final class InMemoryProfileStore implements ProfileStore {

        private ComplexProfile saved;

        @Override
        public Optional<ComplexProfile> find() {
            return Optional.ofNullable(saved);
        }

        @Override
        public void save(ComplexProfile profile, Instant at) {
            saved = profile;
        }
    }

    public static final class InMemoryPhotoRecords implements PhotoRecords {

        private final Map<UUID, PhotoFormat> formats = new LinkedHashMap<>();
        private List<UUID> order = new ArrayList<>();
        private int locks;

        @Override
        public void lockAlbum() {
            locks++;
        }

        @Override
        public PhotoAlbum album() {
            return new PhotoAlbum(order);
        }

        @Override
        public Optional<PhotoFormat> formatOf(UUID photoId) {
            return Optional.ofNullable(formats.get(photoId));
        }

        @Override
        public void add(UUID photoId, PhotoFormat format, Instant at) {
            formats.put(photoId, format);
            order.add(photoId);
        }

        @Override
        public void remove(UUID photoId) {
            formats.remove(photoId);
            order.remove(photoId);
        }

        @Override
        public void reorder(PhotoAlbum album) {
            order = new ArrayList<>(album.photoIds());
        }

        public int locks() {
            return locks;
        }
    }

    public static final class InMemoryPhotoStore implements PhotoStore {

        private final Map<String, byte[]> files = new HashMap<>();

        @Override
        public void save(TenantId tenant, UUID photoId, PhotoFormat format, byte[] content) {
            files.put(key(tenant, photoId, format), content.clone());
        }

        @Override
        public Optional<byte[]> load(TenantId tenant, UUID photoId, PhotoFormat format) {
            return Optional.ofNullable(files.get(key(tenant, photoId, format)));
        }

        @Override
        public void delete(TenantId tenant, UUID photoId, PhotoFormat format) {
            files.remove(key(tenant, photoId, format));
        }

        @Override
        public void deleteAllOf(TenantId tenant) {
            files.keySet().removeIf(key -> key.startsWith(tenant.value() + "/"));
        }

        public int count() {
            return files.size();
        }

        private static String key(TenantId tenant, UUID photoId, PhotoFormat format) {
            return tenant.value() + "/" + photoId + "." + format.extension();
        }
    }

    /** Records each event and whether it was published inside a transaction of {@code transactions}. */
    public static final class RecordingProfileEvents implements ProfileEvents {

        private final RecordingTransactions transactions;
        private final List<PublicProfileChanged> published = new ArrayList<>();
        private boolean publishedOutsideATransaction;
        private RuntimeException failure;

        public RecordingProfileEvents(RecordingTransactions transactions) {
            this.transactions = transactions;
        }

        @Override
        public void publish(PublicProfileChanged changed) {
            if (failure != null) {
                throw failure;
            }
            publishedOutsideATransaction |= !transactions.active();
            published.add(changed);
        }

        /** Every later publication throws {@code nextFailure}, like a listener failing inside the transaction. */
        public void failOnPublish(RuntimeException nextFailure) {
            failure = nextFailure;
        }

        public List<PublicProfileChanged> published() {
            return List.copyOf(published);
        }

        public PublicProfileChanged last() {
            return published.getLast();
        }

        public boolean publishedOutsideATransaction() {
            return publishedOutsideATransaction;
        }
    }

    /** The staff role of the request: owner until the test changes it; null means no session. */
    public static final class FixedProfileEditors implements ProfileEditors {

        private String role = "OWNER";

        public void actAs(String newRole) {
            role = newRole;
        }

        @Override
        public void requireReader() {
            require(List.of("OWNER", "ADMIN"));
        }

        @Override
        public void requireOwner() {
            require(List.of("OWNER"));
        }

        private void require(List<String> allowed) {
            if (role == null) {
                throw new ProfileEditorNotAuthenticatedException();
            }
            if (!allowed.contains(role)) {
                throw new ProfileEditorForbiddenException();
            }
        }
    }

    /** Quito and two of its zones, one of them inactive, and a zone of another city. */
    public static final class StubLocationCatalog implements LocationCatalog {

        public static final LocationName QUITO = new LocationName(UUID.randomUUID(), "Quito");
        public static final LocationName INAQUITO = new LocationName(UUID.randomUUID(), "Iñaquito");
        public static final LocationName INACTIVE_ZONE = new LocationName(UUID.randomUUID(), "Zona desactivada");
        public static final LocationName GUAYAQUIL = new LocationName(UUID.randomUUID(), "Guayaquil");
        public static final LocationName TARQUI = new LocationName(UUID.randomUUID(), "Tarqui");

        @Override
        public Optional<Placement> find(UUID cityId, UUID zoneId) {
            if (cityId.equals(QUITO.id()) && zoneId.equals(INAQUITO.id())) {
                return Optional.of(new Placement(QUITO, INAQUITO, true));
            }
            if (cityId.equals(QUITO.id()) && zoneId.equals(INACTIVE_ZONE.id())) {
                return Optional.of(new Placement(QUITO, INACTIVE_ZONE, false));
            }
            if (cityId.equals(GUAYAQUIL.id()) && zoneId.equals(TARQUI.id())) {
                return Optional.of(new Placement(GUAYAQUIL, TARQUI, true));
            }
            return Optional.empty();
        }
    }

    public static final class FixedComplexIdentity implements ComplexIdentity {

        @Override
        public TenantId tenant() {
            return TENANT;
        }

        @Override
        public String subdomain() {
            return SUBDOMAIN;
        }
    }

    public static final class FakePhotoUrls implements PhotoUrls {

        @Override
        public URI of(String subdomain, UUID photoId) {
            return URI.create("https://" + subdomain + ".playtodoo.test/api/v1/public/complex/photos/" + photoId);
        }
    }
}

package com.kuador.platodo.api.complexes.application;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.kuador.platodo.api.complexes.application.port.out.PublicCourts;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts.PublicCourt;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.PublicProfile;
import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;
import com.kuador.platodo.api.complexes.domain.ComplexDefaults;

/**
 * Public detail of the complex resolved from the subdomain: profile, photos and active courts with their price per
 * hour. Reads only the schema of that complex; no session is required.
 */
public class GetPublicComplex {

    private static final Locale COURT_NAMES_LOCALE = Locale.forLanguageTag("es-EC");

    private final ResolvedComplex complex;
    private final PublicProfiles profiles;
    private final PublicCourts courts;

    public GetPublicComplex(ResolvedComplex complex, PublicProfiles profiles, PublicCourts courts) {
        this.complex = complex;
        this.profiles = profiles;
        this.courts = courts;
    }

    /** @throws ComplexUnavailableException if the complex is not active */
    public PublicComplexDetail detail() {
        ActiveComplex.require(complex);
        Optional<PublicProfile> profile = profiles.current();
        return new PublicComplexDetail(
                profile.map(PublicProfile::name).filter(name -> !name.isBlank()).orElseGet(complex::displayName),
                profile.map(PublicProfile::address).orElse(null),
                profile.map(PublicProfile::neighborhood).orElse(null),
                profile.map(PublicProfile::city).orElse(null),
                profile.map(PublicProfile::zone).orElse(null),
                profile.map(PublicProfile::location).orElse(null),
                ComplexDefaults.TIME_ZONE,
                profile.map(PublicProfile::photoIds).orElse(List.of()),
                courtsByName());
    }

    private List<PublicCourt> courtsByName() {
        Comparator<String> byName = Collator.getInstance(COURT_NAMES_LOCALE)::compare;
        return courts.activeCourts().stream()
                .sorted(Comparator.comparing(PublicCourt::name, byName).thenComparing(PublicCourt::id))
                .toList();
    }
}

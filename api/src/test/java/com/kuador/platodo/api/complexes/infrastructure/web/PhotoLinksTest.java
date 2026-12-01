package com.kuador.platodo.api.complexes.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** The cover photo URL the catalog keeps points at the public photo on the host of its complex. */
class PhotoLinksTest {

    @Test
    void buildsThePublicPhotoUrlOnTheHostOfTheComplex() {
        UUID photo = UUID.fromString("3f2b8c1d-5e6f-4a7b-8c9d-0e1f2a3b4c5d");

        assertThat(new PhotoLinks("https://{subdomain}.playtodoo.com").of("canchas-el-sol", photo)).isEqualTo(
                URI.create("https://canchas-el-sol.playtodoo.com/api/v1/public/complex/photos/" + photo));
    }

    @Test
    void aPatternWithoutTheSubdomainIsRejected() {
        assertThatThrownBy(() -> new PhotoLinks("https://playtodoo.com")).isInstanceOf(IllegalArgumentException.class);
    }
}

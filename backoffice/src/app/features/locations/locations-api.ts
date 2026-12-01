import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { API_BASE_URL } from '../../core/api/api-base-url';

/** `ZoneType` of contracts/locations.openapi.yaml: urban or rural parish. */
export type ZoneType = 'URBAN' | 'RURAL';

/** Ecuador only in the MVP (`countryCode` of the contract). */
export const LOCATION_COUNTRY_CODE = 'EC';

/** `City`: a canton of the location catalog. */
export interface City {
  readonly id: string;
  readonly name: string;
  readonly countryCode: string;
  readonly dpaCode: string | null;
  readonly active: boolean;
}

/** `Zone`: an urban or rural parish of a city. */
export interface Zone {
  readonly id: string;
  readonly cityId: string;
  readonly name: string;
  readonly type: ZoneType;
  readonly dpaCode: string | null;
  readonly active: boolean;
}

/** A city or a zone of the catalog: what a rename or an activation change acts on. */
export type LocationTarget =
  | { readonly kind: 'city'; readonly location: City }
  | { readonly kind: 'zone'; readonly location: Zone };

export type LocationKind = LocationTarget['kind'];

/** `CreateCityRequest`. */
export interface CreateCityRequest {
  readonly name: string;
  readonly countryCode: string;
  readonly dpaCode: string | null;
}

/** `CreateZoneRequest`. */
export interface CreateZoneRequest {
  readonly cityId: string;
  readonly name: string;
  readonly type: ZoneType;
  readonly dpaCode: string | null;
}

/** `UpdateCityRequest` and `UpdateZoneRequest`: rename, deactivate or reactivate. */
export interface UpdateLocationRequest {
  readonly name: string;
  readonly active: boolean;
}

/**
 * Operations of the «Location catalog» tag (SUPER_ADMIN, or OPERATOR with
 * `LOCATION_CATALOG_MANAGE`). There is no delete: cities and zones are only deactivated (D20).
 */
@Injectable({ providedIn: 'root' })
export class LocationsApi {
  private readonly http = inject(HttpClient);
  private readonly citiesUrl = `${inject(API_BASE_URL)}/locations/cities`;
  private readonly zonesUrl = `${inject(API_BASE_URL)}/locations/zones`;

  /** Every city, active or not, ordered by name. */
  listCities(): Observable<City[]> {
    return this.http.get<City[]>(this.citiesUrl);
  }

  createCity(request: CreateCityRequest): Observable<City> {
    return this.http.post<City>(this.citiesUrl, request);
  }

  updateCity(cityId: string, request: UpdateLocationRequest): Observable<City> {
    return this.http.put<City>(`${this.citiesUrl}/${encodeURIComponent(cityId)}`, request);
  }

  /** Every zone of the city, active or not, ordered by name. */
  listZones(cityId: string): Observable<Zone[]> {
    return this.http.get<Zone[]>(this.zonesUrl, { params: { cityId } });
  }

  createZone(request: CreateZoneRequest): Observable<Zone> {
    return this.http.post<Zone>(this.zonesUrl, request);
  }

  updateZone(zoneId: string, request: UpdateLocationRequest): Observable<Zone> {
    return this.http.put<Zone>(`${this.zonesUrl}/${encodeURIComponent(zoneId)}`, request);
  }

  /** Renames, deactivates or reactivates the city or zone of `target`. */
  update(target: LocationTarget, request: UpdateLocationRequest): Observable<LocationTarget> {
    return target.kind === 'city'
      ? this.updateCity(target.location.id, request).pipe(
          map((location) => ({ kind: 'city', location })),
        )
      : this.updateZone(target.location.id, request).pipe(
          map((location) => ({ kind: 'zone', location })),
        );
  }
}

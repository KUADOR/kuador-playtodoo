import {
  Component,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { RemoteValue } from '../../core/api/remote-value';
import { Alert } from '../../shared/ui/alert/alert';
import { Button } from '../../shared/ui/button/button';
import { Field } from '../../shared/ui/field/field';
import { Skeleton } from '../../shared/ui/skeleton/skeleton';
import { StatusBadge } from '../../shared/ui/status-badge/status-badge';
import { ActivationDialog } from './activation-dialog';
import { CityZonesSection } from './city-zones-section';
import { LocationEditing } from './location-editing';
import { LocationFormDialog } from './location-form-dialog';
import { ACTIVE_BADGE, INACTIVE_BADGE } from './location-texts';
import { City, LocationsApi } from './locations-api';
import { filterByName } from './name-filter';

const SKELETON_ROWS = 6;

/**
 * «Ubicaciones»: Kuador's catalog of cities (cantons) and zones (urban and rural parishes) of
 * Ecuador, which complexes pick in their public profile and players use to search (PLATODO-97,
 * D19 and D23). Adds, renames, deactivates and reactivates; never deletes (D20). Requires
 * `LOCATION_CATALOG_MANAGE`.
 */
@Component({
  selector: 'app-locations-page',
  imports: [
    ActivationDialog,
    Alert,
    Button,
    CityZonesSection,
    Field,
    LocationFormDialog,
    Skeleton,
    StatusBadge,
  ],
  templateUrl: './locations-page.html',
  styleUrl: './locations.css',
})
export class LocationsPage {
  private readonly api = inject(LocationsApi);
  private readonly injector = inject(Injector);

  protected readonly activeBadge = ACTIVE_BADGE;
  protected readonly inactiveBadge = INACTIVE_BADGE;
  protected readonly skeletonRows = SKELETON_ROWS;

  protected readonly cities = new RemoteValue<City[]>(() => this.api.listCities());
  protected readonly editing = new LocationEditing(() => void this.cities.load());
  protected readonly filter = signal('');
  protected readonly selectedCityId = signal<string | null>(null);

  protected readonly visibleCities = computed(() => {
    const state = this.cities.state();
    return state.status === 'ready' ? filterByName(state.value, this.filter()) : [];
  });
  /** Read from the loaded list, so a rename or deactivation shows up in the zones heading. */
  protected readonly selectedCity = computed(() => {
    const state = this.cities.state();
    const id = this.selectedCityId();
    return state.status === 'ready' ? (state.value.find((city) => city.id === id) ?? null) : null;
  });

  private readonly zonesSection = viewChild(CityZonesSection);

  constructor() {
    void this.cities.load();
  }

  protected showZones(city: City): void {
    this.selectedCityId.set(city.id);
    afterNextRender(() => this.zonesSection()?.focusHeading(), { injector: this.injector });
  }

  protected reload(): void {
    void this.cities.load();
  }
}

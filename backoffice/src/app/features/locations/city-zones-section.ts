import {
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { RemoteValue } from '../../core/api/remote-value';
import { Alert } from '../../shared/ui/alert/alert';
import { Button } from '../../shared/ui/button/button';
import { Field } from '../../shared/ui/field/field';
import { Skeleton } from '../../shared/ui/skeleton/skeleton';
import { StatusBadge } from '../../shared/ui/status-badge/status-badge';
import { ActivationDialog } from './activation-dialog';
import { LocationEditing } from './location-editing';
import { LocationFormDialog } from './location-form-dialog';
import { ACTIVE_BADGE, INACTIVE_BADGE, ZONE_TYPE_LABELS } from './location-texts';
import { City, LocationsApi, Zone } from './locations-api';
import { filterByName } from './name-filter';

const SKELETON_ROWS = 4;

/**
 * Zones (urban and rural parishes) of the city chosen in «Ubicaciones»: add, rename, deactivate
 * and reactivate them (criteria 19 and 20). There is no delete action.
 */
@Component({
  selector: 'app-city-zones-section',
  imports: [ActivationDialog, Alert, Button, Field, LocationFormDialog, Skeleton, StatusBadge],
  templateUrl: './city-zones-section.html',
  styleUrl: './locations.css',
})
export class CityZonesSection {
  private readonly api = inject(LocationsApi);

  readonly city = input.required<City>();

  protected readonly typeLabels = ZONE_TYPE_LABELS;
  protected readonly activeBadge = ACTIVE_BADGE;
  protected readonly inactiveBadge = INACTIVE_BADGE;
  protected readonly skeletonRows = SKELETON_ROWS;

  private readonly cityId = computed(() => this.city().id);
  protected readonly zones = new RemoteValue<Zone[]>(() =>
    this.api.listZones(untracked(this.cityId)),
  );
  protected readonly editing = new LocationEditing(() => void this.zones.load());
  protected readonly filter = signal('');
  protected readonly visibleZones = computed(() => {
    const state = this.zones.state();
    return state.status === 'ready' ? filterByName(state.value, this.filter()) : [];
  });

  private readonly heading = viewChild.required<ElementRef<HTMLElement>>('heading');

  constructor() {
    effect(() => {
      this.cityId();
      untracked(() => {
        this.filter.set('');
        this.editing.close();
        void this.zones.load();
      });
    });
  }

  /** Called when the city is chosen, so keyboard and screen reader users land on its zones. */
  focusHeading(): void {
    this.heading().nativeElement.focus();
  }

  protected reload(): void {
    void this.zones.load();
  }
}

import { signal } from '@angular/core';
import { LocationSaved, LocationForm } from './location-form-dialog';
import { LOCATION_NOTICES } from './location-texts';
import { LocationKind, LocationTarget } from './locations-api';

/**
 * Which dialog of a «Ubicaciones» list is open and what the list says after it closes. Shared by
 * the cities and the zones lists, which differ only in what they reload.
 */
export class LocationEditing {
  private readonly openForm = signal<LocationForm | null>(null);
  private readonly openActivation = signal<LocationTarget | null>(null);
  private readonly currentNotice = signal<string | null>(null);
  private readonly currentError = signal<string | null>(null);

  readonly form = this.openForm.asReadonly();
  readonly activation = this.openActivation.asReadonly();
  /** Success message of the last change, announced as a status. */
  readonly notice = this.currentNotice.asReadonly();
  /** The edited city or zone disappeared meanwhile. */
  readonly error = this.currentError.asReadonly();

  constructor(private readonly reload: () => void) {}

  edit(form: LocationForm): void {
    this.clearMessages();
    this.openForm.set(form);
  }

  toggleActive(target: LocationTarget): void {
    this.clearMessages();
    this.openActivation.set(target);
  }

  close(): void {
    this.openForm.set(null);
    this.openActivation.set(null);
  }

  dismissNotice(): void {
    this.currentNotice.set(null);
  }

  onSaved({ target, created }: LocationSaved): void {
    const notice = created ? LOCATION_NOTICES.created : LOCATION_NOTICES.renamed;
    this.finish(notice(target.kind, target.location.name));
  }

  onActivationChanged(target: LocationTarget): void {
    const notice = target.location.active
      ? LOCATION_NOTICES.activated
      : LOCATION_NOTICES.deactivated;
    this.finish(notice(target.kind, target.location.name));
  }

  onGone(kind: LocationKind): void {
    this.close();
    this.currentError.set(LOCATION_NOTICES.gone(kind));
    this.reload();
  }

  private finish(notice: string): void {
    this.close();
    this.currentNotice.set(notice);
    this.reload();
  }

  private clearMessages(): void {
    this.currentNotice.set(null);
    this.currentError.set(null);
  }
}

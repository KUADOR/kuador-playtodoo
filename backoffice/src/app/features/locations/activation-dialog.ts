import { Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { asApiError } from '../../core/api/api-error';
import { COMMON_MESSAGES, errorMessage } from '../../core/api/error-messages';
import { Alert } from '../../shared/ui/alert/alert';
import { Button } from '../../shared/ui/button/button';
import { Dialog } from '../../shared/ui/dialog/dialog';
import { ACTIVATION_TEXTS, LOCATION_ERROR_MESSAGES } from './location-texts';
import { LocationKind, LocationTarget, LocationsApi } from './locations-api';

/**
 * Confirms deactivating or reactivating a city or zone (criterion 20). Nothing is ever deleted:
 * the dialog says that complexes keep their location and that the change can be undone.
 */
@Component({
  selector: 'app-activation-dialog',
  imports: [Alert, Button, Dialog],
  template: `
    <app-dialog [heading]="heading()" [busy]="saving()" (closeRequest)="close()">
      <p>{{ effect() }}</p>
      @if (target().location.active) {
        <p>{{ texts.keepsComplexes }}</p>
      }
      @if (saveError(); as message) {
        <app-alert tone="error">{{ message }}</app-alert>
      }
      <app-button
        dialogActions
        data-dialog-initial-focus
        label="Cancelar"
        variant="secondary"
        [disabled]="saving()"
        (press)="close()"
      />
      <app-button
        dialogActions
        [label]="confirmLabel()"
        [variant]="target().location.active ? 'danger' : 'primary'"
        [loading]="saving()"
        (press)="confirm()"
      />
    </app-dialog>
  `,
  styles: `
    p {
      margin: 0;
    }
  `,
})
export class ActivationDialog {
  private readonly api = inject(LocationsApi);

  readonly target = input.required<LocationTarget>();

  readonly changed = output<LocationTarget>();
  /** The city or zone no longer exists: the page reloads its list. */
  readonly gone = output<LocationKind>();
  readonly closeRequest = output<void>();

  protected readonly texts = ACTIVATION_TEXTS;
  protected readonly heading = computed(() => ACTIVATION_TEXTS.heading(this.target()));
  protected readonly confirmLabel = computed(() => ACTIVATION_TEXTS.confirm(this.target()));
  protected readonly effect = computed(() => {
    const target = this.target();
    const effects = target.location.active
      ? ACTIVATION_TEXTS.deactivateEffect
      : ACTIVATION_TEXTS.activateEffect;
    return effects[target.kind];
  });

  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);

  protected close(): void {
    if (!this.saving()) {
      this.closeRequest.emit();
    }
  }

  protected async confirm(): Promise<void> {
    if (this.saving()) {
      return;
    }
    const target = this.target();
    this.saving.set(true);
    this.saveError.set(null);
    try {
      this.changed.emit(
        await firstValueFrom(
          this.api.update(target, { name: target.location.name, active: !target.location.active }),
        ),
      );
    } catch (error) {
      const failure = asApiError(error);
      if (failure.code === 'CITY_NOT_FOUND' || failure.code === 'ZONE_NOT_FOUND') {
        this.gone.emit(target.kind);
        return;
      }
      this.saveError.set(
        errorMessage(failure, COMMON_MESSAGES.saveFailed, LOCATION_ERROR_MESSAGES),
      );
    } finally {
      this.saving.set(false);
    }
  }
}

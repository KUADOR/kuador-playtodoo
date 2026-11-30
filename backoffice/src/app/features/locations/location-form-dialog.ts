import {
  Component,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  linkedSignal,
  output,
  signal,
  viewChildren,
} from '@angular/core';
import { Observable, firstValueFrom, map } from 'rxjs';
import { ApiError, asApiError } from '../../core/api/api-error';
import { COMMON_MESSAGES, errorMessage } from '../../core/api/error-messages';
import { Alert } from '../../shared/ui/alert/alert';
import { Button } from '../../shared/ui/button/button';
import { Dialog } from '../../shared/ui/dialog/dialog';
import { Field, FieldOption } from '../../shared/ui/field/field';
import { LOCATION_ERROR_MESSAGES, ZONE_TYPE_LABELS, nounOf } from './location-texts';
import {
  City,
  LOCATION_COUNTRY_CODE,
  LocationKind,
  LocationTarget,
  LocationsApi,
  ZoneType,
} from './locations-api';

/** `LocationName` of the contract. */
const NAME_MAX_LENGTH = 80;

/** `CityDpaCode` (province and canton) and `ZoneDpaCode` (plus parish) of the contract. */
const DPA_CODE_LENGTHS: Readonly<Record<LocationKind, number>> = { city: 4, zone: 6 };

/** What the dialog does: add a city, add a zone to a city, or rename either. */
export type LocationForm =
  | { readonly kind: 'create-city' }
  | { readonly kind: 'create-zone'; readonly city: City }
  | { readonly kind: 'rename'; readonly target: LocationTarget };

export interface LocationSaved {
  readonly target: LocationTarget;
  readonly created: boolean;
}

export const LOCATION_FORM_TEXTS = {
  nameRequired: 'Escribe el nombre.',
  nameTooLong: `Usa como máximo ${NAME_MAX_LENGTH} caracteres.`,
  typeRequired: 'Elige si la zona es urbana o rural.',
  dpaCodeInvalid: (length: number) =>
    `Escribe los ${length} dígitos del código DPA o déjalo vacío.`,
  dpaCodeHelp: (length: number) =>
    `Opcional. Código del INEC de ${length} dígitos. No se puede cambiar después.`,
  typeHelp: 'No se puede cambiar después de crear la zona.',
} as const;

const ZONE_TYPE_OPTIONS: readonly FieldOption[] = (
  Object.entries(ZONE_TYPE_LABELS) as [ZoneType, string][]
).map(([value, label]) => ({ value, label }));

interface LocationFormErrors {
  readonly name?: string;
  readonly type?: string;
  readonly dpaCode?: string;
}

const FIELD_ORDER: readonly (keyof LocationFormErrors)[] = ['name', 'type', 'dpaCode'];

function kindOf(form: LocationForm): LocationKind {
  switch (form.kind) {
    case 'create-city':
      return 'city';
    case 'create-zone':
      return 'zone';
    case 'rename':
      return form.target.kind;
  }
}

/**
 * Dialog of «Ubicaciones» to add a city, add a zone or rename either (criterion 19). The type and
 * the DPA code are set only when adding: the api keeps them unchanged afterwards.
 */
@Component({
  selector: 'app-location-form-dialog',
  imports: [Alert, Button, Dialog, Field],
  template: `
    <app-dialog [heading]="heading()" [busy]="saving()" (closeRequest)="close()">
      @if (cityOfNewZone(); as city) {
        <p class="location-form__context">Ciudad: {{ city.name }}</p>
      }
      <app-field
        label="Nombre"
        [required]="true"
        [maxLength]="nameMaxLength"
        [error]="errors().name"
        [disabled]="saving()"
        [value]="name()"
        (valueChange)="name.set($event)"
      />
      @if (form().kind !== 'rename') {
        @if (kind() === 'zone') {
          <app-field
            label="Tipo"
            kind="select"
            placeholder="Elige un tipo"
            [help]="texts.typeHelp"
            [options]="typeOptions"
            [error]="errors().type"
            [disabled]="saving()"
            [value]="type()"
            (valueChange)="type.set($event)"
          />
        }
        <app-field
          label="Código DPA"
          inputMode="numeric"
          [maxLength]="dpaCodeLength()"
          [help]="texts.dpaCodeHelp(dpaCodeLength())"
          [error]="errors().dpaCode"
          [disabled]="saving()"
          [value]="dpaCode()"
          (valueChange)="dpaCode.set($event)"
        />
      }
      @if (saveError(); as message) {
        <app-alert tone="error">{{ message }}</app-alert>
      }
      <app-button
        dialogActions
        label="Cancelar"
        variant="secondary"
        [disabled]="saving()"
        (press)="close()"
      />
      <app-button dialogActions [label]="submitLabel()" [loading]="saving()" (press)="save()" />
    </app-dialog>
  `,
  styles: `
    .location-form__context {
      margin: 0;
      color: var(--color-fg-muted);
    }
  `,
})
export class LocationFormDialog {
  private readonly api = inject(LocationsApi);
  private readonly injector = inject(Injector);

  readonly form = input.required<LocationForm>();

  readonly saved = output<LocationSaved>();
  /** The city or zone no longer exists: the page reloads its list. */
  readonly gone = output<LocationKind>();
  readonly closeRequest = output<void>();

  protected readonly texts = LOCATION_FORM_TEXTS;
  protected readonly typeOptions = ZONE_TYPE_OPTIONS;
  protected readonly nameMaxLength = NAME_MAX_LENGTH;

  protected readonly kind = computed(() => kindOf(this.form()));
  protected readonly dpaCodeLength = computed(() => DPA_CODE_LENGTHS[this.kind()]);
  protected readonly cityOfNewZone = computed(() => {
    const form = this.form();
    return form.kind === 'create-zone' ? form.city : null;
  });
  protected readonly heading = computed(() => {
    const form = this.form();
    return form.kind === 'rename'
      ? `Renombrar ${nounOf(form.target.kind)} «${form.target.location.name}»`
      : `Agregar ${nounOf(this.kind())}`;
  });
  protected readonly submitLabel = computed(() =>
    this.form().kind === 'rename' ? 'Guardar nombre' : `Agregar ${nounOf(this.kind())}`,
  );

  protected readonly name = linkedSignal(() => {
    const form = this.form();
    return form.kind === 'rename' ? form.target.location.name : '';
  });
  protected readonly type = signal('');
  protected readonly dpaCode = signal('');
  protected readonly errors = signal<LocationFormErrors>({});
  protected readonly saveError = signal<string | null>(null);
  protected readonly saving = signal(false);

  private readonly controls = viewChildren(Field);

  protected close(): void {
    if (!this.saving()) {
      this.closeRequest.emit();
    }
  }

  protected async save(): Promise<void> {
    if (this.saving() || !this.isValid()) {
      return;
    }
    this.saving.set(true);
    this.saveError.set(null);
    try {
      const target = await firstValueFrom(this.request());
      this.saved.emit({ target, created: this.form().kind !== 'rename' });
    } catch (error) {
      this.handleFailure(asApiError(error));
    } finally {
      this.saving.set(false);
    }
  }

  private request(): Observable<LocationTarget> {
    const form = this.form();
    const name = this.name().trim();
    const dpaCode = this.dpaCode().trim() || null;
    switch (form.kind) {
      case 'create-city':
        return this.api
          .createCity({ name, countryCode: LOCATION_COUNTRY_CODE, dpaCode })
          .pipe(map((location) => ({ kind: 'city', location })));
      case 'create-zone':
        return this.api
          .createZone({ cityId: form.city.id, name, type: this.type() as ZoneType, dpaCode })
          .pipe(map((location) => ({ kind: 'zone', location })));
      case 'rename':
        return this.api.update(form.target, { name, active: form.target.location.active });
    }
  }

  private isValid(): boolean {
    const creating = this.form().kind !== 'rename';
    const errors: LocationFormErrors = {
      name: this.nameError(this.name().trim()),
      type:
        creating && this.kind() === 'zone' && this.type() === ''
          ? LOCATION_FORM_TEXTS.typeRequired
          : undefined,
      dpaCode: creating ? this.dpaCodeError(this.dpaCode().trim()) : undefined,
    };
    this.showErrors(errors);
    return FIELD_ORDER.every((field) => errors[field] === undefined);
  }

  private nameError(name: string): string | undefined {
    if (name === '') {
      return LOCATION_FORM_TEXTS.nameRequired;
    }
    return name.length > NAME_MAX_LENGTH ? LOCATION_FORM_TEXTS.nameTooLong : undefined;
  }

  private dpaCodeError(code: string): string | undefined {
    const length = this.dpaCodeLength();
    const valid = code === '' || new RegExp(`^[0-9]{${length}}$`).test(code);
    return valid ? undefined : LOCATION_FORM_TEXTS.dpaCodeInvalid(length);
  }

  /** Shows the errors and moves the focus to the first field that has one. */
  private showErrors(errors: LocationFormErrors): void {
    this.errors.set(errors);
    const visibleFields = FIELD_ORDER.filter((field) => this.isFieldShown(field));
    const firstError = visibleFields.findIndex((field) => errors[field] !== undefined);
    if (firstError >= 0) {
      afterNextRender(() => this.controls()[firstError]?.focus(), { injector: this.injector });
    }
  }

  private isFieldShown(field: keyof LocationFormErrors): boolean {
    const creating = this.form().kind !== 'rename';
    switch (field) {
      case 'name':
        return true;
      case 'type':
        return creating && this.kind() === 'zone';
      case 'dpaCode':
        return creating;
    }
  }

  private handleFailure(error: ApiError): void {
    switch (error.code) {
      case 'CITY_NOT_FOUND':
        this.gone.emit('city');
        return;
      case 'ZONE_NOT_FOUND':
        this.gone.emit('zone');
        return;
      case 'LOCATION_NAME_TAKEN':
        this.showErrors({ name: LOCATION_ERROR_MESSAGES.LOCATION_NAME_TAKEN });
        return;
      case 'DPA_CODE_TAKEN':
        this.showErrors({ dpaCode: LOCATION_ERROR_MESSAGES.DPA_CODE_TAKEN });
        return;
      default:
        this.saveError.set(
          errorMessage(error, COMMON_MESSAGES.saveFailed, LOCATION_ERROR_MESSAGES),
        );
    }
  }
}

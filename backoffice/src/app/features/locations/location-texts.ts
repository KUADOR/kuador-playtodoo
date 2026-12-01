import { ErrorMessages } from '../../core/api/error-messages';
import { StatusBadgeSpec } from '../../shared/ui/status-badge/status-badge';
import { LocationKind, LocationTarget, ZoneType } from './locations-api';

/** Spanish noun of each kind; both are feminine, so the texts share their articles. */
const NOUNS: Readonly<Record<LocationKind, string>> = { city: 'ciudad', zone: 'zona' };

export const ZONE_TYPE_LABELS: Readonly<Record<ZoneType, string>> = {
  URBAN: 'Urbana',
  RURAL: 'Rural',
};

export const ACTIVE_BADGE: StatusBadgeSpec = { label: 'Activa', tone: 'success', icon: 'check' };
export const INACTIVE_BADGE: StatusBadgeSpec = {
  label: 'Inactiva',
  tone: 'neutral',
  icon: 'pause',
};

/** Texts of «Ubicaciones» shown after a change («{noun} «{name}»»). */
export const LOCATION_NOTICES = {
  created: (kind: LocationKind, name: string) => `Agregamos la ${NOUNS[kind]} «${name}».`,
  renamed: (kind: LocationKind, name: string) =>
    `Guardamos el nombre de la ${NOUNS[kind]} «${name}».`,
  activated: (kind: LocationKind, name: string) => `Activamos la ${NOUNS[kind]} «${name}».`,
  deactivated: (kind: LocationKind, name: string) => `Desactivamos la ${NOUNS[kind]} «${name}».`,
  gone: (kind: LocationKind) =>
    `No encontramos esa ${NOUNS[kind]}. Actualizamos la lista para que veas los datos vigentes.`,
} as const;

/** Headings and explanations of the activation dialog. */
export const ACTIVATION_TEXTS = {
  heading: (target: LocationTarget) =>
    `${target.location.active ? 'Desactivar' : 'Activar'} ${NOUNS[target.kind]} «${target.location.name}»`,
  confirm: (target: LocationTarget) =>
    `${target.location.active ? 'Desactivar' : 'Activar'} ${NOUNS[target.kind]}`,
  deactivateEffect: {
    city: 'Dejará de ofrecerse, junto con sus zonas, en las sugerencias de búsqueda y en las listas del perfil público.',
    zone: 'Dejará de ofrecerse en las sugerencias de búsqueda y en las listas del perfil público.',
  },
  activateEffect: {
    city: 'Volverá a ofrecerse, con sus zonas activas, en las sugerencias de búsqueda y en las listas del perfil público.',
    zone: 'Volverá a ofrecerse en las sugerencias de búsqueda y en las listas del perfil público.',
  },
  keepsComplexes:
    'Los complejos que ya la usan conservan su ubicación. No se elimina: puedes activarla otra vez cuando quieras.',
} as const;

/** Spanish texts of the error codes of contracts/locations.openapi.yaml («ProblemCode»). */
export const LOCATION_ERROR_MESSAGES: ErrorMessages = {
  INVALID_REQUEST: 'Revisa los datos e intenta de nuevo.',
  CAPABILITY_REVOKED: 'Ya no tienes permiso para administrar el catálogo de ubicaciones.',
  CITY_NOT_FOUND: 'No encontramos esa ciudad.',
  ZONE_NOT_FOUND: 'No encontramos esa zona.',
  LOCATION_NAME_TAKEN: 'Ya existe una ciudad o zona con ese nombre.',
  DPA_CODE_TAKEN: 'Ese código DPA ya está asignado.',
};

export function nounOf(kind: LocationKind): string {
  return NOUNS[kind];
}

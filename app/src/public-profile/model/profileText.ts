import type { MissingProfileItem, PublicProfileErrorCode } from '../api/publicProfileApi'

// Texts the complex reads in «Perfil público» (Pantallas W1 and W2 of PLATODO-97 and `ProblemCode` of
// contracts/public-complexes.openapi.yaml).

export const PROFILE_TEXT = {
  title: 'Perfil público',
  tabs: { data: 'Datos y ubicación', photos: 'Fotos' },
  readOnly: 'Solo lectura',
  readOnlyData: 'Solo el propietario puede cambiar estos datos.',
  discard: {
    title: '¿Descartar los cambios?',
    description: 'Los cambios que no guardaste se perderán.',
    keep: 'Seguir editando',
    confirm: 'Descartar cambios',
  },
  status: {
    notVisible: 'Tu complejo todavía no aparece en la búsqueda.',
    missingPrefix: 'Falta: ',
    visible: 'Tu complejo aparece en la búsqueda.',
  },
  data: {
    loadError: 'No pudimos cargar el perfil.',
    name: 'Nombre del complejo',
    address: 'Dirección exacta',
    addressHelp: 'Escribir la dirección no mueve el marcador: manda el punto marcado en el mapa.',
    neighborhood: 'Barrio (opcional)',
    city: 'Ciudad',
    cityPlaceholder: 'Elige la ciudad',
    zone: 'Zona',
    zonePlaceholder: 'Elige la zona',
    zoneNeedsCity: 'Primero elige la ciudad.',
    loadingZones: 'Cargando zonas…',
    citiesError: 'No pudimos cargar las ciudades.',
    zonesError: 'No pudimos cargar las zonas.',
    save: 'Guardar cambios',
    saved: 'Cambios guardados. Pueden tardar un momento en verse en la búsqueda.',
    saveError: 'No pudimos guardar los cambios. Inténtalo de nuevo.',
  },
  map: {
    label: 'Ubicación en el mapa',
    help: 'Haz clic en el mapa o arrastra el marcador.',
    region: 'Mapa para marcar la ubicación del complejo',
    noPoint: 'Aún no marcaste la ubicación.',
    point: (formatted: string) => `Punto: ${formatted}`,
    pointChanged: (formatted: string) => `Ubicación marcada en ${formatted}`,
    placeAtCenter: 'Colocar en el centro del mapa',
    nudgeGroup: 'Mover marcador',
    nudge: { north: 'Mover marcador al norte', south: 'Mover marcador al sur', east: 'Mover marcador al este', west: 'Mover marcador al oeste' },
    zoomIn: 'Acercar',
    zoomOut: 'Alejar',
    loading: 'Cargando el mapa…',
    error: 'No pudimos cargar el mapa.',
  },
  photos: {
    rules: (min: number, max: number) => `Sube de ${min} a ${max} fotos. La primera es la portada.`,
    formats: 'JPG, PNG o WEBP de hasta 5 MB.',
    count: (count: number, max: number) => `${count} de ${max} fotos`,
    listLabel: 'Fotos del complejo',
    empty: 'Todavía no hay fotos. Agrega al menos 1 para aparecer en la búsqueda.',
    add: 'Agregar fotos',
    maxReached: (max: number) => `Llegaste al máximo de ${max} fotos. Quita una para agregar otra.`,
    tooMany: (min: number, max: number, room: number) => `Puedes tener entre ${min} y ${max} fotos. Elige como máximo ${room}.`,
    invalidFile: 'Este archivo no se puede usar. Elige una imagen en JPG, PNG o WEBP de hasta 5 MB.',
    belowMinimum: (min: number, max: number) =>
      `Tu complejo necesita al menos ${min} foto. Puedes tener entre ${min} y ${max}.`,
    cover: 'Portada',
    alt: (position: number) => `Foto ${position}`,
    moveBefore: (position: number) => `Mover antes la foto ${position}`,
    moveAfter: (position: number) => `Mover después la foto ${position}`,
    makeCover: 'Usar como portada',
    photoSuffix: (position: number) => ` (foto ${position})`,
    remove: (position: number) => `Quitar foto ${position}`,
    retry: (position: number) => `Reintentar foto ${position}`,
    uploading: (position: number) => `Subiendo foto ${position}`,
    uploadFailed: 'No se pudo subir.',
    moved: (position: number, total: number) => `Foto movida a la posición ${position} de ${total}.`,
    madeCover: 'La foto es la nueva portada.',
    removed: (total: number) => `Foto quitada. Quedan ${total}.`,
    added: (count: number) => (count === 1 ? 'Se agregó 1 foto sin guardar.' : `Se agregaron ${count} fotos sin guardar.`),
    unsaved: 'Hay cambios sin guardar. Nada se publica hasta que guardes.',
    save: 'Guardar fotos',
    saving: 'Guardando fotos…',
    saved: 'Fotos guardadas. Pueden tardar un momento en verse en la búsqueda.',
    saveError: 'No pudimos guardar las fotos. Inténtalo de nuevo.',
    failedPending: 'Alguna foto no se pudo subir. Reinténtala o quítala para guardar.',
    loadError: 'No pudimos cargar las fotos.',
    readOnly: 'Solo el propietario puede cambiar las fotos.',
    loading: 'Cargando fotos…',
  },
  retry: 'Reintentar',
  loadingProfile: 'Cargando el perfil…',
} as const

export const PROFILE_ERRORS = {
  name: 'Escribe el nombre del complejo.',
  address: 'Escribe la dirección exacta.',
  city: 'Elige la ciudad.',
  zone: 'Elige la zona.',
  point: 'Marca la ubicación en el mapa.',
} as const

const MISSING_ITEM_TEXT: Record<MissingProfileItem, string> = {
  NAME: 'nombre',
  ADDRESS: 'dirección',
  LOCATION_POINT: 'ubicación',
  ZONE: 'zona',
  PHOTO: 'fotos',
}

/** «nombre · ubicación · fotos», in the order of the contract. */
export function describeMissing(missing: MissingProfileItem[]): string {
  return missing.map((item) => MISSING_ITEM_TEXT[item]).join(' · ')
}

/** Spanish text of `ProblemCode` (contracts/public-complexes.openapi.yaml), or `fallback` for other failures. */
const PROBLEM_TEXT: Partial<Record<PublicProfileErrorCode, string>> = {
  UNAUTHENTICATED: 'Inicia sesión para continuar.',
  FORBIDDEN: 'No tienes permiso para esta acción.',
  VALIDATION_FAILED: 'Revisa los campos marcados.',
  LOCATION_INVALID: 'Elige una ciudad y una zona válidas de la lista.',
  PHOTO_TYPE_NOT_ALLOWED: 'La foto debe ser JPG, PNG o WEBP.',
  PHOTO_TOO_LARGE: 'La foto supera el máximo de 5 MB.',
  PHOTO_LIMIT_REACHED: 'Puedes tener como máximo 5 fotos.',
  PHOTO_MINIMUM_REQUIRED: 'El complejo debe tener al menos 1 foto.',
}

export function problemText(code: PublicProfileErrorCode | undefined, fallback: string): string {
  return (code && PROBLEM_TEXT[code]) || fallback
}

import type { PublicProfile, UpdatePublicProfileRequest } from '../api/publicProfileApi'
import { samePoint } from './geoPoint'
import type { GeoPoint } from './geoPoint'
import { PROFILE_ERRORS } from './profileText'

/** What the owner edits in «Datos y ubicación». */
export interface ProfileFormValues {
  name: string
  address: string
  neighborhood: string
  cityId: string
  zoneId: string
  point: GeoPoint | null
}

export type ProfileField = 'name' | 'address' | 'cityId' | 'zoneId' | 'point'

export type ProfileFormErrors = Partial<Record<ProfileField, string>>

/** Order of the fields on screen: the focus goes to the first error. */
export const FIELD_ORDER: ProfileField[] = ['name', 'address', 'cityId', 'zoneId', 'point']

/** Limits of `UpdatePublicProfileRequest`. */
export const MAX_LENGTH = { name: 120, address: 200, neighborhood: 80 } as const

export function toFormValues(profile: PublicProfile): ProfileFormValues {
  const hasPoint = profile.latitude !== null && profile.longitude !== null
  return {
    name: profile.name ?? '',
    address: profile.address ?? '',
    neighborhood: profile.neighborhood ?? '',
    cityId: profile.city?.id ?? '',
    zoneId: profile.zone?.id ?? '',
    point: hasPoint ? { latitude: profile.latitude as number, longitude: profile.longitude as number } : null,
  }
}

export function validateProfileForm(values: ProfileFormValues): ProfileFormErrors {
  const errors: ProfileFormErrors = {}
  if (!values.name.trim()) errors.name = PROFILE_ERRORS.name
  if (!values.address.trim()) errors.address = PROFILE_ERRORS.address
  if (!values.cityId) errors.cityId = PROFILE_ERRORS.city
  if (!values.zoneId) errors.zoneId = PROFILE_ERRORS.zone
  if (!values.point) errors.point = PROFILE_ERRORS.point
  return errors
}

export function firstInvalidField(errors: ProfileFormErrors): ProfileField | undefined {
  return FIELD_ORDER.find((field) => errors[field])
}

/** Only call with values that passed `validateProfileForm`. */
export function toUpdateRequest(values: ProfileFormValues): UpdatePublicProfileRequest {
  if (!values.point) throw new Error('toUpdateRequest needs a point: validate the form first')
  const neighborhood = values.neighborhood.trim()
  return {
    name: values.name.trim(),
    address: values.address.trim(),
    neighborhood: neighborhood || null,
    latitude: values.point.latitude,
    longitude: values.point.longitude,
    cityId: values.cityId,
    zoneId: values.zoneId,
  }
}

export function isProfileFormDirty(current: ProfileFormValues, saved: ProfileFormValues): boolean {
  return (
    current.name !== saved.name ||
    current.address !== saved.address ||
    current.neighborhood !== saved.neighborhood ||
    current.cityId !== saved.cityId ||
    current.zoneId !== saved.zoneId ||
    !samePoint(current.point, saved.point)
  )
}

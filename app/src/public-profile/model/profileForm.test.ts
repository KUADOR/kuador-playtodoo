import { describe, expect, it } from 'vitest'
import type { PublicProfile } from '../api/publicProfileApi'
import { firstInvalidField, isProfileFormDirty, toFormValues, toUpdateRequest, validateProfileForm } from './profileForm'
import { describeMissing } from './profileText'

const EMPTY: PublicProfile = {
  name: 'Canchas El Sol',
  address: null,
  neighborhood: null,
  latitude: null,
  longitude: null,
  city: null,
  zone: null,
  complete: false,
  missing: ['ADDRESS', 'LOCATION_POINT', 'ZONE', 'PHOTO'],
  visibleInSearch: false,
}

const COMPLETE: PublicProfile = {
  ...EMPTY,
  address: 'Av. Amazonas N34-120',
  neighborhood: 'El Batán',
  latitude: -0.1765,
  longitude: -78.4802,
  city: { id: 'quito', name: 'Quito' },
  zone: { id: 'inaquito', name: 'Iñaquito' },
  complete: true,
  missing: [],
  visibleInSearch: true,
}

describe('profile form', () => {
  it('asks for every required field in screen order, in Spanish', () => {
    const errors = validateProfileForm({ ...toFormValues(EMPTY), name: '  ' })

    expect(errors).toEqual({
      name: 'Escribe el nombre del complejo.',
      address: 'Escribe la dirección exacta.',
      cityId: 'Elige la ciudad.',
      zoneId: 'Elige la zona.',
      point: 'Marca la ubicación en el mapa.',
    })
    expect(firstInvalidField(errors)).toBe('name')
  })

  it('accepts a complete profile and builds the request with trimmed text and only latitude and longitude', () => {
    const values = { ...toFormValues(COMPLETE), name: ' Canchas El Sol ', neighborhood: ' ' }

    expect(validateProfileForm(values)).toEqual({})
    expect(toUpdateRequest(values)).toEqual({
      name: 'Canchas El Sol',
      address: 'Av. Amazonas N34-120',
      neighborhood: null,
      latitude: -0.1765,
      longitude: -78.4802,
      cityId: 'quito',
      zoneId: 'inaquito',
    })
  })

  it('is dirty only when something changed, including the point', () => {
    const saved = toFormValues(COMPLETE)

    expect(isProfileFormDirty({ ...saved }, saved)).toBe(false)
    expect(isProfileFormDirty({ ...saved, point: { latitude: -0.1766, longitude: -78.4802 } }, saved)).toBe(true)
  })

  it('tells what is missing to appear in the search', () => {
    expect(describeMissing(EMPTY.missing)).toBe('dirección · ubicación · zona · fotos')
  })
})

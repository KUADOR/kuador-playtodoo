import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Alert, Button, Field } from '../../shared/ui'
import type { LocationsApi } from '../api/locationsApi'
import { PublicProfileApiError } from '../api/publicProfileApi'
import type { PublicProfile, PublicProfileApi } from '../api/publicProfileApi'
import type { TileSource } from '../map/mapTiles'
import { MapPointPicker } from '../map/MapPointPicker'
import type { MapViewFactory } from '../map/mapView'
import type { GeoPoint } from '../model/geoPoint'
import { isProfileFormDirty, MAX_LENGTH, toFormValues, toUpdateRequest, validateProfileForm } from '../model/profileForm'
import type { ProfileField, ProfileFormErrors, ProfileFormValues } from '../model/profileForm'
import { PROFILE_TEXT, problemText } from '../model/profileText'
import { LocationFields } from './LocationFields'
import styles from './PublicProfile.module.css'

const TEXT = PROFILE_TEXT.data
const ERROR_FOCUS_SELECTOR = '[data-error-focus="true"]'

type SaveState = { status: 'idle' } | { status: 'saving' } | { status: 'saved' } | { status: 'failed'; message: string }

export interface ProfileDataTabProps {
  profile: PublicProfile
  api: Pick<PublicProfileApi, 'updateProfile'>
  locationsApi: LocationsApi
  canEdit: boolean
  tiles: TileSource
  createMapView: MapViewFactory
  onSaved(profile: PublicProfile): void
  onDirtyChange(dirty: boolean): void
}

/** Pantalla W1 · Datos y ubicación: name, address, city and zone, and the point on the map. */
export function ProfileDataTab({ profile, api, locationsApi, canEdit, tiles, createMapView, onSaved, onDirtyChange }: ProfileDataTabProps) {
  const [saved, setSaved] = useState(() => toFormValues(profile))
  const [values, setValues] = useState(saved)
  const [errors, setErrors] = useState<ProfileFormErrors>({})
  const [save, setSave] = useState<SaveState>({ status: 'idle' })
  const [focusRequest, setFocusRequest] = useState(0)
  const formRef = useRef<HTMLFormElement>(null)
  const saving = save.status === 'saving'
  const dirty = isProfileFormDirty(values, saved)

  useEffect(() => onDirtyChange(dirty), [dirty, onDirtyChange])

  useEffect(() => {
    if (focusRequest > 0) formRef.current?.querySelector<HTMLElement>(ERROR_FOCUS_SELECTOR)?.focus()
  }, [focusRequest])

  function change(patch: Partial<ProfileFormValues>, fields: ProfileField[]) {
    if (saving) return
    setValues((previous) => ({ ...previous, ...patch }))
    setErrors((previous) => withoutFields(previous, fields))
    setSave({ status: 'idle' })
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    const found = validateProfileForm(values)
    setErrors(found)
    if (Object.keys(found).length > 0) {
      setFocusRequest((value) => value + 1)
      return
    }
    setSave({ status: 'saving' })
    try {
      const updated = await api.updateProfile(toUpdateRequest(values))
      const next = toFormValues(updated)
      setSaved(next)
      setValues(next)
      setSave({ status: 'saved' })
      onSaved(updated)
    } catch (error) {
      const code = error instanceof PublicProfileApiError ? error.code : undefined
      setSave({ status: 'failed', message: problemText(code, TEXT.saveError) })
    }
  }

  const readOnly = !canEdit
  return (
    <form ref={formRef} className={styles.form} noValidate onSubmit={submit} aria-busy={saving || undefined}>
      {readOnly && <Alert variant="info" title={PROFILE_TEXT.readOnly}>{PROFILE_TEXT.readOnlyData}</Alert>}
      <Field
        kind="text"
        label={TEXT.name}
        value={values.name}
        maxLength={MAX_LENGTH.name}
        autoComplete="organization"
        onChange={(event) => change({ name: event.target.value }, ['name'])}
        disabled={readOnly || saving}
        error={errors.name}
        data-error-focus={errors.name ? true : undefined}
      />
      <Field
        kind="text"
        label={TEXT.address}
        help={canEdit ? TEXT.addressHelp : undefined}
        value={values.address}
        maxLength={MAX_LENGTH.address}
        autoComplete="street-address"
        onChange={(event) => change({ address: event.target.value }, ['address'])}
        disabled={readOnly || saving}
        error={errors.address}
        data-error-focus={errors.address ? true : undefined}
      />
      <Field
        kind="text"
        label={TEXT.neighborhood}
        value={values.neighborhood}
        maxLength={MAX_LENGTH.neighborhood}
        onChange={(event) => change({ neighborhood: event.target.value }, [])}
        disabled={readOnly || saving}
      />
      <LocationFields
        api={locationsApi}
        cityId={values.cityId}
        zoneId={values.zoneId}
        onCityChange={(cityId) => change({ cityId, zoneId: '' }, ['cityId', 'zoneId'])}
        onZoneChange={(zoneId) => change({ zoneId }, ['zoneId'])}
        cityError={errors.cityId}
        zoneError={errors.zoneId}
        disabled={readOnly || saving}
      />
      <MapPointPicker
        point={values.point}
        onChange={(point: GeoPoint) => change({ point }, ['point'])}
        editable={canEdit}
        tiles={tiles}
        createMapView={createMapView}
        error={errors.point}
      />
      {save.status === 'saved' && <Alert variant="success" title={TEXT.saved} />}
      {save.status === 'failed' && <Alert variant="error" title={save.message} />}
      {canEdit && (
        <div className={styles.actions}>
          <Button type="submit" label={TEXT.save} loading={saving} className={styles.submit} />
        </div>
      )}
    </form>
  )
}

function withoutFields(errors: ProfileFormErrors, fields: ProfileField[]): ProfileFormErrors {
  const next = { ...errors }
  fields.forEach((field) => delete next[field])
  return next
}

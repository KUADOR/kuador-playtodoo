import { useCallback } from 'react'
import { Button, Field } from '../../shared/ui'
import type { FieldOption } from '../../shared/ui'
import type { LocationsApi } from '../api/locationsApi'
import { PROFILE_TEXT } from '../model/profileText'
import { useRemoteData } from './useRemoteData'
import styles from './PublicProfile.module.css'

const TEXT = PROFILE_TEXT.data

export interface LocationFieldsProps {
  api: LocationsApi
  cityId: string
  zoneId: string
  /** Choosing another city clears the zone. */
  onCityChange(cityId: string): void
  onZoneChange(zoneId: string): void
  cityError?: string
  zoneError?: string
  disabled: boolean
}

const toOptions = (items: { id: string; name: string }[]): FieldOption[] => items.map(({ id, name }) => ({ value: id, label: name }))

/** City (canton) and zone (urban or rural parish) in chained lists from the location catalog (D12). */
export function LocationFields({ api, cityId, zoneId, onCityChange, onZoneChange, cityError, zoneError, disabled }: LocationFieldsProps) {
  const loadCities = useCallback(() => api.listCities(), [api])
  const loadZones = useCallback(() => api.listZones(cityId), [api, cityId])
  const cities = useRemoteData(loadCities)
  const zones = useRemoteData(cityId ? loadZones : null)

  const zoneHelp = !cityId ? TEXT.zoneNeedsCity : zones.data.status === 'loading' ? TEXT.loadingZones : undefined

  return (
    <>
      <Field
        kind="select"
        label={TEXT.city}
        placeholder={TEXT.cityPlaceholder}
        options={cities.data.status === 'ready' ? toOptions(cities.data.data) : []}
        value={cityId}
        onChange={(event) => onCityChange(event.target.value)}
        disabled={disabled || cities.data.status !== 'ready'}
        error={cityError}
        data-error-focus={cityError ? true : undefined}
      />
      {cities.data.status === 'error' && <LoadFailure text={TEXT.citiesError} onRetry={cities.retry} />}
      <Field
        kind="select"
        label={TEXT.zone}
        placeholder={TEXT.zonePlaceholder}
        options={zones.data.status === 'ready' ? toOptions(zones.data.data) : []}
        value={zoneId}
        onChange={(event) => onZoneChange(event.target.value)}
        disabled={disabled || !cityId || zones.data.status !== 'ready'}
        help={zoneHelp}
        error={zoneError}
        data-error-focus={zoneError ? true : undefined}
      />
      {cityId && zones.data.status === 'error' && <LoadFailure text={TEXT.zonesError} onRetry={zones.retry} />}
    </>
  )
}

function LoadFailure({ text, onRetry }: { text: string; onRetry: () => void }) {
  return (
    <div className={styles.inlineFailure} role="alert">
      <span>{text}</span>
      <Button variant="text" label={PROFILE_TEXT.retry} onClick={onRetry} />
    </div>
  )
}

import { useEffect, useState } from 'react'
import { createInMemoryLocationsApi } from '../../public-profile/api/inMemoryLocationsApi'
import type { CityWithZones } from '../../public-profile/api/inMemoryLocationsApi'
import { createInMemoryPublicProfileApi } from '../../public-profile/api/inMemoryPublicProfileApi'
import { createLeafletMapView } from '../../public-profile/map/leafletMapView'
import { resolveTileSource } from '../../public-profile/map/mapTiles'
import { PublicProfilePage } from '../../public-profile/screens/PublicProfilePage'
import type { ProfileTab } from '../../public-profile/screens/PublicProfilePage'
import { PUBLIC_PROFILE_MOCK_PATH, PUBLIC_PROFILE_PHOTOS_MOCK_PATH } from '../../app/routes'

// Development-only composition of «Perfil público» against the mocks of contracts/public-complexes.openapi.yaml
// and contracts/locations.openapi.yaml, to see its states without an api. The real section lives at
// /public-profile (PublicProfileRoute). Cities and zones are the samples of the contract, not the INEC catalog.
// `?solo-lectura` shows the screens as a role that may read but not edit; `?falla-subida` makes every
// upload fail.

const MOCK_LATENCY_MS = 400

const SAMPLE_CITIES: CityWithZones[] = [
  {
    id: '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d',
    name: 'Quito',
    zones: [
      { id: '7e8f9a0b-1c2d-4e3f-8a4b-5c6d7e8f9a0b', name: 'Calderón', type: 'RURAL' },
      { id: '1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f', name: 'Iñaquito', type: 'URBAN' },
    ],
  },
  {
    id: '2b3c4d5e-6f7a-4b8c-9d0e-1f2a3b4c5d6e',
    name: 'Guayaquil',
    zones: [{ id: '3d4e5f6a-7b8c-4d9e-8f0a-1b2c3d4e5f6a', name: 'Tarqui', type: 'URBAN' }],
  },
]

const TAB_PATHS: Record<ProfileTab, string> = { data: PUBLIC_PROFILE_MOCK_PATH, photos: PUBLIC_PROFILE_PHOTOS_MOCK_PATH }

const tabOf = (pathname: string): ProfileTab => (pathname === PUBLIC_PROFILE_PHOTOS_MOCK_PATH ? 'photos' : 'data')

export default function PublicProfileMock() {
  const [setup] = useState(() => {
    const params = new URLSearchParams(window.location.search)
    const failUploads = params.has('falla-subida')
    return {
      canEdit: !params.has('solo-lectura'),
      tiles: resolveTileSource(import.meta.env.VITE_MAPTILER_API_KEY),
      locationsApi: createInMemoryLocationsApi({ cities: SAMPLE_CITIES, latencyMs: MOCK_LATENCY_MS }),
      api: createInMemoryPublicProfileApi({
        cities: SAMPLE_CITIES,
        profile: { name: 'Canchas El Sol' },
        latencyMs: MOCK_LATENCY_MS,
        urlOf: (file) => URL.createObjectURL(file),
        failUploadOf: () => failUploads,
      }),
    }
  })
  const [tab, setTab] = useState(() => tabOf(window.location.pathname))

  useEffect(() => {
    const syncTab = () => setTab(tabOf(window.location.pathname))
    window.addEventListener('popstate', syncTab)
    return () => window.removeEventListener('popstate', syncTab)
  }, [])

  function changeTab(next: ProfileTab) {
    window.history.pushState(null, '', `${TAB_PATHS[next]}${window.location.search}`)
    setTab(next)
  }

  return (
    <PublicProfilePage
      api={setup.api}
      locationsApi={setup.locationsApi}
      canEdit={setup.canEdit}
      tiles={setup.tiles}
      createMapView={createLeafletMapView}
      tab={tab}
      onTabChange={changeTab}
    />
  )
}

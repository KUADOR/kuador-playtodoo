import { useMemo } from 'react'
import { PUBLIC_PROFILE_PATH, PUBLIC_PROFILE_PHOTOS_PATH } from '../app/routes'
import { resolveGlobalApiUrl } from '../tenant/model/platformUrl'
import type { BearerAuth } from './api/httpClient'
import { createHttpLocationsApi } from './api/httpLocationsApi'
import { createHttpPublicProfileApi } from './api/httpPublicProfileApi'
import { createLeafletMapView } from './map/leafletMapView'
import { resolveTileSource } from './map/mapTiles'
import { PublicProfilePage } from './screens/PublicProfilePage'
import type { ProfileTab } from './screens/PublicProfilePage'

const TAB_PATHS: Record<ProfileTab, string> = { data: PUBLIC_PROFILE_PATH, photos: PUBLIC_PROFILE_PHOTOS_PATH }

export interface PublicProfileRouteProps {
  auth: BearerAuth
  canEdit: boolean
  pathname: string
  navigate(path: string): void
}

/**
 * «Perfil público» on the real api: the profile and photos on the host of the complex with the staff session, and
 * the location lists on the global host. Loaded on demand, so Leaflet only reaches the staff that opens it.
 */
export default function PublicProfileRoute({ auth, canEdit, pathname, navigate }: PublicProfileRouteProps) {
  const apis = useMemo(
    () => ({
      api: createHttpPublicProfileApi(auth),
      locationsApi: createHttpLocationsApi(resolveGlobalApiUrl(import.meta.env.VITE_GLOBAL_API_URL, window.location)),
      tiles: resolveTileSource(import.meta.env.VITE_MAPTILER_API_KEY),
    }),
    [auth],
  )
  const tab: ProfileTab = pathname === PUBLIC_PROFILE_PHOTOS_PATH ? 'photos' : 'data'

  return (
    <PublicProfilePage
      api={apis.api}
      locationsApi={apis.locationsApi}
      canEdit={canEdit}
      tiles={apis.tiles}
      createMapView={createLeafletMapView}
      tab={tab}
      onTabChange={(next) => navigate(TAB_PATHS[next])}
    />
  )
}

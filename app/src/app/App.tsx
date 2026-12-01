import { lazy, Suspense } from 'react'
import { createHttpStaffAuthApi } from '../staff-session/api/staffAuthApi'
import { createStaffSessionStore } from '../staff-session/model/staffSessionStore'
import { createHttpTenantApi } from '../tenant/api/httpTenantApi'
import { resolvePlatformUrl } from '../tenant/model/platformUrl'
import { TenantGate } from '../tenant/screens/TenantGate'
import { ComplexApp } from './ComplexApp'
import { resolveRoute } from './routes'

// `import.meta.env.DEV` is replaced at build time, so the development screens are left out of production bundles.
const DesignCatalog = import.meta.env.DEV ? lazy(() => import('../dev/design/DesignCatalog')) : null
const StaffCalendarMock = import.meta.env.DEV ? lazy(() => import('../dev/staff-calendar/StaffCalendarMock')) : null
const TenantStateMock = import.meta.env.DEV ? lazy(() => import('../dev/tenant-state/TenantStateMock')) : null
const PublicProfileMock = import.meta.env.DEV ? lazy(() => import('../dev/public-profile/PublicProfileMock')) : null

const tenantApi = createHttpTenantApi()
const staffAuthApi = createHttpStaffAuthApi()
const staffSessionStore = createStaffSessionStore(window.sessionStorage)

export function App() {
  const route = resolveRoute(window.location.pathname, import.meta.env.DEV)
  const DevelopmentScreen =
    (route === 'design-catalog' && DesignCatalog) ||
    (route === 'staff-calendar-mock' && StaffCalendarMock) ||
    (route === 'tenant-state-mock' && TenantStateMock) ||
    (route === 'public-profile-mock' && PublicProfileMock) ||
    null

  if (DevelopmentScreen) {
    return (
      <Suspense fallback={null}>
        <DevelopmentScreen />
      </Suspense>
    )
  }
  return (
    <TenantGate api={tenantApi} platformUrl={resolvePlatformUrl(import.meta.env.VITE_PLATFORM_URL, window.location)}>
      <ComplexApp authApi={staffAuthApi} sessionStore={staffSessionStore} />
    </TenantGate>
  )
}

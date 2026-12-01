export const DESIGN_CATALOG_PATH = '/dev/design'
export const STAFF_CALENDAR_MOCK_PATH = '/dev/staff-calendar'
export const TENANT_STATE_MOCK_PATH = '/dev/tenant-state'
export const PUBLIC_PROFILE_MOCK_PATH = '/dev/public-profile'
export const PUBLIC_PROFILE_PHOTOS_MOCK_PATH = '/dev/public-profile/photos'

export const HOME_PATH = '/'
export const SIGN_IN_PATH = '/sign-in'
export const PUBLIC_PROFILE_PATH = '/public-profile'
export const PUBLIC_PROFILE_PHOTOS_PATH = '/public-profile/photos'

export type Route =
  | 'home'
  | 'sign-in'
  | 'public-profile'
  | 'design-catalog'
  | 'staff-calendar-mock'
  | 'tenant-state-mock'
  | 'public-profile-mock'

const ROUTES: Record<string, Route> = {
  [SIGN_IN_PATH]: 'sign-in',
  [PUBLIC_PROFILE_PATH]: 'public-profile',
  [PUBLIC_PROFILE_PHOTOS_PATH]: 'public-profile',
}

const DEVELOPMENT_ROUTES: Record<string, Route> = {
  [DESIGN_CATALOG_PATH]: 'design-catalog',
  [STAFF_CALENDAR_MOCK_PATH]: 'staff-calendar-mock',
  [TENANT_STATE_MOCK_PATH]: 'tenant-state-mock',
  [PUBLIC_PROFILE_MOCK_PATH]: 'public-profile-mock',
  [PUBLIC_PROFILE_PHOTOS_MOCK_PATH]: 'public-profile-mock',
}

/**
 * The sign in of the staff and «Perfil público» are served for real on the api (PLATODO-149). The design catalog
 * and the screens on the api mocks only exist in development builds; the staff calendar is served for real once
 * the courts contract exists. Any other path is the start page of the complex.
 */
export function resolveRoute(pathname: string, isDevelopment: boolean): Route {
  return ROUTES[pathname] ?? (isDevelopment ? DEVELOPMENT_ROUTES[pathname] : undefined) ?? 'home'
}

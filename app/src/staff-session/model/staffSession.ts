// Session of a staff member of the complex: the access token issued by `POST /auth/staff/login`
// (contracts/tenancy.openapi.yaml) and the role it carries in its `role` claim.

/** Roles of the staff of a complex. Only the owner edits the public profile; the admin reads it (D16). */
export type StaffRole = 'OWNER' | 'ADMIN' | 'STAFF'

const STAFF_ROLES: readonly string[] = ['OWNER', 'ADMIN', 'STAFF'] satisfies StaffRole[]
const MILLISECONDS_PER_SECOND = 1000

export interface StaffSession {
  accessToken: string
  role: StaffRole
  /** Epoch milliseconds after which the api no longer accepts the token. */
  expiresAt: number
}

export const canReadPublicProfile = (role: StaffRole) => role === 'OWNER' || role === 'ADMIN'
export const canEditPublicProfile = (role: StaffRole) => role === 'OWNER'

/**
 * The session of a token just issued, or null when the token does not carry a known staff role. The role only
 * decides what the screens offer: the api checks the token on every request.
 */
export function sessionOfToken(accessToken: string, expiresInSeconds: number, now: number): StaffSession | null {
  const role = roleClaimOf(accessToken)
  if (!role) return null
  return { accessToken, role, expiresAt: now + expiresInSeconds * MILLISECONDS_PER_SECOND }
}

function roleClaimOf(accessToken: string): StaffRole | null {
  const payload = accessToken.split('.')[1]
  if (!payload) return null
  try {
    const claims: unknown = JSON.parse(decodeBase64Url(payload))
    const role = (claims as { role?: unknown } | null)?.role
    return typeof role === 'string' && STAFF_ROLES.includes(role) ? (role as StaffRole) : null
  } catch {
    // Not a JWT payload: the caller rejects the token as outside the contract.
    return null
  }
}

function decodeBase64Url(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/')
  const bytes = Uint8Array.from(atob(base64), (char) => char.charCodeAt(0))
  return new TextDecoder().decode(bytes)
}

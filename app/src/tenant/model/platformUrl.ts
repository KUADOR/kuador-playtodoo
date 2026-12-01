// URLs of the environment derived from the host of the complex: tenant hosts are always `{subdomain}.{root domain}`
// (`playtodoo.root-domain` in the api), and the global host of the api is `api.{root domain}` (ADR-002).

export interface HostLocation {
  protocol: string
  hostname: string
  port: string
}

const GLOBAL_API_LABEL = 'api'
const API_PATH = '/api/v1'

/**
 * Destination of «Ir a Playtodoo»: the URL configured in `VITE_PLATFORM_URL` or, when it is not set, the current
 * host without its first label (`elsol.playtodoo.com` → `playtodoo.com`, `elsol.localhost:5173` → `localhost:5173`).
 */
export function resolvePlatformUrl(configuredUrl: string | undefined, location: HostLocation): string {
  if (configuredUrl) return configuredUrl
  return `${originOf(location, rootHostname(location.hostname))}/`
}

/**
 * Base URL of the global host of the api, for what belongs to no complex (the location lists): the URL configured
 * in `VITE_GLOBAL_API_URL` or, when it is not set, `api.{root domain}` (`elsol.playtodoo.com` →
 * `https://api.playtodoo.com/api/v1`).
 */
export function resolveGlobalApiUrl(configuredUrl: string | undefined, location: HostLocation): string {
  if (configuredUrl) return configuredUrl
  return `${originOf(location, `${GLOBAL_API_LABEL}.${rootHostname(location.hostname)}`)}${API_PATH}`
}

function rootHostname(hostname: string): string {
  const labels = hostname.split('.')
  return labels.length > 1 ? labels.slice(1).join('.') : hostname
}

function originOf({ protocol, port }: HostLocation, hostname: string): string {
  return `${protocol}//${hostname}${port ? `:${port}` : ''}`
}

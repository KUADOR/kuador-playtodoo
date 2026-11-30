import { PublicProfileApiError } from './publicProfileApi'
import type { PublicProfileProblemCode } from './publicProfileApi'

const ACCEPT = 'application/json, application/problem+json'

interface ProblemBody {
  code?: PublicProfileProblemCode
}

export interface JsonRequest {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  /** Serialized as JSON. */
  json?: unknown
  /** Sent as is (multipart). Mutually exclusive with `json`. */
  formData?: FormData
}

export type HttpClient = <T>(path: string, request?: JsonRequest) => Promise<T>

/**
 * `fetch` wrapper shared by the adapters of this module: sends the session cookie of the complex, maps
 * Problem Details to `PublicProfileApiError` and returns `undefined` for `204 No Content`.
 */
export function createHttpClient(baseUrl: string, fetchFn: typeof fetch, credentials: RequestCredentials): HttpClient {
  return async function send<T>(path: string, { method = 'GET', json, formData }: JsonRequest = {}): Promise<T> {
    const headers: Record<string, string> = { Accept: ACCEPT }
    if (json !== undefined) headers['Content-Type'] = 'application/json'
    const body = json !== undefined ? JSON.stringify(json) : formData

    let response: Response
    try {
      response = await fetchFn(`${baseUrl}${path}`, { method, headers, body, credentials })
    } catch (cause) {
      throw new PublicProfileApiError('NETWORK_ERROR', `Request to ${path} failed: ${String(cause)}`)
    }
    if (!response.ok) throw await toApiError(response, path)
    if (response.status === 204) return undefined as T
    const parsed = await readJson<T>(response)
    if (parsed === null) throw unexpected(response, path)
    return parsed
  }
}

async function toApiError(response: Response, path: string): Promise<PublicProfileApiError> {
  const problem = await readJson<ProblemBody>(response)
  if (!problem?.code) return unexpected(response, path)
  return new PublicProfileApiError(problem.code, `${problem.code} (${response.status}) from ${path}`)
}

function unexpected(response: Response, path: string): PublicProfileApiError {
  return new PublicProfileApiError('UNEXPECTED_RESPONSE', `Unexpected ${response.status} from ${path}`)
}

async function readJson<T>(response: Response): Promise<T | null> {
  try {
    return (await response.json()) as T
  } catch {
    // A body that is not JSON (for example, a proxy error page) is reported by the caller as UNEXPECTED_RESPONSE.
    return null
  }
}

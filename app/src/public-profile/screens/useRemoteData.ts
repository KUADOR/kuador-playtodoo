import { useCallback, useEffect, useState } from 'react'

export type RemoteData<T> = { status: 'loading' } | { status: 'error' } | { status: 'ready'; data: T }

/**
 * Loads `load()` when it changes and on `retry`. An answer that arrives after `load` changed, or after
 * unmounting, is ignored. `load` must be stable (wrap it in `useCallback`) or `null` to skip loading.
 */
export function useRemoteData<T>(load: (() => Promise<T>) | null) {
  const [state, setState] = useState<{ load: typeof load; data: RemoteData<T> }>({ load, data: { status: 'loading' } })
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    if (!load) return
    let current = true
    load().then(
      (data) => current && setState({ load, data: { status: 'ready', data } }),
      () => current && setState({ load, data: { status: 'error' } }),
    )
    return () => {
      current = false
    }
  }, [load, attempt])

  const retry = useCallback(() => {
    setState((previous) => ({ ...previous, data: { status: 'loading' } }))
    setAttempt((value) => value + 1)
  }, [])

  const data: RemoteData<T> = state.load === load ? state.data : { status: 'loading' }
  return { data, retry }
}

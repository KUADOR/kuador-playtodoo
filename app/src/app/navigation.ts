import { useEffect, useState } from 'react'

// Client-side navigation of the complex web: each screen has its own address and the browser history works.

const NAVIGATION_EVENT = 'popstate'

/** Changes the address without reloading and tells every `usePathname`. */
export function navigate(path: string): void {
  if (window.location.pathname === path) return
  window.history.pushState(null, '', path)
  window.dispatchEvent(new PopStateEvent(NAVIGATION_EVENT))
}

/** The current path, updated on `navigate` and on the back and forward buttons of the browser. */
export function usePathname(): string {
  const [pathname, setPathname] = useState(window.location.pathname)
  useEffect(() => {
    const sync = () => setPathname(window.location.pathname)
    window.addEventListener(NAVIGATION_EVENT, sync)
    return () => window.removeEventListener(NAVIGATION_EVENT, sync)
  }, [])
  return pathname
}

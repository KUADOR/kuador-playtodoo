interface ImportMetaEnv {
  /** Root URL of Playtodoo for this environment (destination of «Ir a Playtodoo»). Optional. */
  readonly VITE_PLATFORM_URL?: string
  /** MapTiler Cloud key of the map tiles (restricted by origin in MapTiler). Unset in development: OpenStreetMap. */
  readonly VITE_MAPTILER_API_KEY?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}

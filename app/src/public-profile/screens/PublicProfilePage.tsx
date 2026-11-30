import { useCallback, useEffect, useId, useState } from 'react'
import type { KeyboardEvent } from 'react'
import { Alert, Button, Dialog } from '../../shared/ui'
import a11y from '../../shared/ui/a11y.module.css'
import type { LocationsApi } from '../api/locationsApi'
import type { PublicProfile, PublicProfileApi } from '../api/publicProfileApi'
import type { TileSource } from '../map/mapTiles'
import type { MapViewFactory } from '../map/mapView'
import { ProfilePhotosTab } from '../photos/ProfilePhotosTab'
import type { PreviewUrls } from '../photos/previewUrls'
import { describeMissing, PROFILE_TEXT } from '../model/profileText'
import { ProfileDataTab } from './ProfileDataTab'
import { useRemoteData } from './useRemoteData'
import styles from './PublicProfile.module.css'

export type ProfileTab = 'data' | 'photos'

const TABS: ProfileTab[] = ['data', 'photos']

export interface PublicProfilePageProps {
  api: PublicProfileApi
  locationsApi: LocationsApi
  /** Only the owner edits; other roles allowed to read see everything read-only (D16). */
  canEdit: boolean
  tiles: TileSource
  createMapView: MapViewFactory
  /** Each tab has its own address: the caller maps it to the URL. */
  tab: ProfileTab
  onTabChange(tab: ProfileTab): void
  previewUrls?: PreviewUrls
}

/** Sección «Perfil público» of the complex web: tabs «Datos y ubicación» (W1) and «Fotos» (W2). */
export function PublicProfilePage({ api, locationsApi, canEdit, tiles, createMapView, tab, onTabChange, previewUrls }: PublicProfilePageProps) {
  const loadProfile = useCallback(() => api.getProfile(), [api])
  const { data, retry } = useRemoteData(loadProfile)
  const [latestProfile, setLatestProfile] = useState<PublicProfile | null>(null)
  const [dirty, setDirty] = useState(false)
  const [pendingTab, setPendingTab] = useState<ProfileTab | null>(null)
  const idPrefix = useId()
  const profile = latestProfile ?? (data.status === 'ready' ? data.data : null)

  useEffect(() => {
    if (!dirty) return
    const warn = (event: BeforeUnloadEvent) => event.preventDefault()
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [dirty])

  function requestTab(next: ProfileTab) {
    if (next === tab) return
    if (dirty) setPendingTab(next)
    else onTabChange(next)
  }

  function discardAndLeave() {
    if (!pendingTab) return
    setDirty(false)
    setPendingTab(null)
    onTabChange(pendingTab)
  }

  const refreshStatus = useCallback(() => {
    // The photos changed what is missing. If this refresh fails, the previous status stays on screen until
    // the next load: the photos themselves are already saved and confirmed by their own message.
    api.getProfile().then(setLatestProfile, () => undefined)
  }, [api])

  return (
    <main className={styles.page}>
      <header className={styles.header}>
        <h1>{PROFILE_TEXT.title}</h1>
        {profile && <ProfileStatus profile={profile} />}
        <ProfileTabs tab={tab} idPrefix={idPrefix} onSelect={requestTab} />
      </header>
      <section id={`${idPrefix}-panel`} role="tabpanel" aria-labelledby={`${idPrefix}-${tab}`} className={styles.panel}>
        {tab === 'photos' ? (
          <ProfilePhotosTab api={api} canEdit={canEdit} previewUrls={previewUrls} onSaved={refreshStatus} onDirtyChange={setDirty} />
        ) : profile ? (
          <ProfileDataTab
            profile={profile}
            api={api}
            locationsApi={locationsApi}
            canEdit={canEdit}
            tiles={tiles}
            createMapView={createMapView}
            onSaved={setLatestProfile}
            onDirtyChange={setDirty}
          />
        ) : data.status === 'error' ? (
          <Alert variant="error" title={PROFILE_TEXT.data.loadError} actions={<Button variant="secondary" label={PROFILE_TEXT.retry} onClick={retry} />} />
        ) : (
          <DataSkeleton />
        )}
      </section>
      {pendingTab && (
        <Dialog
          title={PROFILE_TEXT.discard.title}
          description={PROFILE_TEXT.discard.description}
          onClose={() => setPendingTab(null)}
          actions={
            <>
              <Button variant="secondary" label={PROFILE_TEXT.discard.keep} onClick={() => setPendingTab(null)} />
              <Button variant="danger" label={PROFILE_TEXT.discard.confirm} onClick={discardAndLeave} />
            </>
          }
        />
      )}
    </main>
  )
}

/** Whether the complex appears in the search and, if not, what is missing (D13). */
function ProfileStatus({ profile }: { profile: PublicProfile }) {
  if (profile.visibleInSearch) return <Alert variant="success" title={PROFILE_TEXT.status.visible} />
  return (
    <Alert variant="warning" title={PROFILE_TEXT.status.notVisible}>
      {profile.missing.length > 0 && `${PROFILE_TEXT.status.missingPrefix}${describeMissing(profile.missing)}`}
    </Alert>
  )
}

interface ProfileTabsProps {
  tab: ProfileTab
  idPrefix: string
  onSelect(tab: ProfileTab): void
}

/** Pestañas (DESIGN.md v3): arrows move between tabs, `role="tablist"`. */
function ProfileTabs({ tab, idPrefix, onSelect }: ProfileTabsProps) {
  function onKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    const step = event.key === 'ArrowRight' ? 1 : event.key === 'ArrowLeft' ? -1 : 0
    if (step === 0) return
    event.preventDefault()
    const next = TABS[(TABS.indexOf(tab) + step + TABS.length) % TABS.length]
    onSelect(next)
    document.getElementById(`${idPrefix}-${next}`)?.focus()
  }

  return (
    <div role="tablist" aria-label={PROFILE_TEXT.title} className={styles.tabs} onKeyDown={onKeyDown}>
      {TABS.map((item) => (
        <button
          key={item}
          id={`${idPrefix}-${item}`}
          type="button"
          role="tab"
          aria-selected={item === tab}
          aria-controls={`${idPrefix}-panel`}
          tabIndex={item === tab ? 0 : -1}
          className={`${styles.tab} ${a11y.focusRing}`}
          onClick={() => onSelect(item)}
        >
          {PROFILE_TEXT.tabs[item]}
        </button>
      ))}
    </div>
  )
}

function DataSkeleton() {
  return (
    <div className={styles.skeleton} aria-busy="true">
      <span className={a11y.visuallyHidden}>{PROFILE_TEXT.loadingProfile}</span>
      <span className={styles.skeletonBlock} />
      <span className={styles.skeletonBlock} />
      <span className={styles.skeletonBlock} />
      <span className={`${styles.skeletonBlock} ${styles.skeletonMap}`} />
    </div>
  )
}

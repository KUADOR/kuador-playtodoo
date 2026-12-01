import { lazy, Suspense, useEffect, useMemo, useState } from 'react'
import type { BearerAuth } from '../public-profile/api/httpClient'
import { Alert } from '../shared/ui'
import type { StaffAuthApi } from '../staff-session/api/staffAuthApi'
import { canEditPublicProfile, canReadPublicProfile } from '../staff-session/model/staffSession'
import type { StaffSession } from '../staff-session/model/staffSession'
import type { StaffSessionStore } from '../staff-session/model/staffSessionStore'
import { STAFF_SESSION_TEXT } from '../staff-session/model/staffSessionText'
import { SignInPage } from '../staff-session/screens/SignInPage'
import { useActiveTenant } from '../tenant/screens/activeTenant'
import { ComplexNavigation } from './ComplexNavigation'
import { HomePage } from './HomePage'
import { navigate, usePathname } from './navigation'
import { HOME_PATH, resolveRoute } from './routes'
import styles from './HomePage.module.css'

const PublicProfileRoute = lazy(() => import('../public-profile/PublicProfileRoute'))

export interface ComplexAppProps {
  authApi: StaffAuthApi
  sessionStore: StaffSessionStore
}

/**
 * The web of an active complex: its start page and the sections of its staff. A section that needs a session asks
 * to sign in on its own address and stays there afterwards; when the api rejects the token, the session ends and
 * the sign in says why.
 */
export function ComplexApp({ authApi, sessionStore }: ComplexAppProps) {
  const { displayName } = useActiveTenant()
  const pathname = usePathname()
  const [session, setSession] = useState<StaffSession | null>(() => sessionStore.read())
  const [signInNotice, setSignInNotice] = useState<string | undefined>()
  const route = resolveRoute(pathname, false)

  const auth = useMemo<BearerAuth>(
    () => ({
      accessToken: () => sessionStore.read()?.accessToken ?? null,
      onUnauthenticated: () => {
        sessionStore.clear()
        setSession(null)
        setSignInNotice(STAFF_SESSION_TEXT.sessionExpired)
      },
    }),
    [sessionStore],
  )

  useEffect(() => {
    if (route === 'sign-in' && session) navigate(HOME_PATH)
  }, [route, session])

  function signIn(signedIn: StaffSession) {
    sessionStore.save(signedIn)
    setSignInNotice(undefined)
    setSession(signedIn)
  }

  function signOut() {
    sessionStore.clear()
    setSession(null)
    navigate(HOME_PATH)
  }

  const needsSession = route === 'sign-in' || route === 'public-profile'
  if (needsSession && !session) {
    return <SignInPage api={authApi} complexName={displayName} notice={signInNotice} onSignedIn={signIn} />
  }

  return (
    <>
      <ComplexNavigation session={session} pathname={pathname} navigate={navigate} onSignOut={signOut} />
      {route === 'public-profile' && session ? (
        canReadPublicProfile(session.role) ? (
          <Suspense fallback={null}>
            <PublicProfileRoute
              auth={auth}
              canEdit={canEditPublicProfile(session.role)}
              pathname={pathname}
              navigate={navigate}
            />
          </Suspense>
        ) : (
          <main className={styles.page}>
            <Alert variant="info" title={STAFF_SESSION_TEXT.noAccessTitle}>
              {STAFF_SESSION_TEXT.noAccessText}
            </Alert>
          </main>
        )
      ) : (
        <HomePage />
      )}
    </>
  )
}

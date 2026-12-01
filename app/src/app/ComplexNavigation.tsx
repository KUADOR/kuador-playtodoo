import type { MouseEvent } from 'react'
import { Button, ButtonLink } from '../shared/ui'
import { canReadPublicProfile } from '../staff-session/model/staffSession'
import type { StaffSession } from '../staff-session/model/staffSession'
import { STAFF_SESSION_TEXT } from '../staff-session/model/staffSessionText'
import { HOME_PATH, PUBLIC_PROFILE_PATH, SIGN_IN_PATH } from './routes'
import styles from './ComplexNavigation.module.css'

export interface ComplexNavigationProps {
  session: StaffSession | null
  pathname: string
  navigate(path: string): void
  onSignOut(): void
}

/**
 * Navigation of the complex web until its side navigation arrives with its epic: the start page, the sections the
 * role of the session may read, and the sign in or sign out. A section the role may not read is not offered (D16).
 */
export function ComplexNavigation({ session, pathname, navigate, onSignOut }: ComplexNavigationProps) {
  const linkTo = (label: string, path: string, current = false) => (
    <ButtonLink
      label={label}
      href={path}
      variant="text"
      aria-current={current ? 'page' : undefined}
      onClick={(event: MouseEvent<HTMLAnchorElement>) => {
        event.preventDefault()
        navigate(path)
      }}
    />
  )

  return (
    <nav aria-label={STAFF_SESSION_TEXT.navigationLabel} className={styles.bar}>
      <ul className={styles.list}>
        <li>{linkTo(STAFF_SESSION_TEXT.home, HOME_PATH, pathname === HOME_PATH)}</li>
        {session && canReadPublicProfile(session.role) && (
          <li>{linkTo(STAFF_SESSION_TEXT.publicProfile, PUBLIC_PROFILE_PATH, pathname.startsWith(PUBLIC_PROFILE_PATH))}</li>
        )}
        <li className={styles.end}>
          {session ? (
            <Button variant="text" label={STAFF_SESSION_TEXT.signOut} onClick={onSignOut} />
          ) : (
            linkTo(STAFF_SESSION_TEXT.signInTitle, SIGN_IN_PATH)
          )}
        </li>
      </ul>
    </nav>
  )
}

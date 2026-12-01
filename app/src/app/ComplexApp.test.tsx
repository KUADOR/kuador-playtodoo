import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { PublicProfileRouteProps } from '../public-profile/PublicProfileRoute'
import type { StaffAuthApi } from '../staff-session/api/staffAuthApi'
import type { StaffRole, StaffSession } from '../staff-session/model/staffSession'
import { createStaffSessionStore } from '../staff-session/model/staffSessionStore'
import type { StaffSessionStore } from '../staff-session/model/staffSessionStore'
import { STAFF_SESSION_TEXT } from '../staff-session/model/staffSessionText'
import { ActiveTenantContext } from '../tenant/screens/activeTenant'
import { ComplexApp } from './ComplexApp'
import { HOME_PATH, PUBLIC_PROFILE_PATH, SIGN_IN_PATH } from './routes'

// The real section talks to the api and draws a Leaflet map; here it only shows what it receives.
const profileRoute = vi.hoisted(() => ({ props: null as PublicProfileRouteProps | null }))
vi.mock('../public-profile/PublicProfileRoute', () => ({
  default: (props: PublicProfileRouteProps) => {
    profileRoute.props = props
    return <p>{props.canEdit ? 'Perfil editable' : 'Perfil de solo lectura'}</p>
  },
}))

const sessionOf = (role: StaffRole): StaffSession => ({ accessToken: `token-${role}`, role, expiresAt: Number.MAX_SAFE_INTEGER })

function renderApp({ path, session, signIn = vi.fn() }: { path: string; session?: StaffSession; signIn?: StaffAuthApi['signIn'] }) {
  window.history.replaceState(null, '', path)
  const store: StaffSessionStore = createStaffSessionStore(window.sessionStorage)
  if (session) store.save(session)
  render(
    <ActiveTenantContext.Provider value={{ displayName: 'Canchas El Sol' }}>
      <ComplexApp authApi={{ signIn }} sessionStore={store} />
    </ActiveTenantContext.Provider>,
  )
  return store
}

const navigation = () => screen.getByRole('navigation', { name: STAFF_SESSION_TEXT.navigationLabel })

describe('ComplexApp', () => {
  beforeEach(() => {
    profileRoute.props = null
  })

  afterEach(() => {
    window.sessionStorage.clear()
    window.history.replaceState(null, '', HOME_PATH)
  })

  it('shows the start page and the sign in link without a session', () => {
    renderApp({ path: HOME_PATH })

    expect(screen.getByRole('heading', { name: 'Canchas El Sol' })).toBeInTheDocument()
    expect(navigation()).toHaveTextContent(STAFF_SESSION_TEXT.signInTitle)
    expect(navigation()).not.toHaveTextContent(STAFF_SESSION_TEXT.publicProfile)
  })

  it('asks to sign in on the address of the public profile and stays there afterwards', async () => {
    const owner = sessionOf('OWNER')
    renderApp({ path: PUBLIC_PROFILE_PATH, signIn: () => Promise.resolve(owner) })
    const user = userEvent.setup()

    await user.type(screen.getByLabelText(STAFF_SESSION_TEXT.email), 'owner@example.test')
    await user.type(screen.getByLabelText(STAFF_SESSION_TEXT.password), 'secret')
    await user.click(screen.getByRole('button', { name: STAFF_SESSION_TEXT.submit }))

    expect(await screen.findByText('Perfil editable')).toBeInTheDocument()
    expect(window.location.pathname).toBe(PUBLIC_PROFILE_PATH)
    expect(profileRoute.props?.auth.accessToken()).toBe(owner.accessToken)
  })

  it('goes back to the start page after signing in on the sign in address', async () => {
    renderApp({ path: SIGN_IN_PATH, signIn: () => Promise.resolve(sessionOf('OWNER')) })
    const user = userEvent.setup()

    await user.type(screen.getByLabelText(STAFF_SESSION_TEXT.email), 'owner@example.test')
    await user.type(screen.getByLabelText(STAFF_SESSION_TEXT.password), 'secret')
    await user.click(screen.getByRole('button', { name: STAFF_SESSION_TEXT.submit }))

    expect(await screen.findByRole('heading', { name: 'Canchas El Sol' })).toBeInTheDocument()
    expect(window.location.pathname).toBe(HOME_PATH)
  })

  it('lets the admin read the public profile without editing it (D16)', async () => {
    renderApp({ path: PUBLIC_PROFILE_PATH, session: sessionOf('ADMIN') })

    expect(await screen.findByText('Perfil de solo lectura')).toBeInTheDocument()
    expect(navigation()).toHaveTextContent(STAFF_SESSION_TEXT.publicProfile)
  })

  it('does not offer the public profile to the rest of the staff (D16)', () => {
    renderApp({ path: PUBLIC_PROFILE_PATH, session: sessionOf('STAFF') })

    expect(screen.getByRole('status')).toHaveTextContent(STAFF_SESSION_TEXT.noAccessTitle)
    expect(navigation()).not.toHaveTextContent(STAFF_SESSION_TEXT.publicProfile)
    expect(profileRoute.props).toBeNull()
  })

  it('ends the session and asks to sign in again when the api rejects the token', async () => {
    const store = renderApp({ path: PUBLIC_PROFILE_PATH, session: sessionOf('OWNER') })
    await screen.findByText('Perfil editable')

    act(() => profileRoute.props?.auth.onUnauthenticated())

    expect(screen.getByRole('status')).toHaveTextContent(STAFF_SESSION_TEXT.sessionExpired)
    expect(store.read()).toBeNull()
  })

  it('signs out from the navigation and forgets the session', async () => {
    const store = renderApp({ path: PUBLIC_PROFILE_PATH, session: sessionOf('OWNER') })
    await screen.findByText('Perfil editable')

    await userEvent.setup().click(screen.getByRole('button', { name: STAFF_SESSION_TEXT.signOut }))

    expect(window.location.pathname).toBe(HOME_PATH)
    expect(store.read()).toBeNull()
    expect(navigation()).toHaveTextContent(STAFF_SESSION_TEXT.signInTitle)
  })

  it('follows the navigation links without reloading the page', async () => {
    renderApp({ path: HOME_PATH, session: sessionOf('OWNER') })

    await userEvent.setup().click(screen.getByRole('link', { name: STAFF_SESSION_TEXT.publicProfile }))

    expect(await screen.findByText('Perfil editable')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: STAFF_SESSION_TEXT.publicProfile })).toHaveAttribute('aria-current', 'page')
  })
})

import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { expectNoA11yViolations } from '../../test/axe'
import { StaffSignInError } from '../api/staffAuthApi'
import type { StaffAuthApi } from '../api/staffAuthApi'
import type { StaffSession } from '../model/staffSession'
import { SIGN_IN_ERROR_TEXT, STAFF_SESSION_TEXT } from '../model/staffSessionText'
import { SignInPage } from './SignInPage'

const SESSION: StaffSession = { accessToken: 'token', role: 'OWNER', expiresAt: Number.MAX_SAFE_INTEGER }

function renderPage(signIn: StaffAuthApi['signIn'], notice?: string) {
  const onSignedIn = vi.fn()
  const view = render(<SignInPage api={{ signIn }} complexName="Canchas El Sol" notice={notice} onSignedIn={onSignedIn} />)
  return { ...view, onSignedIn }
}

async function fillAndSubmit(email: string, password: string) {
  const user = userEvent.setup()
  if (email) await user.type(screen.getByLabelText(STAFF_SESSION_TEXT.email), email)
  if (password) await user.type(screen.getByLabelText(STAFF_SESSION_TEXT.password), password)
  await user.click(screen.getByRole('button', { name: STAFF_SESSION_TEXT.submit }))
}

describe('SignInPage', () => {
  it('names the complex and has no accessibility violations', async () => {
    const { container } = renderPage(vi.fn())

    expect(screen.getByRole('heading', { name: STAFF_SESSION_TEXT.signInTitle })).toBeInTheDocument()
    expect(screen.getByText(STAFF_SESSION_TEXT.signInIntro('Canchas El Sol'))).toBeInTheDocument()
    await expectNoA11yViolations(container)
  })

  it('asks for the missing fields without calling the api, and focuses the first one', async () => {
    const signIn = vi.fn<StaffAuthApi['signIn']>()
    renderPage(signIn)

    await fillAndSubmit('', '')

    expect(screen.getByText(STAFF_SESSION_TEXT.emailMissing)).toBeInTheDocument()
    expect(screen.getByText(STAFF_SESSION_TEXT.passwordMissing)).toBeInTheDocument()
    expect(screen.getByLabelText(STAFF_SESSION_TEXT.email)).toHaveFocus()
    expect(signIn).not.toHaveBeenCalled()
  })

  it('opens the session with the trimmed email', async () => {
    const signIn = vi.fn<StaffAuthApi['signIn']>(() => Promise.resolve(SESSION))
    const { onSignedIn } = renderPage(signIn)

    await fillAndSubmit(' owner@example.test ', 'secret')

    expect(signIn).toHaveBeenCalledWith('owner@example.test', 'secret')
    expect(onSignedIn).toHaveBeenCalledWith(SESSION)
  })

  it('says the credentials are wrong without telling which one, and lets the person try again', async () => {
    const signIn = vi.fn<StaffAuthApi['signIn']>(() => Promise.reject(new StaffSignInError('INVALID_CREDENTIALS', 'test')))
    const { onSignedIn } = renderPage(signIn)

    await fillAndSubmit('owner@example.test', 'wrong')

    expect(await screen.findByRole('alert')).toHaveTextContent(SIGN_IN_ERROR_TEXT.INVALID_CREDENTIALS)
    expect(screen.getByRole('button', { name: STAFF_SESSION_TEXT.submit })).not.toHaveAttribute('aria-disabled', 'true')
    expect(onSignedIn).not.toHaveBeenCalled()
  })

  it('shows why the session ended', () => {
    renderPage(vi.fn(), STAFF_SESSION_TEXT.sessionExpired)

    expect(screen.getByRole('status')).toHaveTextContent(STAFF_SESSION_TEXT.sessionExpired)
  })
})

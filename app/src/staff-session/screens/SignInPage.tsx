import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Alert, Button, Card, Field } from '../../shared/ui'
import { StaffSignInError } from '../api/staffAuthApi'
import type { StaffAuthApi } from '../api/staffAuthApi'
import type { StaffSession } from '../model/staffSession'
import { SIGN_IN_ERROR_TEXT, STAFF_SESSION_TEXT } from '../model/staffSessionText'
import styles from './SignInPage.module.css'

export interface SignInPageProps {
  api: StaffAuthApi
  complexName: string
  /** Why the staff member is asked to sign in again, if it is not the first time. */
  notice?: string
  onSignedIn(session: StaffSession): void
}

interface FieldErrors {
  email?: string
  password?: string
}

/** Sign in of the staff of the complex (`POST /auth/staff/login`), with the account of this complex only. */
export function SignInPage({ api, complexName, notice, onSignedIn }: SignInPageProps) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [failure, setFailure] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const formRef = useRef<HTMLFormElement>(null)

  // After a failed validation the focus goes to the first field with an error, once it is rendered as invalid.
  useEffect(() => {
    formRef.current?.querySelector<HTMLInputElement>('[aria-invalid="true"]')?.focus()
  }, [fieldErrors])

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (submitting) return
    const errors = validate(email, password)
    setFieldErrors(errors)
    setFailure(null)
    if (errors.email || errors.password) return
    setSubmitting(true)
    try {
      onSignedIn(await api.signIn(email.trim(), password))
    } catch (error) {
      setSubmitting(false)
      setFailure(error instanceof StaffSignInError ? SIGN_IN_ERROR_TEXT[error.code] : SIGN_IN_ERROR_TEXT.UNEXPECTED_RESPONSE)
    }
  }

  return (
    <main className={styles.page}>
      <Card variant="complex">
        <form ref={formRef} className={styles.form} onSubmit={submit} noValidate>
          <h1 className={styles.title}>{STAFF_SESSION_TEXT.signInTitle}</h1>
          <p className={styles.intro}>{STAFF_SESSION_TEXT.signInIntro(complexName)}</p>
          {notice && <Alert variant="info" title={notice} />}
          {failure && <Alert variant="error" title={STAFF_SESSION_TEXT.signInFailedTitle}>{failure}</Alert>}
          <Field
            kind="text"
            type="email"
            label={STAFF_SESSION_TEXT.email}
            autoComplete="username"
            value={email}
            error={fieldErrors.email}
            disabled={submitting}
            onChange={(event) => setEmail(event.target.value)}
          />
          <Field
            kind="text"
            type="password"
            label={STAFF_SESSION_TEXT.password}
            autoComplete="current-password"
            value={password}
            error={fieldErrors.password}
            disabled={submitting}
            onChange={(event) => setPassword(event.target.value)}
          />
          <Button type="submit" label={STAFF_SESSION_TEXT.submit} loading={submitting} loadingLabel={STAFF_SESSION_TEXT.submitting} />
        </form>
      </Card>
    </main>
  )
}

function validate(email: string, password: string): FieldErrors {
  return {
    email: email.trim() ? undefined : STAFF_SESSION_TEXT.emailMissing,
    password: password ? undefined : STAFF_SESSION_TEXT.passwordMissing,
  }
}

import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { ApiError, api, problemMessage, type User } from '../lib/api'
import { MIN_PASSWORD_LENGTH, passwordProblems, type PasswordChange } from '../lib/password'
import { Field } from './Field'
import { PasswordInput } from './PasswordInput'

const blank: PasswordChange = { currentPassword: '', newPassword: '', confirmation: '' }

export function ChangePassword({ user }: { user: User }) {
  return (
    <section className="card">
      <h2 className="text-section font-bold">Password</h2>
      {user.passwordLocked ? (
        <p className="mt-1 text-muted">The password for this test account can't be changed.</p>
      ) : !user.hasPassword ? (
        <FirstPassword email={user.email} />
      ) : (
        <PasswordForm email={user.email} />
      )}
    </section>
  )
}

/** For someone who only uses Google. The link in the email proves that it's them. */
function FirstPassword({ email }: { email: string }) {
  const request = useMutation({ mutationFn: () => api.requestPasswordReset(email) })
  return (
    <>
      <p className="mt-1 text-muted wrap-anywhere">
        You log in with Google. To use a password as well, we'll send a link to {email} to choose one.
      </p>
      <button
        type="button"
        className="btn btn-primary mt-4"
        disabled={request.isPending}
        onClick={() => request.mutate()}
      >
        Email Me a Link
      </button>
      <p role="status" className="mt-3 text-sm font-semibold text-primary-hover empty:hidden">
        {request.isSuccess && 'Sent. The link expires in 30 minutes.'}
      </p>
      {request.isError && (
        <p role="alert" className="mt-3 text-sm text-danger">
          {problemMessage(request.error, "The link wasn't sent. Try again.")}
        </p>
      )}
    </>
  )
}

function PasswordForm({ email }: { email: string }) {
  const [values, setValues] = useState(blank)
  const [errors, setErrors] = useState<Partial<PasswordChange>>({})
  const change = useMutation({
    mutationFn: () => api.changePassword(values.currentPassword, values.newPassword),
    onSuccess: () => setValues(blank),
    onError: (error) => setErrors(error instanceof ApiError ? error.fields : {}),
  })

  function submit(event: FormEvent) {
    event.preventDefault()
    const problems = passwordProblems(values)
    setErrors(problems)
    change.reset()
    if (Object.keys(problems).length === 0) change.mutate()
  }

  const passwordField = (name: keyof PasswordChange, label: string, autoComplete: string) => (
    <Field label={label} error={errors[name]}>
      {(control) => (
        <PasswordInput
          {...control}
          autoComplete={autoComplete}
          value={values[name]}
          onChange={(e) => {
            setValues((current) => ({ ...current, [name]: e.target.value }))
            setErrors(({ [name]: _, ...rest }) => rest)
          }}
        />
      )}
    </Field>
  )

  return (
    <form noValidate onSubmit={submit} className="mt-4 max-w-sm space-y-4">
      {/* Tells password managers which account this is for. */}
      <input type="text" autoComplete="username" value={email} readOnly hidden />
      {passwordField('currentPassword', 'Current password', 'current-password')}
      {passwordField('newPassword', `New password (${MIN_PASSWORD_LENGTH} characters or more)`, 'new-password')}
      {passwordField('confirmation', 'Confirm new password', 'new-password')}
      <p role="status" className="text-sm font-semibold text-primary-hover empty:hidden">
        {change.isSuccess && 'Password changed. Any other devices have been signed out.'}
      </p>
      {change.isError && Object.keys(errors).length === 0 && (
        <p role="alert" className="text-sm text-danger">
          {problemMessage(change.error, "Your password wasn't changed. Try again.")}
        </p>
      )}
      <button type="submit" className="btn btn-primary" disabled={change.isPending}>
        Change Password
      </button>
    </form>
  )
}

import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { ApiError, api, type User } from '../lib/api'
import { MIN_PASSWORD_LENGTH, passwordProblems, type PasswordChange } from '../lib/password'
import { Field } from './Field'

const blank: PasswordChange = { currentPassword: '', newPassword: '', confirmation: '' }

export function ChangePassword({ user }: { user: User }) {
  return (
    <section className="card">
      <h2 className="text-section font-bold">Password</h2>
      {user.passwordLocked ? (
        <p className="mt-1 text-muted">The password for this test account can't be changed.</p>
      ) : (
        <PasswordForm email={user.email} />
      )}
    </section>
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
        <input
          {...control}
          type="password"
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
          Your password wasn't changed. Try again.
        </p>
      )}
      <button type="submit" className="btn btn-primary" disabled={change.isPending}>
        Change Password
      </button>
    </form>
  )
}

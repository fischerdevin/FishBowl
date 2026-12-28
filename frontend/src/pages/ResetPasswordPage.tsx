import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { AuthFrame } from '../components/AuthFrame'
import { Field } from '../components/Field'
import { PasswordInput } from '../components/PasswordInput'
import { ApiError, api, problemMessage } from '../lib/api'
import { linkProblem, linkToken } from '../lib/emailLinks'
import { MIN_PASSWORD_LENGTH, newPasswordProblems, type NewPassword } from '../lib/password'

/** Opened from the email. Only saving a new password uses up the link. */
export function ResetPasswordPage() {
  const token = linkToken(useLocation().hash)
  const [values, setValues] = useState<NewPassword>({ newPassword: '', confirmation: '' })
  const [errors, setErrors] = useState<Partial<NewPassword>>({})
  const reset = useMutation({
    mutationFn: () => api.resetPassword(token ?? '', values.newPassword),
    // Loads the login page afresh, since every session of the account has ended, perhaps including this one.
    onSuccess: () => window.location.replace('/login?reset=done'),
    onError: (error) => setErrors(error instanceof ApiError ? error.fields : {}),
  })

  function submit(event: FormEvent) {
    event.preventDefault()
    const problems = newPasswordProblems(values)
    setErrors(problems)
    reset.reset()
    if (Object.keys(problems).length === 0) reset.mutate()
  }

  const passwordField = (name: keyof NewPassword, label: string) => (
    <Field label={label} error={errors[name]}>
      {(control) => (
        <PasswordInput
          {...control}
          autoComplete="new-password"
          value={values[name]}
          onChange={(e) => {
            setValues((current) => ({ ...current, [name]: e.target.value }))
            setErrors(({ [name]: _, ...rest }) => rest)
          }}
        />
      )}
    </Field>
  )

  const problem = token ? linkProblem(reset.error) : linkProblem(new ApiError(410, {}, 'invalid'))
  return (
    <AuthFrame>
      {problem ? (
        <section role="alert" className="card mt-8">
          <h2 className="text-section font-bold">This link doesn't work</h2>
          <p className="mt-2 text-muted">{problem} Your password hasn't been changed by it.</p>
          <Link to="/forgot-password" className="btn btn-primary mt-4 w-full">
            Get a New Link
          </Link>
        </section>
      ) : (
        <form noValidate onSubmit={submit} className="card mt-8 space-y-4">
          <div>
            <h2 className="text-section font-bold">Choose a new password</h2>
            <p className="mt-1 text-muted">Saving it signs you out on every device.</p>
          </div>
          {passwordField('newPassword', `New password (${MIN_PASSWORD_LENGTH} characters or more)`)}
          {passwordField('confirmation', 'Confirm new password')}
          {reset.isError && Object.keys(errors).length === 0 && (
            <p role="alert" className="text-sm text-danger">
              {problemMessage(reset.error, "Your password wasn't changed. Try again.")}
            </p>
          )}
          <button type="submit" className="btn btn-primary w-full" disabled={reset.isPending || reset.isSuccess}>
            Save Password
          </button>
        </form>
      )}
    </AuthFrame>
  )
}

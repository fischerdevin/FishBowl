import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { AuthFrame } from '../components/AuthFrame'
import { Field } from '../components/Field'
import { ApiError, api, problemMessage } from '../lib/api'

export function ForgotPasswordPage() {
  const location = useLocation()
  const [email, setEmail] = useState<string>(location.state?.email ?? '')
  const request = useMutation({ mutationFn: () => api.requestPasswordReset(email) })
  const fields = request.error instanceof ApiError ? request.error.fields : {}

  function submit(event: FormEvent) {
    event.preventDefault()
    request.mutate()
  }

  return (
    <AuthFrame>
      {request.isSuccess ? (
        <section role="status" className="card mt-8">
          <h2 className="text-section font-bold">Check your email</h2>
          {/* The same for every address, so that it doesn't reveal who has an account. */}
          <p className="mt-2 text-muted wrap-anywhere">
            If <strong className="text-ink">{email}</strong> has an account whose password can be reset, we've sent it a
            link. The link works once and expires in 30 minutes.
          </p>
          <button type="button" className="btn btn-quiet mt-4 -ml-4" onClick={() => request.reset()}>
            Try Another Address
          </button>
        </section>
      ) : (
        <form onSubmit={submit} className="card mt-8 space-y-4">
          <div>
            <h2 className="text-section font-bold">Reset your password</h2>
            <p className="mt-1 text-muted">Enter your email and we'll send you a link to choose a new one.</p>
          </div>
          <Field label="Email" error={fields.email}>
            {(control) => (
              <input
                {...control}
                type="email"
                autoComplete="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            )}
          </Field>
          {request.isError && !fields.email && (
            <p role="alert" className="text-sm text-danger">
              {problemMessage(request.error, "Couldn't reach the server. Try again in a moment.")}
            </p>
          )}
          <button type="submit" className="btn btn-primary w-full" disabled={request.isPending}>
            Email Me a Link
          </button>
        </form>
      )}
      <p className="mt-5 text-center">
        <Link state={location.state} to="/login" className="font-semibold text-primary-hover underline">
          Back to log in
        </Link>
      </p>
    </AuthFrame>
  )
}

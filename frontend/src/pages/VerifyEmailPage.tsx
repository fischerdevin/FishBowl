import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Link, Navigate, useLocation } from 'react-router'
import { AuthFrame } from '../components/AuthFrame'
import { EmailAddress } from '../components/EmailAddress'
import { api, problemMessage, type User } from '../lib/api'
import { linkProblem, linkToken } from '../lib/emailLinks'
import { returnTo } from '../lib/returnTo'

/** Opened from the email, signed in or not. Also shown after signing up, to say that the email is on its way. */
export function VerifyEmailPage({ user }: { user: User | null }) {
  const location = useLocation()
  const token = linkToken(location.hash)
  if (token) return <ConfirmAddress key={token} token={token} user={user} />
  if (!user) return <Navigate to="/" replace />
  if (user.passwordLocked || (user.emailVerified && !user.pendingEmail)) return <Navigate to={returnTo(location)} replace />
  return (
    <AuthFrame>
      <div className="mt-8">
        <EmailAddress user={user} justSignedUp={!user.emailVerified} />
      </div>
      <Link to={returnTo(location)} replace className="btn btn-quiet mt-4 w-full">
        Continue to Fishbowl
      </Link>
    </AuthFrame>
  )
}

function ConfirmAddress({ token, user }: { token: string; user: User | null }) {
  const queryClient = useQueryClient()
  // Waits for a click, because some mail programs open links to preview them.
  const confirm = useMutation({
    mutationFn: () => api.confirmEmail(token),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['me'] }),
  })
  const problem = linkProblem(confirm.error)
  const done = 'btn btn-primary mt-4 w-full'

  if (confirm.isSuccess) {
    return (
      <AuthFrame>
        <section role="status" className="card mt-8">
          <h2 className="text-section font-bold">Email confirmed</h2>
          <p className="mt-2 text-muted">Thanks. You can use this address to log in and to reset your password.</p>
          <Link to={user ? '/' : '/login'} replace className={done}>
            {user ? 'Continue to Fishbowl' : 'Log In'}
          </Link>
        </section>
      </AuthFrame>
    )
  }
  if (problem) {
    const nothingLeft = user !== null && user.emailVerified && !user.pendingEmail
    return (
      <AuthFrame>
        <section role="alert" className="card mt-8">
          <h2 className="text-section font-bold">This link doesn't work</h2>
          <p className="mt-2 text-muted">
            {problem}{' '}
            {nothingLeft
              ? 'Your address is already confirmed.'
              : user
                ? 'You can send a new one below.'
                : 'Log in to check your address in Settings and send a new link if you need one.'}
          </p>
          {!user && (
            <Link to="/login" state={{ returnTo: '/settings' }} className={done}>
              Log In
            </Link>
          )}
        </section>
        {user && !nothingLeft && (
          <div className="mt-4">
            <EmailAddress user={user} />
          </div>
        )}
        {user && (
          <Link to="/" replace className="btn btn-quiet mt-4 w-full">
            Continue to Fishbowl
          </Link>
        )}
      </AuthFrame>
    )
  }
  return (
    <AuthFrame>
      <section className="card mt-8">
        <h2 className="text-section font-bold">Confirm your email</h2>
        <p className="mt-2 text-muted">Choose the button to confirm that this address is yours.</p>
        {confirm.isError && (
          <p role="alert" className="mt-3 text-sm text-danger">
            {problemMessage(confirm.error, "Couldn't reach the server. Try again in a moment.")}
          </p>
        )}
        <button type="button" className={done} disabled={confirm.isPending} onClick={() => confirm.mutate()}>
          Confirm Email
        </button>
      </section>
    </AuthFrame>
  )
}

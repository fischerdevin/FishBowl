import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError, api, problemMessage, type User } from '../lib/api'
import { googleUrl } from '../lib/google'
import { needsConfirmation, useConfirmIdentity } from './ConfirmIdentity'
import { GoogleButton } from './GoogleButton'

/** Connects or disconnects Google. Left out when there is nothing the user could do. */
export function GoogleConnection({ user }: { user: User }) {
  const queryClient = useQueryClient()
  const options = useQuery({ queryKey: ['sign-in-options'], queryFn: api.signInOptions, staleTime: Infinity })
  const identity = useConfirmIdentity(user)
  const connect = useMutation({
    mutationFn: api.prepareGoogleConnect,
    onSuccess: () => window.location.assign(googleUrl('/settings')),
    onError: (error) => identity.ask(error, () => connect.mutate()),
  })
  const disconnect = useMutation({
    mutationFn: api.disconnectGoogle,
    onSuccess: (updated) => queryClient.setQueryData(['me'], updated),
    onError: (error) => identity.ask(error, () => disconnect.mutate()),
  })
  if (user.passwordLocked || !(options.data?.google || user.googleConnected)) return null

  const failure = connect.error ?? disconnect.error
  const error = needsConfirmation(failure) ? null : failure
  return (
    <section className="card">
      <h2 className="text-section font-bold">Google</h2>
      <p className="mt-1 text-muted">
        {!user.googleConnected
          ? 'Connect your Google account to log in without your password.'
          : user.hasPassword
            ? 'Connected. You can log in with Google or your password.'
            : "Connected. It's how you log in, so set a password before disconnecting it."}
      </p>
      {(!user.googleConnected || user.hasPassword) && (
        <div className="mt-4">
          {user.googleConnected ? (
            <button
              type="button"
              className="btn text-danger hover:bg-danger/10"
              disabled={disconnect.isPending}
              onClick={() => disconnect.mutate()}
            >
              Disconnect Google
            </button>
          ) : (
            <GoogleButton disabled={connect.isPending} onClick={() => connect.mutate()}>
              Connect Google
            </GoogleButton>
          )}
        </div>
      )}
      {error && (
        <p role="alert" className="mt-3 text-sm text-danger">
          {error instanceof ApiError && error.reason === 'only_sign_in_method'
            ? 'Set a password before disconnecting Google.'
            : problemMessage(error, "That didn't go through. Try again.")}
        </p>
      )}
      {identity.dialog}
    </section>
  )
}

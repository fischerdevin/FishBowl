import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { ApiError, api, problemMessage, type User } from '../lib/api'
import { needsConfirmation, useConfirmIdentity } from './ConfirmIdentity'
import { Field } from './Field'

/** The account's address, whether it's confirmed, and ways to send the link again or fix the address. */
export function EmailAddress({ user, justSignedUp = false }: { user: User; justSignedUp?: boolean }) {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState(false)
  const [email, setEmail] = useState('')
  const identity = useConfirmIdentity(user)
  const saved = {
    onSuccess: (updated: User) => {
      queryClient.setQueryData(['me'], updated)
      setEditing(false)
    },
    // The address can be saved even though the email to it wasn't sent.
    onError: (error: Error) => {
      if (error instanceof ApiError && error.reason === 'email_not_sent') {
        setEditing(false)
        return queryClient.invalidateQueries({ queryKey: ['me'] })
      }
    },
  }
  const resend = useMutation({ mutationFn: api.resendVerification, onMutate: () => void change.reset(), ...saved })
  const change = useMutation({
    mutationFn: api.changeEmail,
    onMutate: () => void resend.reset(),
    onSuccess: saved.onSuccess,
    onError: (error, address) => {
      identity.ask(error, () => change.mutate(address))
      return saved.onError(error)
    },
  })

  const waiting = user.pendingEmail ?? (user.emailVerified ? null : user.email)
  const busy = resend.isPending || change.isPending
  const fieldError = change.error instanceof ApiError ? change.error.fields.email : undefined
  const error = needsConfirmation(change.error) || fieldError ? null : (change.error ?? resend.error)

  function submit(event: FormEvent) {
    event.preventDefault()
    change.mutate(email)
  }

  if (user.passwordLocked) {
    return (
      <section className="card">
        <h2 className="text-section font-bold">Signed in as</h2>
        <p className="truncate text-muted">{user.email}</p>
      </section>
    )
  }
  return (
    <section className="card">
      <h2 className="text-section font-bold">{justSignedUp ? 'Check your email' : 'Email address'}</h2>
      {!justSignedUp && (
        <p className="text-muted wrap-anywhere">
          {user.email}
          {user.emailVerified && ' (confirmed)'}
        </p>
      )}
      {waiting && (
        <p className="mt-2 text-muted wrap-anywhere">
          {user.pendingEmail ? (
            <>
              Open the link we sent to <strong className="text-ink">{waiting}</strong> to switch to that address. Until
              then, you keep using the one above.
            </>
          ) : justSignedUp ? (
            <>
              Open the link we sent to <strong className="text-ink">{waiting}</strong> within 24 hours to confirm that
              it's yours. You can use Fishbowl in the meantime.
            </>
          ) : (
            "This address isn't confirmed yet. Confirm it with a link we'll email you, so that you can always get back in to your account."
          )}
        </p>
      )}
      {editing ? (
        <form noValidate onSubmit={submit} className="mt-4 max-w-sm space-y-4">
          <Field label="New email address" error={fieldError}>
            {(control) => (
              <input
                {...control}
                type="email"
                autoComplete="email"
                autoFocus
                value={email}
                onChange={(e) => {
                  setEmail(e.target.value)
                  change.reset()
                }}
              />
            )}
          </Field>
          <div className="flex flex-wrap gap-2">
            <button type="submit" className="btn btn-primary" disabled={busy}>
              Save and Send Link
            </button>
            <button type="button" className="btn btn-quiet" onClick={() => setEditing(false)}>
              Cancel
            </button>
          </div>
        </form>
      ) : (
        <div className="mt-4 flex flex-wrap gap-2">
          {waiting && (
            <button type="button" className="btn btn-primary" disabled={busy} onClick={() => resend.mutate()}>
              {justSignedUp || user.pendingEmail ? 'Send Again' : 'Send Link'}
            </button>
          )}
          <button
            type="button"
            className="btn btn-quiet"
            onClick={() => {
              setEmail(waiting ?? '')
              change.reset()
              setEditing(true)
            }}
          >
            {waiting ? 'Fix Address' : 'Change Address'}
          </button>
          {user.pendingEmail && (
            <button type="button" className="btn btn-quiet" disabled={busy} onClick={() => change.mutate(user.email)}>
              Keep Current Address
            </button>
          )}
        </div>
      )}
      <p role="status" className="mt-3 text-sm font-semibold text-primary-hover wrap-anywhere empty:hidden">
        {(resend.isSuccess || change.isSuccess) && waiting && `Sent to ${waiting}. The link works for 24 hours.`}
      </p>
      {error && (
        <p role="alert" className="mt-3 text-sm text-danger">
          {error instanceof ApiError && error.reason === 'email_not_sent'
            ? "We couldn't send the email. Try sending it again."
            : problemMessage(error, "That didn't go through. Try again.")}
        </p>
      )}
      {identity.dialog}
    </section>
  )
}

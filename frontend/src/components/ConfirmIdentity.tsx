import { useMutation } from '@tanstack/react-query'
import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react'
import { ApiError, api, problemMessage, type User } from '../lib/api'
import { googleUrl } from '../lib/google'
import { Field } from './Field'
import { PasswordInput } from './PasswordInput'
import { GoogleButton } from './GoogleButton'

/**
 * Some changes need a recent login. When the server says so, `ask` opens a dialog and tries the change again once the
 * user has confirmed that it's them.
 */
export function useConfirmIdentity(user: User): { ask: (error: unknown, retry: () => void) => void; dialog: ReactNode } {
  const [retry, setRetry] = useState<(() => void) | null>(null)
  return {
    ask: (error, next) => {
      if (needsConfirmation(error)) setRetry(() => next)
    },
    dialog: retry && (
      <ConfirmIdentityDialog
        user={user}
        onClose={() => setRetry(null)}
        onConfirmed={() => {
          setRetry(null)
          retry()
        }}
      />
    ),
  }
}

export const needsConfirmation = (error: unknown) => error instanceof ApiError && error.reason === 'confirm_identity'

function ConfirmIdentityDialog({
  user,
  onClose,
  onConfirmed,
}: {
  user: User
  onClose: () => void
  onConfirmed: () => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [password, setPassword] = useState('')
  useEffect(() => dialog.current?.showModal(), [])
  const confirm = useMutation({ mutationFn: () => api.confirmPassword(password), onSuccess: onConfirmed })
  const google = useMutation({
    mutationFn: api.prepareGoogleConfirm,
    onSuccess: () => window.location.assign(googleUrl('/settings')),
  })
  const fieldError = confirm.error instanceof ApiError ? confirm.error.fields.password : undefined
  const error = google.error ?? (fieldError ? null : confirm.error)

  function submit(event: FormEvent) {
    event.preventDefault()
    confirm.mutate()
  }

  return (
    <dialog
      ref={dialog}
      onClose={onClose}
      aria-labelledby="confirm-identity-title"
      className="m-auto w-full max-w-md rounded-2xl bg-surface p-5 text-ink backdrop:bg-black/50 sm:p-6"
    >
      <h2 id="confirm-identity-title" className="text-section font-bold">
        Confirm it's you
      </h2>
      <p className="mt-2 text-muted">
        {user.hasPassword
          ? "It's been a while since you logged in, so enter your password to make this change."
          : "It's been a while since you logged in, so choose your Google account again to make this change."}
      </p>
      <form noValidate onSubmit={submit} className="mt-4 space-y-4">
        {user.hasPassword && (
          <>
            <input type="text" autoComplete="username" value={user.email} readOnly hidden />
            <Field label="Password" error={fieldError}>
              {(control) => (
                <PasswordInput
                  {...control}
                  autoComplete="current-password"
                  autoFocus
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value)
                    confirm.reset()
                  }}
                />
              )}
            </Field>
          </>
        )}
        {error && (
          <p role="alert" className="text-sm text-danger">
            {problemMessage(error, "That didn't go through. Try again.")}
          </p>
        )}
        <div className="flex flex-wrap justify-end gap-2">
          <button type="button" className="btn btn-quiet" onClick={onClose}>
            Cancel
          </button>
          {user.hasPassword ? (
            <button type="submit" className="btn btn-primary" disabled={confirm.isPending}>
              Confirm
            </button>
          ) : (
            <GoogleButton disabled={google.isPending} onClick={() => google.mutate()} />
          )}
        </div>
      </form>
    </dialog>
  )
}

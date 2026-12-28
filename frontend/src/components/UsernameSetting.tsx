import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { ApiError, api, type User } from '../lib/api'
import { MAX_USERNAME_LENGTH } from '../lib/username'
import { Field } from './Field'

/** The name shown in the app. An account without one can add it here. */
export function UsernameSetting({ user }: { user: User }) {
  const queryClient = useQueryClient()
  const [username, setUsername] = useState(user.username ?? '')
  const save = useMutation({
    mutationFn: () => api.changeUsername(username),
    onSuccess: (updated) => {
      queryClient.setQueryData(['me'], updated)
      setUsername(updated.username ?? '')
    },
  })
  const fieldError = save.error instanceof ApiError ? save.error.fields.username : undefined

  function submit(event: FormEvent) {
    event.preventDefault()
    save.mutate()
  }

  return (
    <section className="card">
      <h2 className="text-section font-bold">Username</h2>
      <p className="mt-1 text-muted">
        {user.username
          ? 'The name shown next to your picture. You can log in with it or your email.'
          : "You haven't chosen one yet. It's shown next to your picture, and you can log in with it or your email."}
      </p>
      <form noValidate onSubmit={submit} className="mt-4 max-w-sm space-y-4">
        <Field label="Username" error={fieldError}>
          {(control) => (
            <input
              {...control}
              autoComplete="username"
              maxLength={MAX_USERNAME_LENGTH}
              value={username}
              onChange={(e) => {
                setUsername(e.target.value)
                save.reset()
              }}
            />
          )}
        </Field>
        <p role="status" className="text-sm font-semibold text-primary-hover empty:hidden">
          {save.isSuccess && 'Saved'}
        </p>
        {save.isError && !fieldError && (
          <p role="alert" className="text-sm text-danger">
            Your username wasn't saved. Try again.
          </p>
        )}
        <button type="submit" className="btn btn-primary" disabled={save.isPending}>
          Save Username
        </button>
      </form>
    </section>
  )
}

import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { AvatarPicker } from '../components/AvatarPicker'
import { Field } from '../components/Field'
import FishbowlLogo from '../components/FishbowlLogo'
import { ApiError, api } from '../lib/api'
import { MIN_PASSWORD_LENGTH } from '../lib/password'

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const registering = mode === 'register'
  const queryClient = useQueryClient()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [avatar, setAvatar] = useState<string | null>(null)

  const submit = useMutation({
    mutationFn: async () => {
      if (registering) await api.register(email, password, avatar)
      await api.login(email, password)
      return api.me()
    },
    onSuccess: (user) => queryClient.setQueryData(['me'], user),
  })

  const error = submit.error
  const fields = error instanceof ApiError ? error.fields : {}
  let message: string | null = null
  if (error instanceof ApiError && error.status === 401) message = "That email and password don't match an account."
  else if (error && Object.keys(fields).length === 0) message = "Couldn't reach the server. Try again in a moment."

  function onSubmit(event: FormEvent) {
    event.preventDefault()
    submit.mutate()
  }

  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-4 py-12">
      <div className="flex items-center gap-3">
        <FishbowlLogo iconOnly label="" className="-ml-1 block h-auto w-24 shrink-0" />
        {/* The logo has room above the bowl for the fish to jump, so the padding centers the name on the bowl. */}
        <h1 className="pt-4 text-4xl leading-none font-bold min-[22rem]:text-[2.5rem]">
          <span className="block">Fishbowl</span> <span className="block">Spending</span>
        </h1>
      </div>
      <p className="mt-4 text-muted">See clearly where your money goes.</p>
      <form onSubmit={onSubmit} className="card mt-8 space-y-4">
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
        <Field label={registering ? `Password (${MIN_PASSWORD_LENGTH} characters or more)` : 'Password'} error={fields.password}>
          {(control) => (
            <input
              {...control}
              type="password"
              autoComplete={registering ? 'new-password' : 'current-password'}
              required
              minLength={registering ? MIN_PASSWORD_LENGTH : undefined}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          )}
        </Field>
        {registering && (
          <div>
            <p id="picture-label" className="mb-2 text-sm font-semibold">
              Profile picture (optional)
            </p>
            <AvatarPicker labelledBy="picture-label" email={email} value={avatar} onChange={setAvatar} />
            {fields.avatar && <p className="mt-1.5 text-sm text-danger">{fields.avatar}</p>}
          </div>
        )}
        {message && (
          <p role="alert" className="text-sm text-danger">
            {message}
          </p>
        )}
        <button type="submit" className="btn btn-primary w-full" disabled={submit.isPending}>
          {registering ? 'Create account' : 'Log in'}
        </button>
      </form>
      <p className="mt-5 text-center text-muted">
        {registering ? 'Already have an account? ' : 'New here? '}
        <Link to={registering ? '/login' : '/register'} className="font-semibold text-primary-hover underline">
          {registering ? 'Log in' : 'Create an account'}
        </Link>
      </p>
    </main>
  )
}

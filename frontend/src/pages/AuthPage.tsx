import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { Field } from '../components/Field'
import { ApiError, api } from '../lib/api'

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const registering = mode === 'register'
  const queryClient = useQueryClient()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')

  const submit = useMutation({
    mutationFn: async () => {
      if (registering) await api.register(email, password)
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
      <img src="/fishbowl.svg" alt="" className="-ml-1 size-14" />
      <h1 className="mt-5 text-3xl font-bold">Fishbowl Spending</h1>
      <p className="mt-2 text-muted">See clearly where your money goes.</p>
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
        <Field label={registering ? 'Password (8 characters or more)' : 'Password'} error={fields.password}>
          {(control) => (
            <input
              {...control}
              type="password"
              autoComplete={registering ? 'new-password' : 'current-password'}
              required
              minLength={registering ? 8 : undefined}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          )}
        </Field>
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
        <Link to={registering ? '/login' : '/register'} className="font-semibold text-water-strong underline">
          {registering ? 'Log in' : 'Create an account'}
        </Link>
      </p>
    </main>
  )
}

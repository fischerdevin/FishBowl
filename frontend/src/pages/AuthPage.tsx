import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { AuthFrame } from '../components/AuthFrame'
import { AvatarPicker } from '../components/AvatarPicker'
import { Field } from '../components/Field'
import { PasswordInput } from '../components/PasswordInput'
import { GoogleButton } from '../components/GoogleButton'
import { ApiError, api, problemMessage } from '../lib/api'
import { googleResult, googleUrl } from '../lib/google'
import { MIN_PASSWORD_LENGTH } from '../lib/password'
import { returnTo } from '../lib/returnTo'
import { MAX_USERNAME_LENGTH, isEmail } from '../lib/username'

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const location = useLocation()
  const registering = mode === 'register'
  const queryClient = useQueryClient()
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [avatar, setAvatar] = useState<string | null>(null)
  const options = useQuery({ queryKey: ['sign-in-options'], queryFn: api.signInOptions, staleTime: Infinity })
  const destination = returnTo(location)
  const fromGoogle = googleResult(location.search)
  const resetDone = !registering && new URLSearchParams(location.search).has('reset')

  const submit = useMutation({
    mutationFn: async () => {
      if (registering) await api.register(username, email, password, avatar)
      await api.login(email, password)
      return api.me()
    },
    onSuccess: (user) => queryClient.setQueryData(['me'], user),
  })

  const error = submit.error
  const fields = error instanceof ApiError ? error.fields : {}
  let message: string | null = null
  if (error instanceof ApiError && error.status === 401) message = "That login and password don't match an account."
  else if (error && Object.keys(fields).length === 0) {
    message = problemMessage(error, "Couldn't reach the server. Try again in a moment.")
  } else if (!error && fromGoogle && !fromGoogle.ok) message = fromGoogle.message

  function onSubmit(event: FormEvent) {
    event.preventDefault()
    submit.mutate()
  }

  return (
    <AuthFrame>
      {resetDone && (
        <p role="status" className="card mt-6 font-semibold text-primary-hover">
          Your password was changed. Log in with the new one.
        </p>
      )}
      <form onSubmit={onSubmit} className="card mt-8 space-y-4">
        {registering && (
          <Field label="Username" error={fields.username}>
            {(control) => (
              <input
                {...control}
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                required
                minLength={3}
                maxLength={MAX_USERNAME_LENGTH}
                value={username}
                onChange={(e) => setUsername(e.target.value)}
              />
            )}
          </Field>
        )}
        <Field label={registering ? 'Email' : 'Username or email'} error={fields.email}>
          {(control) => (
            <input
              {...control}
              type={registering ? 'email' : 'text'}
              autoComplete={registering ? 'email' : 'username'}
              autoCapitalize="none"
              spellCheck={false}
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          )}
        </Field>
        <Field label={registering ? `Password (${MIN_PASSWORD_LENGTH} characters or more)` : 'Password'} error={fields.password}>
          {(control) => (
            <PasswordInput
              {...control}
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
            <AvatarPicker labelledBy="picture-label" name={username || email} value={avatar} onChange={setAvatar} />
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
        {!registering && (
          <p className="text-center">
            <Link
              to="/forgot-password"
              state={{ returnTo: destination, email: isEmail(email) ? email : '' }}
              className="font-semibold text-primary-hover underline"
            >
              Forgot password?
            </Link>
          </p>
        )}
        {options.data?.google && (
          <div className="space-y-4">
            <p className="flex items-center gap-3 text-sm text-muted before:h-px before:flex-1 before:bg-line after:h-px after:flex-1 after:bg-line">
              or
            </p>
            <GoogleButton href={googleUrl(destination)} className="sm:w-full" />
          </div>
        )}
      </form>
      <p className="mt-5 text-center text-muted">
        {registering ? 'Already have an account? ' : 'New here? '}
        <Link state={{ returnTo: destination }} to={registering ? '/login' : '/register'} className="font-semibold text-primary-hover underline">
          {registering ? 'Log in' : 'Create an account'}
        </Link>
      </p>
    </AuthFrame>
  )
}

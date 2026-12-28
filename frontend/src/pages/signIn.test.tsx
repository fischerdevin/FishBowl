import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import { EmailAddress } from '../components/EmailAddress'
import { GoogleConnection } from '../components/GoogleConnection'
import { testUser } from '../lib/testUser'
import { AuthPage } from './AuthPage'
import { ResetPasswordPage } from './ResetPasswordPage'
import { VerifyEmailPage } from './VerifyEmailPage'

function render(page: ReactNode, { at = '/', google = false }: { at?: string; google?: boolean } = {}) {
  const client = new QueryClient()
  client.setQueryData(['sign-in-options'], { google })
  return renderToStaticMarkup(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[at]}>{page}</MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('AuthPage', () => {
  it.each(['login', 'register'] as const)('offers Google on the %s page only when it is set up', (mode) => {
    expect(render(<AuthPage mode={mode} />)).not.toContain('Google')
    const html = render(<AuthPage mode={mode} />, { at: '/login?returnTo=%2Ftransactions%3Fmonth%3D2026-11', google: true })
    expect(html).toContain('Continue with Google')
    expect(html).toContain('href="/api/auth/oauth2/google?returnTo=%2Ftransactions%3Fmonth%3D2026-11"')
  })

  it('offers a password reset only when logging in', () => {
    expect(render(<AuthPage mode="login" />)).toContain('Forgot password?')
    expect(render(<AuthPage mode="register" />)).not.toContain('Forgot password?')
  })

  it('says what went wrong at Google, and that a reset worked', () => {
    expect(render(<AuthPage mode="login" />, { at: '/login?google=account_exists' })).toContain('role="alert"')
    expect(render(<AuthPage mode="login" />, { at: '/login?reset=done' })).toContain('Your password was changed')
  })
})

describe('links from emails', () => {
  it('shows the password form without using the link', () => {
    expect(render(<ResetPasswordPage />, { at: '/reset-password#token=abc' }).match(/type="password"/g)).toHaveLength(2)
  })

  it('offers another reset link when the token is missing', () => {
    expect(render(<ResetPasswordPage />, { at: '/reset-password' })).toContain('href="/forgot-password"')
  })

  it('waits for a click before confirming an address', () => {
    const html = render(<VerifyEmailPage user={null} />, { at: '/verify-email#token=abc' })
    expect(html).toContain('Confirm Email</button>')
    expect(html).not.toContain('Email confirmed')
  })

  it('shows a new user where the link went, with a way to resend it or fix the address', () => {
    const html = render(<VerifyEmailPage user={testUser({ emailVerified: false })} />, { at: '/verify-email' })
    for (const text of ['ana@example.com', 'Send Again', 'Fix Address', 'Continue to Fishbowl']) expect(html).toContain(text)
  })
})

describe('Settings', () => {
  it('asks only unconfirmed users to confirm, and leaves the test account alone', () => {
    expect(render(<EmailAddress user={testUser({ emailVerified: false })} />)).toContain('Send Link')
    expect(render(<EmailAddress user={testUser()} />)).not.toContain('Send')
    expect(render(<EmailAddress user={testUser({ emailVerified: false, passwordLocked: true })} />)).not.toContain('<button')
  })

  it('shows a new address as waiting until it is confirmed', () => {
    const html = render(<EmailAddress user={testUser({ pendingEmail: 'new@example.com' })} />)
    expect(html).toContain('new@example.com')
    expect(html).toContain('Keep Current Address')
  })

  it('offers to disconnect Google only when a password is left to log in with', () => {
    const connection = (change: Parameters<typeof testUser>[0], google = true) =>
      render(<GoogleConnection user={testUser(change)} />, { google })
    expect(connection({})).toContain('Connect Google')
    expect(connection({ googleConnected: true })).toContain('Disconnect Google')
    expect(connection({ googleConnected: true, hasPassword: false })).not.toContain('<button')
    expect(connection({ passwordLocked: true })).toBe('')
    expect(connection({}, false)).toBe('')
  })
})

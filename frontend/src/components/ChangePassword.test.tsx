import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderToStaticMarkup } from 'react-dom/server'
import { describe, expect, it } from 'vitest'
import { passwordProblems } from '../lib/password'
import { testUser } from '../lib/testUser'
import { ChangePassword } from './ChangePassword'

const render = (passwordLocked: boolean, hasPassword = true) =>
  renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <ChangePassword user={testUser({ passwordLocked, hasPassword })} />
    </QueryClientProvider>,
  )

describe('ChangePassword', () => {
  it('asks for the current password and the new one twice', () => {
    const html = render(false)
    expect(html.match(/type="password"/g)).toHaveLength(3)
    expect(html.match(/autoComplete="current-password"/gi)).toHaveLength(1)
    expect(html.match(/autoComplete="new-password"/gi)).toHaveLength(2)
  })

  it('explains a locked password instead of showing the form', () => {
    const html = render(true)
    expect(html).toContain('The password for this test account can&#x27;t be changed.')
    expect(html).not.toContain('<form')
  })

  it('offers someone who only uses Google a link instead of asking for a password', () => {
    const html = render(false, false)
    expect(html).toContain('Email Me a Link')
    expect(html).not.toContain('type="password"')
  })
})

describe('passwordProblems', () => {
  const valid = { currentPassword: 'old password', newPassword: 'new password', confirmation: 'new password' }

  it('accepts a valid change', () => expect(passwordProblems(valid)).toEqual({}))

  it.each([
    ['currentPassword', { currentPassword: '' }],
    ['newPassword', { newPassword: 'short', confirmation: 'short' }],
    ['newPassword', { newPassword: 'old password', confirmation: 'old password' }],
    ['confirmation', { confirmation: 'new passwort' }],
  ])('reports a problem with %s', (field, change) =>
    expect(Object.keys(passwordProblems({ ...valid, ...change }))).toEqual([field]),
  )
})

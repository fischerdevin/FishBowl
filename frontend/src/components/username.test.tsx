import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import { testUser } from '../lib/testUser'
import { AuthPage } from '../pages/AuthPage'
import { AccountMenu } from './AccountMenu'
import { UsernameSetting } from './UsernameSetting'

const render = (page: ReactNode) =>
  renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>{page}</MemoryRouter>
    </QueryClientProvider>,
  )

describe('username', () => {
  it('is asked for when creating an account, and can be used to log in', () => {
    expect(render(<AuthPage mode="register" />)).toContain('Username')
    expect(render(<AuthPage mode="login" />)).toContain('Username or email')
  })

  it('is shown next to the picture, with matching initials', () => {
    const html = render(<AccountMenu user={testUser({ username: 'Coral-Reef' })} />)
    expect(html).toContain('>Coral-Reef</span>')
    expect(html).toContain('>CR</span>')
  })

  it('falls back to the start of the email', () =>
    expect(render(<AccountMenu user={testUser({ username: null })} />)).toContain('>ana</span>'))

  it('can be changed in Settings', () =>
    expect(render(<UsernameSetting user={testUser({ username: 'Coral' })} />)).toContain('value="Coral"'))

  it('is empty in Settings for an account that has none', () => {
    const html = render(<UsernameSetting user={testUser({ username: null })} />)
    expect(html).toContain('chosen one yet')
    expect(html).toContain('value=""')
  })
})

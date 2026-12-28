import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, api, problemMessage } from './api'
import { linkProblem, linkToken } from './emailLinks'
import { googleResult, googleUrl } from './google'
import { newPasswordProblems } from './password'
import { pageToReopen, returnTo } from './returnTo'

const filters = '/transactions?month=2026-11&merchant=caf%C3%A9'

describe('returnTo', () => {
  it('keeps a bookmarked filter from the router or from the address', () => {
    expect(returnTo({ state: { returnTo: filters }, search: '' })).toBe(filters)
    expect(returnTo({ state: null, search: `?google=cancelled&${new URLSearchParams({ returnTo: filters })}` })).toBe(filters)
  })

  it.each(['https://evil.example', '//evil.example', '/\\evil.example', '/api/auth/logout', '/login', 'javascript:alert(1)'])(
    'goes to the dashboard instead of %s',
    (destination) => {
      expect(returnTo({ state: { returnTo: destination }, search: '' })).toBe('/')
      expect(returnTo({ state: null, search: `?${new URLSearchParams({ returnTo: destination })}` })).toBe('/')
    },
  )
})

describe('pageToReopen', () => {
  it.each([
    ['/transactions', '?month=2026-11&merchant=caf%C3%A9', filters],
    ['/budgets', '', '/budgets'],
    ['/settings', '', '/'],
    ['/settings/', '?google=connected', '/'],
  ])('for %s%s is %s', (pathname, search, page) => expect(pageToReopen({ pathname, search, hash: '' })).toBe(page))
})

describe('Google', () => {
  it('sends the destination along', () =>
    expect(new URL(googleUrl(filters), 'http://localhost').searchParams.get('returnTo')).toBe(filters))

  it('explains what happened', () => {
    expect(googleResult('')).toBeNull()
    expect(googleResult('?google=connected')?.ok).toBe(true)
    expect(googleResult('?google=account_exists')).toMatchObject({ ok: false, message: expect.stringContaining('Settings') })
    expect(googleResult('?google=anything-else')).toMatchObject({ ok: false, message: expect.stringContaining('Try again') })
  })
})

describe('links from emails', () => {
  it('reads the token after the #', () => {
    expect(linkToken('#token=ab-C_1')).toBe('ab-C_1')
    expect(linkToken('')).toBeNull()
  })

  it('explains expired, used and superseded links differently', () => {
    const messages = ['expired', 'used', 'superseded'].map((reason) => linkProblem(new ApiError(410, {}, reason)))
    expect(new Set(messages).size).toBe(3)
    expect(messages).not.toContain(null)
    expect(linkProblem(new ApiError(500))).toBeNull()
  })
})

describe('newPasswordProblems', () => {
  it.each([
    ['long enough', 'long enough', []],
    ['short', 'short', ['newPassword']],
    ['long enough', 'different', ['confirmation']],
  ])('checks %s and %s', (newPassword, confirmation, fields) =>
    expect(Object.keys(newPasswordProblems({ newPassword, confirmation }))).toEqual(fields),
  )
})

describe('api', () => {
  afterEach(() => vi.unstubAllGlobals())
  const respond = (status: number, body: unknown) => {
    vi.stubGlobal('document', { cookie: '' })
    vi.stubGlobal('fetch', async () => new Response(JSON.stringify(body), { status }))
  }

  it('passes on the reason for a problem', async () => {
    respond(410, { reason: 'expired' })
    await expect(api.confirmEmail('token')).rejects.toMatchObject({ status: 410, reason: 'expired', fields: {} })
  })

  it('offers only a password when the options cannot be loaded', async () => {
    respond(500, {})
    expect(await api.signInOptions()).toEqual({ google: false })
  })

  it('explains a rate limit', () => {
    expect(problemMessage(new ApiError(429), 'Other')).toContain('Too many')
    expect(problemMessage(new ApiError(500), 'Other')).toBe('Other')
  })
})

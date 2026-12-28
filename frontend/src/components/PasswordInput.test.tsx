import { renderToStaticMarkup } from 'react-dom/server'
import { describe, expect, it } from 'vitest'
import { PasswordInput } from './PasswordInput'

describe('PasswordInput', () => {
  it('starts hidden, with a button that shows it without sending the form', () => {
    const html = renderToStaticMarkup(<PasswordInput id="p" className="field" autoComplete="current-password" />)
    expect(html).toContain('type="password"')
    expect(html).toContain('autoComplete="current-password"')
    expect(html).toMatch(/<button type="button" aria-label="Show password" aria-controls="p"[^>]*>Show<\/button>/)
  })
})

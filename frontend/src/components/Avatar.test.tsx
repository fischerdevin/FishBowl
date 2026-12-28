import { renderToStaticMarkup } from 'react-dom/server'
import { describe, expect, it } from 'vitest'
import { avatarName, avatars, initials } from '../lib/avatars'
import { Avatar } from './Avatar'
import { AvatarPicker } from './AvatarPicker'

describe('avatars', () => {
  it('match the files in public/avatars', () => {
    const files = Object.keys(import.meta.glob('/public/avatars/*')).map((path) => path.split('/').pop())
    expect(files.sort()).toEqual(avatars.map((avatar) => `${avatar}.svg`).sort())
  })

  it('have readable names', () => expect(avatarName('pirate-ship')).toBe('Pirate ship'))
})

describe('initials', () => {
  it.each([
    ['ana@example.com', 'A'],
    ['ana.maria-lopez@example.com', 'AM'],
    ['Coral Reef', 'CR'],
    ['', ''],
  ])('of "%s"', (email, letters) => expect(initials(email)).toBe(letters))
})

describe('Avatar', () => {
  it('shows the picture', () =>
    expect(renderToStaticMarkup(<Avatar name="ana@example.com" avatar="betta" />)).toContain('/avatars/betta.svg'))
  it('shows initials without one', () =>
    expect(renderToStaticMarkup(<Avatar name="ana@example.com" avatar={null} />)).toContain('>A<'))
})

describe('AvatarPicker', () => {
  const checked = (value: string | null) =>
    renderToStaticMarkup(<AvatarPicker labelledBy="x" name="" value={value} onChange={() => {}} />)
      .match(/<input[^>]*>/g)!
      .filter((input) => input.includes('checked=""'))
      .map((input) => /aria-label="([^"]*)"/.exec(input)![1])

  it('starts on initials', () => expect(checked(null)).toEqual(['Initials']))
  it('marks the chosen picture', () => expect(checked('pirate-ship')).toEqual(['Pirate ship']))
})

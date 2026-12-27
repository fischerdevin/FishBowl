import { describe, expect, it } from 'vitest'
import { addMonths, formatDay, isMonth } from './dates'
import { parseAmount } from './format'

describe('parseAmount', () => {
  it.each([
    ['84.72', '84.72'],
    ['$1,284.50', '1284.50'],
    [' 12 ', '12'],
    ['.5', '.5'],
  ])('reads %s', (text, amount) => expect(parseAmount(text)).toBe(amount))

  it.each(['', '0', '0.00', '-5', '1.234', '1,2', 'abc', '1e3', '.'])('rejects "%s"', (text) =>
    expect(parseAmount(text)).toBeNull(),
  )
})

describe('dates', () => {
  it('crosses year boundaries', () => {
    expect(addMonths('2026-01', -1)).toBe('2025-12')
    expect(addMonths('2026-12', 1)).toBe('2027-01')
  })

  it('validates months from the address bar', () => {
    expect(isMonth('2026-12')).toBe(true)
    expect(isMonth('2026-13')).toBe(false)
    expect(isMonth(null)).toBe(false)
  })

  it('names recent days', () => {
    const now = new Date(2026, 0, 1, 23, 30)
    expect(formatDay('2026-01-01', now)).toBe('Today')
    expect(formatDay('2025-12-31', now)).toBe('Yesterday')
    expect(formatDay('2025-12-26', now)).toBe('Dec 26, 2025')
  })
})

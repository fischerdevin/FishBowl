import { describe, expect, it } from 'vitest'
import { budgetUse, splitAmount, weeklySplits } from './budget'
import { addMonths, formatDay, formatDayRange, isMonth } from './dates'
import { isPaymentMethod, parseAmount, paymentMethods } from './format'
import { keepForMonth, REST, sliceFilters, toggleSlice, toSlices } from './slices'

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

describe('isPaymentMethod', () => {
  it('accepts every payment method', () =>
    expect(Object.keys(paymentMethods).every((method) => isPaymentMethod(method))).toBe(true))

  it.each([null, '', 'cash', 'CHEQUE', 'toString'])('rejects %s', (value) =>
    expect(isPaymentMethod(value)).toBe(false),
  )
})

describe('budgetUse', () => {
  it.each([
    [200, 0, 'ok', 0],
    [200, 159.99, 'ok', 79],
    [0.3, 0.24, 'almost', 80],
    [100, 79.99, 'ok', 79],
    [100, 80, 'almost', 80],
    [100, 99.99, 'almost', 99.99],
    [100, 100, 'limit', 100],
    [100, 100.01, 'over', 100.01],
    [200, 199.99, 'almost', 99.995],
    [200, 200.01, 'over', 100.005],
    [5000, 4999.99, 'almost', 99.9998],
    [5000, 5000.01, 'over', 100.0002],
    [9999999999.99, 9999999999.98, 'almost', 99.9999999999],
    [0.29, 0.29, 'limit', 100],
    [100, 101, 'over', 101],
    [50, 62, 'over', 124],
  ])('with a budget of %d and %d spent', (amount, spent, status, percent) =>
    expect(budgetUse({ amount, spent })).toEqual({ status, percent }),
  )

  it('is null without a budget', () => expect(budgetUse({ amount: null, spent: 5 })).toBeNull())
})

describe('splitAmount', () => {
  it.each([
    ['Split evenly', [250, 250, 250, 250.01]],
    ['Paid weeks 1 and 3', [300, 200, 300, 200.01]],
    ['Paid weeks 2 and 4', [200, 300, 200, 300.01]],
  ])('%s puts the leftover cent of $1,000.01 in the last week', (name, parts) =>
    expect(splitAmount(1000.01, weeklySplits.find((split) => split.name === name)!.shares)).toEqual(parts),
  )

  it.each([0.01, 0.99, 1234.57, 2999.99, 9999999999.99])('adds up to exactly %d', (total) => {
    for (const { shares } of weeklySplits) {
      const sum = splitAmount(total, shares).reduce((cents, part) => cents + Math.round(part * 100), 0)
      expect(sum).toBe(Math.round(total * 100))
    }
  })
})

describe('category slices', () => {
  const spent = (id: number, name: string, total: number) => ({ category: { id, name }, total, transactionCount: 1 })
  const slices = toSlices([
    spent(1, 'Groceries', 50),
    spent(6, 'Clothing', 20),
    spent(2, 'Dining', 10),
    spent(12, 'Other', 5),
  ])

  it('combines the gray categories under a name that is not the category "Other"', () => {
    expect(slices.map(({ key, name, total }) => [key, name, total])).toEqual([
      [1, 'Groceries', 50],
      [2, 'Dining', 10],
      [REST, 'Other categories', 25],
    ])
    expect(slices[2]).toMatchObject({ categoryIds: [6, 12], includes: 'Clothing, Other' })
  })

  it('names a lone gray category', () =>
    expect(toSlices([spent(6, 'Clothing', 20)])[0]).toMatchObject({ name: 'Clothing', includes: '' }))

  it('filters by month and every category in the slice', () => {
    expect(sliceFilters('2026-12', slices[1]).toString()).toBe('month=2026-12&categoryId=2')
    expect(sliceFilters('2026-12', slices[2]).toString()).toBe('month=2026-12&categoryId=6&categoryId=12')
    expect(sliceFilters('2026-12', undefined).toString()).toBe('month=2026-12')
  })

  it('selects, switches and clears', () => {
    const dining = toggleSlice(null, { month: '2026-12', key: 2 })
    expect(dining).toEqual({ month: '2026-12', key: 2 })
    expect(toggleSlice(dining, { month: '2026-12', key: REST })).toEqual({ month: '2026-12', key: REST })
    expect(toggleSlice(dining, { month: '2026-12', key: 2 })).toBeNull()
  })

  it('drops the selection when the month changes', () => {
    const dining = { month: '2026-12', key: 2 }
    expect(keepForMonth(dining, '2026-12')).toBe(dining)
    expect(keepForMonth(dining, '2026-11')).toBeNull()
  })
})

describe('dates', () => {
  it('names the days of a week', () => expect(formatDayRange('2026-12-22', '2026-12-31')).toBe('Dec 22–31'))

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

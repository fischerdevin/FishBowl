import { expect, it } from 'vitest'
import type { SpendingInsights } from './api'
import { addMonths } from './dates'
import { comparisonLabels, describeComparison, readComparison } from './insights'

/** What the API answers for a month with this many earlier months on record. */
function insights(through: string, recordedMonths: number, months = 12): SpendingInsights {
  const month = through.slice(0, 7)
  return {
    through,
    previousThrough: `${addMonths(month, -1)}-${through.slice(8)}`,
    months,
    recordedMonths,
    currentTotal: 0,
    previousTotal: 0,
    monthlyAverage: 0,
    monthlyTotals: Array.from({ length: recordedMonths + 1 }, (_, i) => ({
      month: addMonths(month, i - recordedMonths),
      total: 0,
    })),
    categories: [],
  }
}

const LATER = '2027-06-15'

it('starts on 12 months unless the address has another choice', () => {
  expect(['1', '3', '6', '12', '4', '', null].map(readComparison)).toEqual(['1', '3', '6', '12', '12', '12', '12'])
})

it('names a finished month and a range inside one year', () => {
  const labels = comparisonLabels(insights('2026-12-31', 5), true, LATER)
  expect(labels).toMatchObject({ selected: 'December 2026', baseline: 'Average, Jul–Nov 2026', days: undefined })
  expect(labels.chartMonth('2026-11')).toBe('November 2026')
})

it('names both years when the range crosses one', () => {
  expect(comparisonLabels(insights('2026-12-31', 12), true, LATER).baseline).toBe('Average, Dec 2025–Nov 2026')
})

it('names the days counted in a month in progress', () => {
  const labels = comparisonLabels(insights('2026-12-27', 3, 3), true, '2026-12-27')
  expect(labels).toMatchObject({
    selected: 'Dec 1–27, 2026',
    baseline: 'Average, Sep–Nov 2026',
    days: 'days 1–27 of each month',
  })
  expect(labels.chartMonth('2026-11')).toBe('Nov 1–27, 2026')
})

it('handles the first and last days of a month in progress', () => {
  expect(comparisonLabels(insights('2026-12-01', 3), true, '2026-12-01')).toMatchObject({
    selected: 'Dec 1, 2026',
    days: 'day 1 of each month',
  })
  // February is complete, but only 28 days of the longer months before it are counted.
  expect(comparisonLabels(insights('2026-02-28', 3), true, '2026-02-28')).toMatchObject({
    selected: 'February 2026',
    days: 'days 1–28 of each month',
  })
})

it('allows for averaged months that are shorter', () => {
  const labels = comparisonLabels(insights('2026-04-29', 3), true, '2026-04-29')
  expect(labels.days).toBe('days 1–29 of each month, or to its end if shorter')
  expect(labels.chartMonth('2026-02')).toBe('February 2026')
  expect(labels.chartMonth('2026-03')).toBe('Mar 1–29, 2026')
})

it('names a single averaged month', () => {
  const data = insights('2026-12-31', 1)
  expect(comparisonLabels(data, true, LATER).baseline).toBe('Average, Nov 2026')
  expect(describeComparison(data, true)).toContain('only 1 of the 12 months before, so the average uses that month.')
})

it('names the previous month without calling it an average', () => {
  expect(comparisonLabels(insights('2026-12-27', 5), false, '2026-12-27')).toMatchObject({
    baseline: 'Nov 1–27, 2026',
    days: undefined,
  })
  const finished = { ...insights('2026-12-31', 5), previousThrough: '2026-11-30' }
  expect(comparisonLabels(finished, false, LATER).baseline).toBe('November 2026')
  expect(describeComparison(finished, false)).toBeUndefined()
})

it('says when history is short or missing', () => {
  expect(describeComparison(insights('2026-12-31', 5), true)).toContain('only 5 of the 12 months before, so the average uses those 5.')
  expect(describeComparison(insights('2026-12-31', 12), true)).not.toContain('records')
  const none = insights('2026-12-31', 0)
  expect(comparisonLabels(none, true, LATER).baseline).toBeUndefined()
  expect(describeComparison(none, false)).toContain('no spending recorded before December 2026')
})

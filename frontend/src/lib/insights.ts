import type { SpendingInsights } from './api'
import { formatDayRange, monthAndYear, shortMonthName } from './dates'

/** What the selected month can be compared with. The keys are used in the page's address. */
export const comparisons = [
  { key: '1', label: 'Previous month' },
  { key: '3', label: '3 months' },
  { key: '6', label: '6 months' },
  { key: '12', label: '12 months' },
] as const

export type Comparison = (typeof comparisons)[number]['key']

export const readComparison = (value: string | null): Comparison =>
  comparisons.find(({ key }) => key === value)?.key ?? '12'

const year = (month: string) => month.slice(0, 4)
const daysIn = (month: string) => new Date(Number(year(month)), Number(month.slice(5, 7)), 0).getDate()

/** The days from the 1st through this one: "November 2026" for a whole month, otherwise "Nov 1–27, 2026". */
export function period(through: string) {
  const day = Number(through.slice(8))
  if (day === daysIn(through)) return monthAndYear(through.slice(0, 7))
  const days = day === 1 ? `${shortMonthName(through)} 1` : formatDayRange(through.slice(0, 7) + '-01', through)
  return `${days}, ${year(through)}`
}

/** "Jul–Nov 2026" or "Dec 2025–Nov 2026". */
function monthRange(first: string, last: string) {
  const end = `${shortMonthName(last)} ${year(last)}`
  if (first === last) return end
  return `${shortMonthName(first)}${year(first) === year(last) ? '' : ` ${year(first)}`}–${end}`
}

/**
 * The dates being compared, in the words used by every heading, total and chart label on the page.
 * @param today the date the figures were asked for, which is also the last day counted in a month in progress
 */
export function comparisonLabels(data: SpendingInsights, averaged: boolean, today: string) {
  const selected = period(data.through)
  // The last total is the selected month's. The ones before it are the months the averages cover.
  const earlier = data.monthlyTotals.slice(0, -1).map(({ month }) => month)
  const first = earlier[0]
  const last = earlier.at(-1)
  const day = Number(data.through.slice(8))
  const partial = data.through === today && earlier.some((month) => daysIn(month) > day)

  let days: string | undefined
  if (averaged && partial) {
    days = day === 1 ? 'day 1 of each month' : `days 1–${day} of each month`
    if (earlier.some((month) => daysIn(month) < day)) days += ', or to its end if shorter'
  }
  return {
    selected,
    /** Undefined when there is nothing earlier to compare with. */
    baseline: !first || !last ? undefined : averaged ? `Average, ${monthRange(first, last)}` : period(data.previousThrough),
    /** Which days of the averaged months count, when it isn't all of them. */
    days,
    /** The part of one of the chart's months that its total covers. */
    chartMonth: (month: string) =>
      period(`${month}-${String(partial ? Math.min(day, daysIn(month)) : daysIn(month)).padStart(2, '0')}`),
  }
}

/** Explains what the headings leave out. */
export function describeComparison(data: SpendingInsights, averaged: boolean) {
  if (data.recordedMonths === 0) {
    return `You have no spending recorded before ${monthAndYear(data.through.slice(0, 7))}, so there is nothing to compare yet.`
  }
  if (!averaged) return undefined
  const missing = data.recordedMonths < data.months
    ? ` Your records cover only ${data.recordedMonths} of the ${data.months} months before, so the average uses ${
        data.recordedMonths === 1 ? 'that month' : `those ${data.recordedMonths}`}.`
    : ''
  return `The average is spending per month. Months without spending count as $0.${missing}`
}

export const spendingDifference = (amount: number, baseline: number) =>
  (Math.round(amount * 100) - Math.round(baseline * 100)) / 100

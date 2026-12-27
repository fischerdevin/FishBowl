// Dates travel as yyyy-mm-dd and months as yyyy-mm, always in the user's own time zone.

const pad = (n: number) => String(n).padStart(2, '0')

export function toIsoDate(date: Date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export const today = () => toIsoDate(new Date())
export const currentMonth = () => today().slice(0, 7)

export const isMonth = (text: string | null): text is string => /^\d{4}-(0[1-9]|1[0-2])$/.test(text ?? '')

function parse(iso: string) {
  const [year = 0, month = 1, day = 1] = iso.split('-').map(Number)
  return new Date(year, month - 1, day)
}

export function addMonths(month: string, count: number) {
  const date = parse(month)
  date.setMonth(date.getMonth() + count)
  return toIsoDate(date).slice(0, 7)
}

export const monthName = (month: string) => parse(month).toLocaleDateString('en-US', { month: 'long' })

export const shortMonthName = (month: string) => parse(month).toLocaleDateString('en-US', { month: 'short' })

export const monthAndYear = (month: string) =>
  parse(month).toLocaleDateString('en-US', { month: 'long', year: 'numeric' })

export function formatDay(iso: string, now = new Date()) {
  if (iso === toIsoDate(now)) return 'Today'
  const yesterday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 1)
  if (iso === toIsoDate(yesterday)) return 'Yesterday'
  const date = parse(iso)
  return date.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: date.getFullYear() === now.getFullYear() ? undefined : 'numeric',
  })
}

/** "Dec 8–14", for two days in the same month. */
export const formatDayRange = (first: string, last: string) =>
  `${shortMonthName(first)} ${parse(first).getDate()}–${parse(last).getDate()}`

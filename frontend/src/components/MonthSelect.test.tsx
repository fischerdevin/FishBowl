import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, expect, it, vi } from 'vitest'
import { MonthSelect } from './MonthSelect'

afterEach(() => vi.useRealTimers())

it('offers all months on Transactions and bounds the current year at the current month', () => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date(2026, 3, 15))
  const html = renderToStaticMarkup(<MonthSelect month="" allowAll onChange={() => {}} />)
  expect(html).toContain('All months')
  expect(html).toMatch(/popover="manual" role="listbox"/)
  expect(html).toMatch(/aria-label="Next year"[^>]*disabled/)
  expect(html).toMatch(/role="option"[^>]*>(April)<\/button>/)
  expect(html).toMatch(/role="option"[^>]*disabled[^>]*>May/)
})

it('can select every month in the earliest supported year', () => {
  const html = renderToStaticMarkup(<MonthSelect month="1970-12" onChange={() => {}} />)
  expect(html).toMatch(/aria-label="Previous year"[^>]*disabled/)
  expect(html.match(/role="option"/g)).toHaveLength(12)
  expect(html).toMatch(/aria-selected="true"[^>]*>December/)
})

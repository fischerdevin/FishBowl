import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter, Outlet, Route, Routes } from 'react-router'
import { expect, it } from 'vitest'
import type { SpendingInsights } from '../lib/api'
import { addMonths, today } from '../lib/dates'
import { InsightsPage } from './InsightsPage'

const MONTH = '2024-06'

/** The page's text for a finished month, with this many earlier months on record. */
function pageText(months: number, recordedMonths: number, currentTotal: number, monthlyAverage: number) {
  const data: SpendingInsights = {
    through: '2024-06-30',
    previousThrough: '2024-05-31',
    months,
    recordedMonths,
    currentTotal,
    previousTotal: monthlyAverage,
    monthlyAverage,
    monthlyTotals: Array.from({ length: recordedMonths + 1 }, (_, i) => ({
      month: addMonths(MONTH, i - recordedMonths),
      total: 0,
    })),
    categories: [{ categoryId: 1, categoryName: 'Groceries', currentTotal, previousTotal: monthlyAverage, monthlyAverage }],
  }
  const client = new QueryClient()
  client.setQueryData(['insights', MONTH, today(), months], data)
  const html = renderToStaticMarkup(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[`/insights?month=${MONTH}&months=${months}`]}>
        <Routes>
          <Route element={<Outlet context={{ addTransaction: () => {} }} />}>
            <Route path="/insights" element={<InsightsPage />} />
          </Route>
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
  client.clear()
  return html.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ')
}

const count = (text: string, part: string) => text.split(part).length - 1

it.each([
  [3, 3],
  [6, 5],
  [12, 5],
  [12, 1],
])('shows percentages for %d months with %d on record', (months, recorded) => {
  // Once in the total and once in the category table.
  expect(count(pageText(months, recorded, 1799.95, 1768.65), '(+1.77%)')).toBe(2)
})

it('uses words when the average is $0', () => {
  const text = pageText(12, 5, 20, 0)
  expect(count(text, '(new spending)')).toBe(2)
  expect(text).not.toMatch(/%|NaN|Infinity|∞/)
})

it('shows no change when there are no earlier months', () => {
  const text = pageText(12, 0, 20, 0)
  expect(text).toContain('there is nothing to compare yet')
  expect(text).not.toMatch(/%|NaN|Infinity|∞|new spending/)
})

import { SpendingChange } from './SpendingChange'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { lazy, Suspense, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { LoadError } from '../components/LoadError'
import { MonthSelect } from '../components/MonthSelect'
import { PageHeader } from '../components/PageHeader'
import { api } from '../lib/api'
import { currentMonth, isMonth, today } from '../lib/dates'
import { formatMoney } from '../lib/format'
import { comparisonLabels, comparisons, describeComparison, period, readComparison, spendingDifference, type Comparison } from '../lib/insights'

const TrendChart = lazy(() => import('../components/charts').then((m) => ({ default: m.TrendChart })))

function SpendingLink({ categoryId, name, through, total }: {
  categoryId: number
  name: string
  through: string
  total: number
}) {
  const filters = new URLSearchParams({ month: through.slice(0, 7), categoryId: String(categoryId), through })
  return (
    <Link to={`/transactions?${filters}`} className="font-semibold text-primary-hover underline"
      aria-label={`${name} transactions, ${period(through)}, ${formatMoney(total)}`}>
      {formatMoney(total)}
    </Link>
  )
}

function ComparisonPicker({ value, onChange }: { value: Comparison; onChange: (value: Comparison) => void }) {
  return (
    <fieldset className="w-full sm:w-auto">
      <legend className="mb-1.5 text-sm font-medium text-muted">Compare with</legend>
      <div className="grid grid-cols-2 gap-1 rounded-xl border border-line bg-page p-1 sm:flex">
        {comparisons.map(({ key, label }) => (
          <label key={key} className="flex h-9 cursor-pointer items-center justify-center rounded-lg px-3 text-sm font-semibold whitespace-nowrap text-muted hover:text-ink has-checked:bg-primary-hover has-checked:text-white has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-aqua">
            <input type="radio" name="comparison" className="sr-only" value={key} checked={key === value}
              onChange={() => onChange(key)} />
            {label}
          </label>
        ))}
      </div>
    </fieldset>
  )
}

function Figure({ label, note, children }: { label: string; note?: string; children: ReactNode }) {
  return (
    <div>
      <dt className="text-sm text-muted">
        {label}
        {note && <span className="block text-xs">{note}</span>}
      </dt>
      <dd className="text-section font-bold tabular-nums">{children}</dd>
    </div>
  )
}

/** Keeps "1–27" and "Jul–Nov" on one line when a narrow heading wraps. */
const unbroken = (label: string) => label.replaceAll('–', '\u2060–\u2060')

/** The month and the comparison live in the address bar, so a view can be bookmarked and survives a reload. */
export function InsightsPage() {
  const [params, setParams] = useSearchParams()
  const requested = params.get('month')
  const month = isMonth(requested) && requested <= currentMonth() ? requested : currentMonth()
  const comparison = readComparison(params.get('months'))
  const averaged = comparison !== '1'
  // Every answer includes the previous month, so that choice needs no request of its own.
  const months = averaged ? Number(comparison) : 12
  const day = today()
  const insights = useQuery({
    queryKey: ['insights', month, day, months],
    queryFn: () => api.insights(month, day, months),
    placeholderData: keepPreviousData,
  })
  const data = insights.data

  function choose(name: 'month' | 'months', value: string) {
    setParams((current) => {
      const next = new URLSearchParams(current)
      next.set(name, value)
      return next
    }, { replace: true })
  }

  const labels = data && comparisonLabels(data, averaged, day)
  const note = data && describeComparison(data, averaged)
  const baselineLabel = labels?.baseline
  const baselineTotal = data ? (averaged ? data.monthlyAverage : data.previousTotal) : 0
  const rows = data?.categories
    .map(row => {
      const baseline = averaged ? row.monthlyAverage : row.previousTotal
      return { ...row, baseline, change: spendingDifference(row.currentTotal, baseline) }
    })
    .filter(row => (averaged && baselineLabel) || row.currentTotal > 0 || row.baseline > 0)
    .sort((a, b) => Math.abs(b.change) - Math.abs(a.change))

  return (
    <>
      <PageHeader title="Spending insights" description="Compare spending by category. Select a spending total to see its transactions.">
        <MonthSelect month={month} onChange={next => choose('month', next)} />
      </PageHeader>
      {insights.isPending && <p role="status" className="text-muted">Loading spending insights…</p>}
      {insights.isError && <LoadError what="your spending insights" onRetry={() => insights.refetch()} />}
      {data && labels && !insights.isError && (
        <div className="grid grid-cols-1 gap-4" aria-busy={insights.isPlaceholderData}>
          <section className="card">
            <div className="flex flex-wrap items-end justify-between gap-3">
              <h2 className="text-section font-bold">Spending comparison</h2>
              <ComparisonPicker value={comparison} onChange={next => choose('months', next)} />
            </div>
            {note && <p className="mt-3 text-sm text-muted">{note}</p>}
            <dl className="mt-4 grid items-end gap-4 sm:grid-cols-3">
              <Figure label={labels.selected}>{formatMoney(data.currentTotal)}</Figure>
              {baselineLabel && (
                <>
                  <Figure label={baselineLabel} note={labels.days}>{formatMoney(baselineTotal)}</Figure>
                  <Figure label="Change">
                    <SpendingChange change={spendingDifference(data.currentTotal, baselineTotal)} previous={baselineTotal} />
                  </Figure>
                </>
              )}
            </dl>
            {averaged && baselineLabel && (
              <div className="mt-5">
                <h3 className="font-semibold">Month by month</h3>
                <p className="flex items-baseline gap-x-2 text-sm text-muted">
                  <span aria-hidden className="w-6 shrink-0 -translate-y-1 border-t border-dashed border-muted" />
                  <span>{baselineLabel}{labels.days && ` (${labels.days})`}</span>
                </p>
                <Suspense fallback={<div className="h-60" />}>
                  <TrendChart monthlyTotals={data.monthlyTotals} monthLabel={labels.chartMonth}
                    average={{ amount: data.monthlyAverage, label: baselineLabel }} />
                </Suspense>
              </div>
            )}
          </section>
          <section className="card">
            <h2 className="text-section font-bold">Category changes</h2>
            {rows?.length ? (
              <div className="mt-3 overflow-x-auto">
                <table className="w-full text-left text-xs tabular-nums sm:text-sm">
                  <thead className="border-b border-line align-bottom text-muted">
                    <tr>
                      <th scope="col" className="py-2 pr-1 sm:pr-3">Category</th>
                      <th scope="col" className="px-1 py-2 text-right sm:px-2">{unbroken(labels.selected)}</th>
                      {baselineLabel && (
                        <th scope="col" className="px-1 py-2 text-right sm:px-2">
                          {unbroken(baselineLabel)}
                          {labels.days && <span className="block font-normal sm:text-xs">{unbroken(labels.days)}</span>}
                        </th>
                      )}
                      {baselineLabel && <th scope="col" className="py-2 pl-1 text-right sm:pl-2">Change</th>}
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {rows.map(({ categoryId, categoryName, currentTotal, baseline, change }) => (
                      <tr key={categoryId}>
                        <th scope="row" className="py-3 pr-1 sm:pr-3">{categoryName}</th>
                        <td className="px-1 text-right sm:px-2">
                          <SpendingLink categoryId={categoryId} name={categoryName} through={data.through} total={currentTotal} />
                        </td>
                        {baselineLabel && (
                          <td className="px-1 text-right sm:px-2">
                            {averaged ? formatMoney(baseline) : (
                              <SpendingLink categoryId={categoryId} name={categoryName} through={data.previousThrough} total={baseline} />
                            )}
                          </td>
                        )}
                        {baselineLabel && (
                          <td className="pl-1 text-right font-medium sm:pl-2">
                            <SpendingChange change={change} previous={baseline} />
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : <p className="mt-3 text-muted">No spending recorded in either period.</p>}
          </section>
        </div>
      )}
    </>
  )
}

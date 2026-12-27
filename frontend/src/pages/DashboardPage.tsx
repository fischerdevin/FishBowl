import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { lazy, Suspense, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Bowl } from '../components/Bowl'
import { CategoryBars } from '../components/CategoryBars'
import { useTransactionDialog } from '../components/Layout'
import { LoadError } from '../components/LoadError'
import { MonthPicker } from '../components/MonthPicker'
import { TransactionList } from '../components/TransactionList'
import { api, type Dashboard } from '../lib/api'
import { addMonths, currentMonth, isMonth, monthName, today } from '../lib/dates'
import { formatMoney } from '../lib/format'

// The chart library is most of the bundle, so it loads only once there is something to plot.
const TrendChart = lazy(() => import('../components/TrendChart').then((module) => ({ default: module.TrendChart })))

export function DashboardPage() {
  const [params, setParams] = useSearchParams()
  const { addTransaction, editTransaction } = useTransactionDialog()
  const requested = params.get('month')
  const month = isMonth(requested) ? requested : currentMonth()
  const day = today()
  const dashboard = useQuery({
    queryKey: ['dashboard', month, day],
    queryFn: () => api.dashboard(month, day),
    placeholderData: keepPreviousData,
  })
  const data = dashboard.data

  return (
    <>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-2xl font-bold">Dashboard</h1>
        <MonthPicker
          month={month}
          onChange={(next) => setParams(next === currentMonth() ? {} : { month: next }, { replace: true })}
        />
      </div>
      {dashboard.isError && <LoadError what="your dashboard" onRetry={() => dashboard.refetch()} />}
      {data && !dashboard.isError && (
        <div className={`grid gap-4 lg:grid-cols-5 ${dashboard.isPlaceholderData ? 'opacity-60' : ''}`}>
          <Summary data={data} />
          {data.transactionCount === 0 ? (
            <section className="card lg:col-span-5">
              <h2 className="text-lg font-bold">Nothing recorded in {monthName(data.month)}</h2>
              <p className="mt-1 text-muted">
                Add a purchase and your categories, trend and recent transactions will show up here.
              </p>
              <button type="button" className="btn btn-primary mt-4" onClick={addTransaction}>
                Add a transaction
              </button>
            </section>
          ) : (
            <>
              <Card title="Spending by category" className="lg:col-span-2">
                <CategoryBars month={data.month} categories={data.categories} />
              </Card>
              <Card title="Running total" className="lg:col-span-3">
                <Suspense fallback={<div className="h-72 lg:h-92" />}>
                  <TrendChart month={data.month} trend={data.trend} />
                </Suspense>
              </Card>
              <Card
                title="Recent transactions"
                className="lg:col-span-5"
                action={
                  <Link to={`/transactions?month=${data.month}`} className="font-semibold text-water-strong hover:underline">
                    See all {data.transactionCount}
                  </Link>
                }
              >
                <TransactionList transactions={data.recent} onSelect={editTransaction} />
              </Card>
            </>
          )}
        </div>
      )}
    </>
  )
}

function Summary({ data }: { data: Dashboard }) {
  const previous = monthName(addMonths(data.month, -1))
  const inProgress = data.month === currentMonth()
  const share = data.previousTotal > 0 ? data.total / data.previousTotal : null

  return (
    <section className="card flex items-center gap-6 sm:gap-10 lg:col-span-5">
      <div className="min-w-0 flex-1">
        <h2 className="text-muted">Spent in {monthName(data.month)}</h2>
        <p className="mt-1 text-4xl font-bold tracking-tight sm:text-6xl">{formatMoney(data.total)}</p>
        {data.previousTotal > 0 ? (
          <p className="mt-3">{comparison(data, previous, inProgress)}</p>
        ) : (
          <p className="mt-3 text-muted">Nothing recorded in {previous} to compare with.</p>
        )}
      </div>
      {share !== null && (
        <div className="w-28 shrink-0 text-center sm:w-44">
          <Bowl level={share} label={`Spending is at ${Math.round(share * 100)}% of ${previous}'s total`} />
          <p className="mt-2 text-xs text-muted sm:text-sm">
            {Math.round(share * 100)}% of {previous}'s {formatMoney(data.previousTotal)}
          </p>
        </div>
      )}
    </section>
  )
}

function comparison(data: Dashboard, previous: string, inProgress: boolean) {
  const difference = data.total - data.previousTotalToDate
  const baseline = inProgress ? `you'd spent by this day in ${previous}` : `in ${previous}`
  if (Math.abs(difference) < 0.005) return inProgress ? `The same as ${baseline}` : `The same as ${previous}`
  return (
    <>
      <strong>
        {formatMoney(Math.abs(difference))} {difference > 0 ? 'more' : 'less'}
      </strong>{' '}
      than {baseline}
    </>
  )
}

function Card({
  title,
  action,
  className,
  children,
}: {
  title: string
  action?: ReactNode
  className: string
  children: ReactNode
}) {
  return (
    <section className={`card min-w-0 ${className}`}>
      <div className="mb-3 flex items-baseline justify-between gap-4">
        <h2 className="text-lg font-bold">{title}</h2>
        {action}
      </div>
      {children}
    </section>
  )
}

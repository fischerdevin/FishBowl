import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Layers, Sparkles, Target, TrendingUp, Wallet, type LucideIcon } from 'lucide-react'
import { lazy, Suspense, useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { BudgetStatus } from '../components/BudgetBar'
import { LoadError } from '../components/LoadError'
import { MonthSelect } from '../components/MonthSelect'
import { PageHeader } from '../components/PageHeader'
import { RecentTransactions } from '../components/RecentTransactions'
import { WeeklyBudget } from '../components/WeeklyBudget'
import { api, type Dashboard } from '../lib/api'
import { comparisonLabels, spendingDifference } from '../lib/insights'
import { SpendingChange } from './SpendingChange'
import { budgetUse } from '../lib/budget'
import { addMonths, currentMonth, isMonth, monthName, shortMonthName, today } from '../lib/dates'
import { formatMoney } from '../lib/format'
import { keepForMonth, toggleSlice, toSlices, type Selection } from '../lib/slices'

// The chart library is most of the bundle, so it loads only once there is something to plot.
const CategoryDonut = lazy(() => import('../components/charts').then((m) => ({ default: m.CategoryDonut })))
const TrendChart = lazy(() => import('../components/charts').then((m) => ({ default: m.TrendChart })))

export function DashboardPage() {
  const [params, setParams] = useSearchParams()
  const requested = params.get('month')
  const month = isMonth(requested) ? requested : currentMonth()
  const day = today()
  const dashboard = useQuery({
    queryKey: ['dashboard', month, day],
    queryFn: () => api.dashboard(month, day),
    placeholderData: keepPreviousData,
  })
  const data = dashboard.data

  const [selection, setSelection] = useState<Selection | null>(null)
  if (selection !== keepForMonth(selection, month)) setSelection(null)
  const slices = toSlices(data?.categories ?? [])
  // Missing once the last expense in the selected category is gone.
  const selected = slices.find(({ key }) => key === selection?.key)

  return (
    <>
      <PageHeader title="Dashboard" description="Track spending and see where your money goes.">
        <MonthSelect
          month={month}
          onChange={(next) => setParams(next === currentMonth() ? {} : { month: next }, { replace: true })}
        />
      </PageHeader>
      {dashboard.isError && <LoadError what="your dashboard" onRetry={() => dashboard.refetch()} />}
      {data && !dashboard.isError && (
        <div className={`space-y-4 ${dashboard.isPlaceholderData ? 'opacity-60' : ''}`}>
          <Summary data={data} />
          <WeeklyBudget
            weeks={data.weeks}
            setLimits={
              <Link to={`/budgets?month=${data.month}`} className="font-semibold text-primary-hover underline">
                Set weekly limits
              </Link>
            }
          />
          <div className="grid gap-4 xl:grid-cols-2">
            <Card title="Spending by Category">
              {data.transactionCount > 0 ? (
                <Suspense fallback={<div className="h-56" />}>
                  <CategoryDonut
                    slices={slices}
                    total={data.total}
                    selected={selected?.key}
                    onSelect={(key) => setSelection((current) => toggleSlice(current, { month: data.month, key }))}
                  />
                </Suspense>
              ) : (
                <Nothing month={data.month} />
              )}
            </Card>
            <Card title="Spending Trend">
              {data.monthlyTotals.some(({ total }) => total > 0) ? (
                <Suspense fallback={<div className="h-60" />}>
                  <TrendChart monthlyTotals={data.monthlyTotals} />
                </Suspense>
              ) : (
                <p className="text-muted">Your last six months will show up here.</p>
              )}
            </Card>
            <section className="card min-w-0">
              {data.transactionCount > 0 ? (
                <RecentTransactions data={data} slice={selected} onClear={() => setSelection(null)} />
              ) : (
                <>
                  <h2 className="mb-3 text-section font-bold">Recent Transactions</h2>
                  <Nothing month={data.month} />
                </>
              )}
            </section>
            <section className="min-w-0 rounded-2xl border border-line bg-card-aqua p-5">
              <h2 className="flex items-center gap-2.5 text-section font-bold">
                <Sparkles aria-hidden className="size-6 text-primary" />
                Spending insights
              </h2>
              <InsightsPreview month={data.month} day={day} />
            </section>
          </div>
        </div>
      )}
    </>
  )
}

function InsightsPreview({ month, day }: { month: string; day: string }) {
  const insights = useQuery({
    queryKey: ['insights', month, day, 12],
    queryFn: () => api.insights(month, day, 12),
  })
  const data = insights.data
  const hasHistory = !!data?.recordedMonths
  const labels = data && comparisonLabels(data, true, day)
  const rows = data?.categories
    .map(row => ({ ...row, change: spendingDifference(row.currentTotal, row.monthlyAverage) }))
    .filter(row => hasHistory ? row.change !== 0 : row.currentTotal > 0)
    .sort((a, b) => Math.abs(b.change) - Math.abs(a.change))
    .slice(0, 3)

  return (
    <div className="mt-3 rounded-xl bg-surface p-4">
      {insights.isPending && <p role="status" className="text-muted">Loading insights…</p>}
      {insights.isError && <LoadError what="your spending insights" onRetry={() => insights.refetch()} />}
      {data && labels && !insights.isError && (
        <>
          <p className="font-bold">{hasHistory ? 'Biggest category changes' : 'Top spending categories'}</p>
          <p className="mt-1 text-sm text-muted">
            {labels.selected}{hasHistory && labels.baseline && ` vs. ${labels.baseline.toLowerCase()}`}
            {labels.days && ` (${labels.days})`}
          </p>
          {rows?.length ? (
            <ul className="my-2 divide-y divide-line">
              {rows.map(row => (
                <li key={row.categoryId} className="flex flex-wrap items-baseline justify-between gap-x-3 py-2 text-sm">
                  <Link className="font-semibold text-primary-hover underline"
                    to={`/transactions?${new URLSearchParams({ month, through: data.through, categoryId: String(row.categoryId) })}`}>
                    {row.categoryName}
                  </Link>
                  {hasHistory
                    ? <SpendingChange change={row.change} previous={row.monthlyAverage} />
                    : <span>{formatMoney(row.currentTotal)}</span>}
                </li>
              ))}
            </ul>
          ) : (
            <p className="my-3 text-sm text-muted">
              {hasHistory ? 'No category changed from its average.' : 'No spending recorded for this period.'}
            </p>
          )}
        </>
      )}
      <Link to={`/insights?month=${month}`} className="mt-2 inline-block font-semibold text-primary-hover underline">
        View all spending insights
      </Link>
    </div>
  )
}

function Summary({ data }: { data: Dashboard }) {
  const remaining = data.budgetRemaining
  const use = budgetUse({ amount: data.budget, spent: data.total })
  const previousMonth = addMonths(data.month, -1)
  const baseline = data.previousTotalToDate
  const change = baseline > 0 ? (data.total - baseline) / baseline : null
  // A month in progress is compared with the same number of days of the month before.
  const compared =
    data.month === currentMonth() ? `this point in ${shortMonthName(previousMonth)}` : monthName(previousMonth)

  return (
    <section aria-label="Summary" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      <Kpi
        icon={Wallet}
        label="Total Spent"
        value={formatMoney(data.total)}
        note={`${data.transactionCount} ${data.transactionCount === 1 ? 'transaction' : 'transactions'}`}
        className="bg-card-aqua"
        iconClassName="text-primary-hover"
      />
      <Kpi
        icon={Target}
        label="Budget"
        value={data.budget === null ? 'Not set' : formatMoney(data.budget)}
        note={
          <Link to={`/budgets?month=${data.month}`} className="font-semibold text-primary-hover underline">
            {data.budget === null ? 'Set a budget' : 'View budgets'}
          </Link>
        }
        className="bg-card-cream"
        iconClassName="text-warning"
      />
      <Kpi
        icon={Layers}
        label="Remaining"
        value={remaining === null ? '–' : `${formatMoney(Math.abs(remaining))}${remaining < 0 ? ' over' : ''}`}
        note={
          use === null ? (
            'Needs a budget'
          ) : use.status === 'ok' ? (
            `${use.percent}% of budget used`
          ) : (
            <BudgetStatus status={use.status} />
          )
        }
        className="bg-card-green"
        iconClassName="text-primary-hover"
      />
      <Kpi
        icon={TrendingUp}
        label={data.month === currentMonth() ? 'This Month' : monthName(data.month)}
        value={change === null ? '–' : `${change > 0 ? '↑' : change < 0 ? '↓' : ''} ${percent(Math.abs(change))}`}
        note={change === null ? `Nothing by ${compared}` : `vs. ${compared}`}
        className="bg-card-purple"
        iconClassName="text-[#5b3cc4]"
      />
    </section>
  )
}

const percent = (share: number) =>
  share.toLocaleString('en-US', { style: 'percent', maximumFractionDigits: share < 1 ? 1 : 0 })

function Kpi({
  icon: Icon,
  label,
  value,
  note,
  className,
  iconClassName,
}: {
  icon: LucideIcon
  label: string
  value: string
  note: ReactNode
  className: string
  iconClassName: string
}) {
  return (
    <div className={`flex gap-4 rounded-2xl p-5 ${className}`}>
      <span className={`grid size-12 shrink-0 place-items-center rounded-full bg-current/10 ${iconClassName}`}>
        <Icon aria-hidden className="size-6" />
      </span>
      <div className="min-w-0">
        <p className="text-sm font-medium">{label}</p>
        <p className="text-kpi leading-tight font-bold tracking-tight">{value}</p>
        <p className="mt-1 text-sm text-muted">{note}</p>
      </div>
    </div>
  )
}

function Card({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="card min-w-0">
      <h2 className="mb-3 text-section font-bold">{title}</h2>
      {children}
    </section>
  )
}

function Nothing({ month }: { month: string }) {
  return <p className="text-muted">Nothing recorded in {monthName(month)}. Add an expense to get started.</p>
}

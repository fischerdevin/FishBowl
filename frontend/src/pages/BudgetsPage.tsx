import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { ChartPie } from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { BudgetBar, BudgetStatus, remainingText } from '../components/BudgetBar'
import { BudgetDialog } from '../components/BudgetDialog'
import { LoadError } from '../components/LoadError'
import { MonthSelect } from '../components/MonthSelect'
import { PageHeader } from '../components/PageHeader'
import { WeeklyBudget } from '../components/WeeklyBudget'
import { api, type BudgetProgress, type Budgets } from '../lib/api'
import { budgetUse } from '../lib/budget'
import { currentMonth, isMonth, monthName } from '../lib/dates'
import { formatMoney } from '../lib/format'

export function BudgetsPage() {
  const [params, setParams] = useSearchParams()
  const [editing, setEditing] = useState(false)
  const requested = params.get('month')
  const month = isMonth(requested) ? requested : currentMonth()
  const budgets = useQuery({
    queryKey: ['budgets', month],
    queryFn: () => api.budgets(month),
    placeholderData: keepPreviousData,
  })
  const data = budgets.data
  const ready = data && !budgets.isError
  const empty =
    data?.overall.amount === null &&
    [...data.weeks, ...data.categories].every(({ progress }) => progress.amount === null)

  return (
    <>
      <PageHeader title="Budgets" description="Set monthly limits and see what's left.">
        <MonthSelect
          month={month}
          onChange={(next) => setParams(next === currentMonth() ? {} : { month: next }, { replace: true })}
        />
        {ready && !empty && (
          <button
            type="button"
            className="btn border border-line bg-surface hover:bg-page"
            disabled={budgets.isPlaceholderData}
            onClick={() => setEditing(true)}
          >
            Edit Budgets
          </button>
        )}
      </PageHeader>
      {budgets.isError && <LoadError what="your budgets" onRetry={() => budgets.refetch()} />}
      {ready && (
        <div className={`space-y-4 ${budgets.isPlaceholderData ? 'opacity-60' : ''}`}>
          {empty ? (
            <section className="card flex flex-col items-center py-16 text-center">
              <span className="grid size-14 place-items-center rounded-full bg-card-aqua text-primary-hover">
                <ChartPie aria-hidden className="size-7" />
              </span>
              <h2 className="mt-4 text-section font-bold">No budget for {monthName(data.month)}</h2>
              <p className="mt-1 text-muted">Set a monthly total, weekly limits, or limits for single categories.</p>
              <button
                type="button"
                className="btn btn-primary mt-5"
                disabled={budgets.isPlaceholderData}
                onClick={() => setEditing(true)}
              >
                Set a budget
              </button>
            </section>
          ) : (
            <>
              <Overall progress={data.overall} />
              <WeeklyBudget
                weeks={data.weeks}
                setLimits={
                  <button
                    type="button"
                    className="font-semibold text-primary-hover underline"
                    disabled={budgets.isPlaceholderData}
                    onClick={() => setEditing(true)}
                  >
                    Set weekly limits
                  </button>
                }
              />
              <Categories budgets={data} />
            </>
          )}
        </div>
      )}
      {editing && data && <BudgetDialog budgets={data} onClose={() => setEditing(false)} />}
    </>
  )
}

function Overall({ progress }: { progress: BudgetProgress }) {
  const { amount, spent, remaining } = progress
  const use = budgetUse(progress)
  return (
    <section className="card">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-section font-bold">Overall</h2>
        <BudgetStatus status={use?.status} />
      </div>
      <dl className="mt-4 grid gap-4 sm:grid-cols-3">
        <Figure label="Spent" value={formatMoney(spent)} />
        <Figure label="Budget" value={amount === null ? 'Not set' : formatMoney(amount)} />
        {remaining !== null && (
          <Figure label={remaining < 0 ? 'Over by' : 'Remaining'} value={formatMoney(Math.abs(remaining))} />
        )}
      </dl>
      {use && (
        <div className="mt-5">
          <BudgetBar label="Overall budget" progress={progress} />
          <p className="mt-2 text-sm text-muted">{use.percent}% used</p>
        </div>
      )}
    </section>
  )
}

function Figure({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-sm font-medium text-muted">{label}</dt>
      <dd className="text-kpi leading-tight font-bold tracking-tight">{value}</dd>
    </div>
  )
}

function Categories({ budgets }: { budgets: Budgets }) {
  const budgeted = budgets.categories.filter(({ progress }) => progress.amount !== null)
  const unbudgeted = budgets.categories.filter(({ progress }) => progress.amount === null && progress.spent > 0)
  return (
    <>
      {budgeted.length > 0 && (
        <section className="card">
          <h2 className="text-section font-bold">By Category</h2>
          <ul className="mt-2 divide-y divide-line">
            {budgeted.map(({ category, progress }) => {
              const use = budgetUse(progress)
              return (
                <li key={category.id} className="py-4 last:pb-0">
                  <div className="mb-2 flex flex-wrap items-baseline justify-between gap-x-4">
                    <span className="flex flex-wrap items-center gap-x-3">
                      <span className="font-semibold">{category.name}</span>
                      <BudgetStatus status={use?.status} />
                    </span>
                    <span className="tabular-nums">
                      {formatMoney(progress.spent)} of {formatMoney(progress.amount ?? 0)}
                    </span>
                  </div>
                  <BudgetBar label={`${category.name} budget`} progress={progress} />
                  <div className="mt-1.5 flex justify-between text-sm text-muted tabular-nums">
                    <span>{use?.percent}% used</span>
                    <span>{remainingText(progress.remaining ?? 0)}</span>
                  </div>
                </li>
              )
            })}
          </ul>
        </section>
      )}
      {unbudgeted.length > 0 && (
        <section className="card">
          <h2 className="text-section font-bold">Spending Without a Budget</h2>
          <ul className="mt-2 divide-y divide-line">
            {unbudgeted.map(({ category, progress }) => (
              <li key={category.id} className="flex justify-between gap-4 py-3 last:pb-0">
                <span>{category.name}</span>
                <span className="font-semibold tabular-nums">{formatMoney(progress.spent)}</span>
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  )
}

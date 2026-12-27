import type { ReactNode } from 'react'
import type { WeekBudget } from '../lib/api'
import { budgetUse } from '../lib/budget'
import { formatDayRange, today } from '../lib/dates'
import { formatMoney } from '../lib/format'
import { BudgetBar, BudgetStatus, remainingText } from './BudgetBar'

/** The four weeks of a month against their limits, or an invitation to set some. */
export function WeeklyBudget({ weeks, setLimits }: { weeks: WeekBudget[]; setLimits: ReactNode }) {
  const hasLimits = weeks.some(({ progress }) => progress.amount !== null)
  return (
    <section className="card">
      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
        <h2 className="text-section font-bold">Weekly Budget</h2>
        {!hasLimits && (
          <p className="text-muted">
            No weekly limits yet. {setLimits}
          </p>
        )}
      </div>
      {hasLimits && (
        <ul className="mt-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {weeks.map((week) => (
            <Week key={week.week} week={week} />
          ))}
        </ul>
      )}
    </section>
  )
}

function Week({ week: { week, firstDay, lastDay, progress } }: { week: WeekBudget }) {
  const day = today()
  const started = firstDay <= day
  const current = started && day <= lastDay
  const use = budgetUse(progress)
  return (
    <li className={`rounded-xl border p-4 ${current ? 'border-primary bg-card-aqua' : 'border-line'}`}>
      <div className="flex items-baseline justify-between gap-2">
        <h3 className="font-semibold">Week {week}</h3>
        {current && <span className="text-sm font-semibold text-primary-hover">This week</span>}
      </div>
      <p className="text-sm text-muted">{formatDayRange(firstDay, lastDay)}</p>
      {started ? (
        <>
          <p className="mt-3 mb-2 tabular-nums">
            <span className="font-bold">{formatMoney(progress.spent)}</span>
            {progress.amount === null ? ' spent' : ` of ${formatMoney(progress.amount)}`}
          </p>
          <BudgetBar label={`Week ${week} budget`} progress={progress} />
          <div className="mt-1.5 flex flex-wrap items-center justify-between gap-x-3 text-sm text-muted tabular-nums">
            <span>{progress.remaining === null ? 'No limit' : remainingText(progress.remaining)}</span>
            <BudgetStatus status={use?.status} />
          </div>
        </>
      ) : (
        <p className="mt-3 tabular-nums">
          {progress.amount === null ? 'No limit' : `${formatMoney(progress.amount)} limit`}
        </p>
      )}
    </li>
  )
}

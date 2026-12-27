import { CircleAlert, TriangleAlert } from 'lucide-react'
import type { BudgetProgress } from '../lib/api'
import { budgetUse, type BudgetStatus as Status } from '../lib/budget'
import { formatMoney } from '../lib/format'

const fill: Record<Status, string> = { ok: 'bg-primary', almost: 'bg-warning', over: 'bg-danger' }

/** "$16.00 left" or "$12.00 over". */
export const remainingText = (remaining: number) =>
  remaining < 0 ? `${formatMoney(-remaining)} over` : `${formatMoney(remaining)} left`

export function BudgetBar({ label, progress }: { label: string; progress: BudgetProgress }) {
  const use = budgetUse(progress)
  if (!use || progress.remaining === null) return null
  const width = Math.min(use.percent, 100)
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuenow={width}
      aria-valuetext={`${use.percent}% used, ${remainingText(progress.remaining)}`}
      className="h-2.5 overflow-hidden rounded-full bg-line"
    >
      <div className={`h-full rounded-full ${fill[use.status]}`} style={{ width: `${width}%` }} />
    </div>
  )
}

/** Says when a budget needs attention, and nothing otherwise. */
export function BudgetStatus({ status }: { status: Status | undefined }) {
  if (status !== 'almost' && status !== 'over') return null
  const over = status === 'over'
  const Icon = over ? TriangleAlert : CircleAlert
  return (
    <span
      className={`inline-flex items-center gap-1 text-sm font-semibold ${over ? 'text-danger' : 'text-warning'}`}
    >
      <Icon aria-hidden className="size-4" />
      {over ? 'Over budget' : 'Almost used up'}
    </span>
  )
}

import { CircleAlert, TriangleAlert } from 'lucide-react'
import type { BudgetProgress } from '../lib/api'
import { budgetUse, type BudgetStatus as Status } from '../lib/budget'
import { formatMoney } from '../lib/format'

const fill: Record<Status, string> = { ok: 'bg-primary', almost: 'bg-orange-600', limit: 'bg-orange-600', over: 'bg-danger' }
const statusText: Record<Status, string | null> = {
  ok: null,
  almost: 'Almost used up',
  limit: 'At limit',
  over: 'Over budget',
}

/** "$16.00 left" or "$12.00 over". */
export const remainingText = (remaining: number) =>
  remaining < 0 ? `${formatMoney(-remaining)} over` : `${formatMoney(remaining)} left`

export function BudgetBar({ label, progress }: { label: string; progress: BudgetProgress }) {
  const use = budgetUse(progress)
  if (!use || progress.amount === null || progress.remaining === null) return null
  const width = Math.min(use.percent, 100)
  const description = [
    statusText[use.status],
    `${formatMoney(progress.spent)} of ${formatMoney(progress.amount)}`,
    `${use.percent}% used`,
    remainingText(progress.remaining),
  ]
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuenow={width}
      aria-valuetext={description.filter(Boolean).join(', ')}
      className="h-2.5 overflow-hidden rounded-full bg-line"
    >
      <div className={`h-full rounded-full ${fill[use.status]}`} style={{ width: `${width}%` }} />
    </div>
  )
}

/** Says when a budget needs attention, and nothing otherwise. */
export function BudgetStatus({ status }: { status: Status | undefined }) {
  if (!status || status === 'ok') return null
  const over = status === 'over'
  const Icon = over ? TriangleAlert : CircleAlert
  return (
    <span
      className={`inline-flex items-center gap-1 text-sm font-semibold ${over ? 'text-danger' : 'text-orange-700'}`}
    >
      <Icon aria-hidden className="size-4" />
      {statusText[status]}
    </span>
  )
}

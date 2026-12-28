import type { BudgetProgress, Budgets, BudgetsInput } from './api'

export type BudgetStatus = 'ok' | 'almost' | 'limit' | 'over'

export interface BudgetUse {
  status: BudgetStatus
  /** Percent of the budget used, which can pass 100. */
  percent: number
}

const cents = (amount: number) => Math.round(amount * 100)

/** How far through a budget the spending is, or null when there is no budget. */
export function budgetUse({ amount, spent }: Pick<BudgetProgress, 'amount' | 'spent'>): BudgetUse | null {
  if (amount === null) return null
  const used = cents(spent)
  const limit = cents(amount)
  const status = used > limit ? 'over' : used === limit ? 'limit' : used * 100 >= limit * 80 ? 'almost' : 'ok'
  return { status, percent: percentUsed(used, limit) }
}

/** A whole percent, except within 1% of the limit, where it keeps enough decimals to never round to 100. */
function percentUsed(used: number, limit: number): number {
  const share = (used * 100) / limit
  const gap = (Math.abs(used - limit) * 100) / limit
  if (gap === 0) return 100
  if (gap < 1) return Number(share.toFixed(Math.max(2, Math.ceil(-Math.log10(gap)))))
  return share > 100 ? Math.round(share) : Math.floor(share)
}

/** Percent of the monthly total for each of the four weeks. */
export const weeklySplits = [
  { name: 'Split evenly', shares: [25, 25, 25, 25] },
  { name: 'Paid weeks 1 and 3', shares: [30, 20, 30, 20] },
  { name: 'Paid weeks 2 and 4', shares: [20, 30, 20, 30] },
]

/** Splits a total by percentages that add up to 100. The last part takes any leftover cents. */
export function splitAmount(total: number, shares: number[]): number[] {
  const parts = shares.map((share) => Math.floor((cents(total) * share) / 100))
  const leftover = cents(total) - parts.reduce((sum, part) => sum + part, 0)
  return parts.map((part, i) => (i === parts.length - 1 ? part + leftover : part) / 100)
}

/** Compare against the snapshot from when the editor opened. Other tabs may have saved since. */
export function budgetChanges(budgets: Budgets, read: (key: string | number) => string | null): BudgetsInput {
  const changed = (value: string | null, original: number | null) =>
    (value === null ? null : Number(value)) !== original
  const overall = read('overall')
  return {
    ...(changed(overall, budgets.overall.amount) ? { overall } : { preserveOverall: true }),
    weeks: budgets.weeks.flatMap(({ week, progress }) => {
      const amount = read(weekKey(week))
      return changed(amount, progress.amount) ? [{ week, amount }] : []
    }),
    categories: budgets.categories.flatMap(({ category, progress }) => {
      const amount = read(category.id)
      return changed(amount, progress.amount) ? [{ categoryId: category.id, amount }] : []
    }),
  }
}

export const weekKey = (week: number) => `week${week}`

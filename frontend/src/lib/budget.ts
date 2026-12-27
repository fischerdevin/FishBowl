import type { BudgetProgress } from './api'

export type BudgetStatus = 'ok' | 'almost' | 'over'

export interface BudgetUse {
  status: BudgetStatus
  /** Percent of the budget used, which can pass 100. */
  percent: number
}

const cents = (amount: number) => Math.round(amount * 100)

/** How far through a budget the spending is, or null when there is no budget. */
export function budgetUse({ amount, spent }: Pick<BudgetProgress, 'amount' | 'spent'>): BudgetUse | null {
  if (amount === null) return null
  const share = (cents(spent) * 100) / cents(amount)
  // Rounded so that 100% never shows for a budget that is slightly over or not quite used up.
  if (share > 100) return { status: 'over', percent: Math.max(Math.round(share), 101) }
  return { status: share >= 80 ? 'almost' : 'ok', percent: Math.floor(share) }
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

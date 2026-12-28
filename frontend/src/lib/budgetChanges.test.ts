import { expect, it } from 'vitest'
import type { Budgets } from './api'
import { budgetChanges } from './budget'

it('sends independent changes from editors opened on the same month', () => {
  const progress = (amount: number) => ({ amount, spent: 0, remaining: amount })
  const opening: Budgets = {
    month: '2026-01',
    overall: progress(500),
    weeks: [{ week: 1, firstDay: '2026-01-01', lastDay: '2026-01-07', progress: progress(50) }],
    categories: [{ category: { id: 3, name: 'Groceries' }, progress: progress(100) }],
  }
  const fields: Record<string, string | null> = { overall: '500.00', week1: '50', 3: '100.00' }
  const edit = (changes: typeof fields) => budgetChanges(opening, key => ({ ...fields, ...changes })[key] ?? null)

  expect(edit({ 3: '175' })).toEqual({
    preserveOverall: true, weeks: [], categories: [{ categoryId: 3, amount: '175' }],
  })
  expect(edit({ week1: '75' })).toEqual({
    preserveOverall: true, weeks: [{ week: 1, amount: '75' }], categories: [],
  })
  expect(edit({ overall: null, 3: null })).toEqual({
    overall: null, weeks: [], categories: [{ categoryId: 3, amount: null }],
  })
})

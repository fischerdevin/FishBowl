import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError, api, type Budgets, type BudgetsInput } from '../lib/api'
import { splitAmount, weeklySplits } from '../lib/budget'
import { formatDayRange, monthAndYear } from '../lib/dates'
import { formatMoney, parseAmount } from '../lib/format'
import { Field } from './Field'

const OVERALL = 'overall'
const weekKey = (week: number) => `week${week}`

/** Edits the monthly total, the weekly limits and every category budget together. */
export function BudgetDialog({ budgets, onClose }: { budgets: Budgets; onClose: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null)
  const queryClient = useQueryClient()
  // Amounts as typed, by category id, plus the overall one and the weeks.
  const [amounts, setAmounts] = useState<Record<string, string>>(() => ({
    [OVERALL]: budgets.overall.amount?.toFixed(2) ?? '',
    ...Object.fromEntries(
      budgets.weeks.map(({ week, progress }) => [weekKey(week), progress.amount?.toFixed(2) ?? '']),
    ),
    ...Object.fromEntries(
      budgets.categories.map(({ category, progress }) => [category.id, progress.amount?.toFixed(2) ?? '']),
    ),
  }))
  const [errors, setErrors] = useState<Record<string, string>>({})

  useEffect(() => dialog.current?.showModal(), [])

  const save = useMutation({
    mutationFn: (input: BudgetsInput) => api.updateBudgets(budgets.month, input),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['budgets'] }),
        queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
      ])
      onClose()
    },
    onError: (error) => {
      const fields = error instanceof ApiError ? error.fields : {}
      const found: Record<string, string> = {}
      if (fields.overall) found[OVERALL] = fields.overall
      budgets.weeks.forEach(({ week }, i) => {
        const message = fields[`weeks[${i}].amount`]
        if (message) found[weekKey(week)] = message
      })
      budgets.categories.forEach(({ category }, i) => {
        const message = fields[`categories[${i}].amount`]
        if (message) found[category.id] = message
      })
      setErrors(found)
    },
  })

  const month = monthAndYear(budgets.month)
  const overall = Number(parseAmount(amounts[OVERALL] ?? ''))

  /** Says when a group of budgets adds up to more than the monthly total. */
  function excessNote(what: string, keys: (string | number)[]) {
    const sum = keys.reduce<number>((total, key) => total + Number(parseAmount(amounts[key] ?? '')), 0)
    const exceeds = overall > 0 && Math.round(sum * 100) > Math.round(overall * 100)
    return (
      <p role="status" className="mt-3 text-sm text-muted empty:hidden">
        {exceeds &&
          `Your ${what} add up to ${formatMoney(sum)}, more than the ${formatMoney(overall)} total. You can still save.`}
      </p>
    )
  }

  function split(shares: number[]) {
    const parts = splitAmount(overall, shares)
    const filled = budgets.weeks.map(({ week }, i) => [weekKey(week), parts[i] ? parts[i].toFixed(2) : ''])
    setAmounts((current) => ({ ...current, ...Object.fromEntries(filled) }))
    setErrors((current) =>
      Object.fromEntries(Object.entries(current).filter(([key]) => !budgets.weeks.some((w) => weekKey(w.week) === key))),
    )
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    const found: Record<string, string> = {}
    const read = (key: string | number) => {
      const text = (amounts[key] ?? '').trim()
      const amount = text ? parseAmount(text) : null
      if (text && !amount) found[key] = 'Enter an amount, or leave it blank'
      return amount
    }
    const input: BudgetsInput = {
      overall: read(OVERALL),
      weeks: budgets.weeks.map(({ week }) => ({ week, amount: read(weekKey(week)) })),
      categories: budgets.categories.map(({ category }) => ({ categoryId: category.id, amount: read(category.id) })),
    }
    setErrors(found)
    if (Object.keys(found).length === 0) save.mutate(input)
  }

  const amountField = (key: string | number, label: string, autoFocus = false) => (
    <Field key={key} label={label} error={errors[key]}>
      {(control) => (
        <input
          {...control}
          autoFocus={autoFocus}
          inputMode="decimal"
          autoComplete="off"
          placeholder="No budget"
          value={amounts[key] ?? ''}
          onChange={(e) => {
            setAmounts((current) => ({ ...current, [key]: e.target.value }))
            setErrors(({ [key]: _, ...rest }) => rest)
          }}
        />
      )}
    </Field>
  )

  return (
    <dialog
      ref={dialog}
      onClose={onClose}
      aria-labelledby="budget-title"
      className="m-auto w-full max-w-lg rounded-2xl bg-surface p-5 text-ink backdrop:bg-black/50 sm:p-6"
    >
      <h2 id="budget-title" className="text-section font-bold">
        Edit Budgets
      </h2>
      <p className="mt-1 text-sm text-muted">
        Changes apply from {month} onward. Earlier months stay the same, and so do later months you've already changed.
        Leave a field blank for no budget.
      </p>
      <form noValidate onSubmit={submit} className="mt-5 space-y-4">
        {amountField(OVERALL, 'Total for the month', true)}
        <fieldset>
          <legend className="mb-3 w-full border-t border-line pt-4 font-bold">Weekly limits</legend>
          <p id="split-help" className="text-sm text-muted">
            {overall > 0
              ? 'Fill these in from the monthly total, then adjust them if you like.'
              : 'Enter a total for the month to fill these in automatically.'}
          </p>
          <div className="mt-3 mb-4 flex flex-wrap gap-2">
            {weeklySplits.map(({ name, shares }) => (
              <button
                key={name}
                type="button"
                className="btn border border-line px-3 text-sm hover:bg-page"
                disabled={!(overall > 0)}
                aria-describedby="split-help"
                onClick={() => split(shares)}
              >
                {name}
              </button>
            ))}
          </div>
          <div className="grid grid-cols-2 items-start gap-4">
            {budgets.weeks.map(({ week, firstDay, lastDay }) =>
              amountField(weekKey(week), `Week ${week} (${formatDayRange(firstDay, lastDay)})`),
            )}
          </div>
          {excessNote(
            'weekly limits',
            budgets.weeks.map(({ week }) => weekKey(week)),
          )}
        </fieldset>
        <fieldset>
          <legend className="mb-3 w-full border-t border-line pt-4 font-bold">By category</legend>
          <div className="grid grid-cols-2 items-start gap-4">
            {budgets.categories.map(({ category }) => amountField(category.id, category.name))}
          </div>
          {excessNote(
            'category budgets',
            budgets.categories.map(({ category }) => category.id),
          )}
        </fieldset>
        {save.isError && Object.keys(errors).length === 0 && (
          <p role="alert" className="text-sm text-danger">
            That didn't go through. Your entries are still here, so try again.
          </p>
        )}
        <div className="flex justify-end gap-2 pt-1">
          <button type="button" className="btn btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button type="submit" className="btn btn-primary" disabled={save.isPending}>
            Save Budgets
          </button>
        </div>
      </form>
    </dialog>
  )
}

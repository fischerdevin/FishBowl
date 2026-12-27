import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError, api, type PaymentMethod, type Transaction, type TransactionInput } from '../lib/api'
import { today } from '../lib/dates'
import { parseAmount, paymentMethods } from '../lib/format'
import { Field } from './Field'

export function TransactionDialog({
  transaction,
  onClose,
}: {
  /** The transaction to edit, or null to add one. */
  transaction: Transaction | null
  onClose: () => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const queryClient = useQueryClient()
  const categories = useQuery({ queryKey: ['categories'], queryFn: api.categories, staleTime: Infinity })
  const [input, setInput] = useState<TransactionInput>({
    merchant: transaction?.merchant ?? '',
    amount: transaction?.amount.toFixed(2) ?? '',
    date: transaction?.date ?? today(),
    categoryId: transaction?.category.id ?? null,
    paymentMethod: transaction?.paymentMethod ?? 'CREDIT_CARD',
    notes: transaction?.notes ?? '',
  })
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [confirmingDelete, setConfirmingDelete] = useState(false)

  useEffect(() => dialog.current?.showModal(), [])

  async function finish() {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
      queryClient.invalidateQueries({ queryKey: ['transactions'] }),
    ])
    onClose()
  }

  const save = useMutation({
    mutationFn: (values: TransactionInput) =>
      transaction ? api.updateTransaction(transaction.id, values) : api.createTransaction(values),
    onSuccess: finish,
    onError: (error) => setErrors(error instanceof ApiError ? error.fields : {}),
  })
  const remove = useMutation({
    mutationFn: (id: number) => api.deleteTransaction(id),
    onSuccess: finish,
  })

  const busy = save.isPending || remove.isPending
  const failed = (save.isError && Object.keys(errors).length === 0) || remove.isError

  function set<K extends keyof TransactionInput>(field: K, value: TransactionInput[K]) {
    setInput((current) => ({ ...current, [field]: value }))
    setErrors(({ [field]: _, ...rest }) => rest)
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    const amount = parseAmount(input.amount)
    const found: Record<string, string> = {}
    if (!input.merchant.trim()) found.merchant = 'Enter a merchant'
    if (!amount) found.amount = 'Enter an amount, like 84.72'
    if (!input.date) found.date = 'Choose a date'
    else if (input.date > today()) found.date = "The date can't be in the future"
    if (!input.categoryId) found.categoryId = 'Choose a category'
    setErrors(found)
    if (amount && Object.keys(found).length === 0) save.mutate({ ...input, amount })
  }

  return (
    <dialog
      ref={dialog}
      onClose={onClose}
      aria-labelledby="transaction-title"
      className="m-auto w-full max-w-lg rounded-2xl bg-surface p-5 text-ink backdrop:bg-black/50 sm:p-6"
    >
      <h2 id="transaction-title" className="text-xl font-bold">
        {transaction ? 'Edit transaction' : 'Add transaction'}
      </h2>
      <form noValidate onSubmit={submit} className="mt-5 space-y-4">
        <Field label="Merchant" error={errors.merchant}>
          {(control) => (
            <input
              {...control}
              autoFocus
              autoComplete="off"
              maxLength={120}
              value={input.merchant}
              onChange={(e) => set('merchant', e.target.value)}
            />
          )}
        </Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Amount" error={errors.amount}>
            {(control) => (
              <input
                {...control}
                inputMode="decimal"
                autoComplete="off"
                placeholder="0.00"
                value={input.amount}
                onChange={(e) => set('amount', e.target.value)}
              />
            )}
          </Field>
          <Field label="Date" error={errors.date}>
            {(control) => (
              <input
                {...control}
                type="date"
                max={today()}
                value={input.date}
                onChange={(e) => set('date', e.target.value)}
              />
            )}
          </Field>
          <Field
            label="Category"
            error={errors.categoryId ?? (categories.isError ? "Couldn't load categories. Reopen to retry." : undefined)}
          >
            {(control) => (
              <select
                {...control}
                value={input.categoryId ?? ''}
                onChange={(e) => set('categoryId', Number(e.target.value))}
              >
                <option value="" disabled>
                  Choose one
                </option>
                {categories.data?.map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
            )}
          </Field>
          <Field label="Payment method" error={errors.paymentMethod}>
            {(control) => (
              <select
                {...control}
                value={input.paymentMethod}
                onChange={(e) => set('paymentMethod', e.target.value as PaymentMethod)}
              >
                {Object.entries(paymentMethods).map(([value, label]) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
            )}
          </Field>
        </div>
        <Field label="Notes (optional)" error={errors.notes}>
          {(control) => (
            <textarea
              {...control}
              className="field h-20 resize-none py-2.5"
              maxLength={500}
              value={input.notes}
              onChange={(e) => set('notes', e.target.value)}
            />
          )}
        </Field>
        {failed && (
          <p role="alert" className="text-sm text-danger">
            That didn't go through. Your entries are still here, so try again.
          </p>
        )}
        <div className="flex flex-wrap items-center justify-end gap-2 pt-1">
          {transaction && (
            <button
              type="button"
              className="btn mr-auto text-danger hover:bg-danger/10"
              disabled={busy}
              onClick={() => (confirmingDelete ? remove.mutate(transaction.id) : setConfirmingDelete(true))}
            >
              {confirmingDelete ? 'Delete for good?' : 'Delete'}
            </button>
          )}
          <button type="button" className="btn btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {transaction ? 'Save changes' : 'Add transaction'}
          </button>
        </div>
      </form>
    </dialog>
  )
}

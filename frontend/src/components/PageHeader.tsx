import { Plus } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTransactionDialog } from './Layout'

export function PageHeader({
  title,
  description,
  addExpense = true,
  children,
}: {
  title: string
  description: string
  /** Whether to show the Add Expense button. */
  addExpense?: boolean
  children?: ReactNode
}) {
  const { addTransaction } = useTransactionDialog()
  return (
    <div className="mb-5 flex flex-wrap items-center gap-3">
      <div className="mr-auto">
        <h1 className="text-title leading-tight font-bold tracking-tight">{title}</h1>
        <p className="text-muted">{description}</p>
      </div>
      <div className="flex flex-wrap gap-3">
        {children}
        {addExpense && (
          <button type="button" className="btn btn-primary gap-2" onClick={addTransaction}>
            <Plus aria-hidden className="size-5" />
            Add Expense
          </button>
        )}
      </div>
    </div>
  )
}

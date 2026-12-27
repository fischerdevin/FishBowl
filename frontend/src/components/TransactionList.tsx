import type { Transaction } from '../lib/api'
import { categoryColor } from '../lib/categoryColor'
import { formatDay } from '../lib/dates'
import { formatMoney } from '../lib/format'

/** Rows that open the edit dialog when clicked. */
export function TransactionList({
  transactions,
  onSelect,
}: {
  transactions: Transaction[]
  onSelect: (transaction: Transaction) => void
}) {
  return (
    <ul className="divide-y divide-line border-t border-line">
      {transactions.map((transaction) => (
        <li key={transaction.id}>
          <button
            type="button"
            onClick={() => onSelect(transaction)}
            className="flex w-full items-center gap-4 px-2 py-2.5 text-left hover:bg-page"
          >
            <span
              aria-hidden
              className="grid size-10 shrink-0 place-items-center rounded-full font-bold"
              style={{
                background: `color-mix(in srgb, ${categoryColor(transaction.category.name)} 22%, var(--surface))`,
              }}
            >
              {transaction.merchant.charAt(0).toUpperCase()}
            </span>
            <span className="min-w-0 flex-1">
              <span className="block truncate font-semibold">{transaction.merchant}</span>
              <span className="block truncate text-sm text-muted">
                {transaction.category.name}
                {transaction.card && ` · ${transaction.card.name}`}
                {transaction.notes && ` · ${transaction.notes}`}
              </span>
            </span>
            <span className="flex flex-col-reverse text-right sm:flex-row sm:items-center">
              <span className="text-sm text-muted">{formatDay(transaction.date)}</span>
              <span className="font-semibold tabular-nums sm:w-28">{formatMoney(-transaction.amount)}</span>
            </span>
          </button>
        </li>
      ))}
    </ul>
  )
}

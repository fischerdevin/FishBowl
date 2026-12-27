import type { Transaction } from '../lib/api'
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
    <ul className="-mx-3 divide-y divide-line">
      {transactions.map((transaction) => (
        <li key={transaction.id}>
          <button
            type="button"
            onClick={() => onSelect(transaction)}
            className="grid w-full grid-cols-[1fr_auto] items-baseline gap-x-4 rounded-lg px-3 py-3 text-left hover:bg-water-wash sm:grid-cols-[1fr_9rem_6rem_7rem]"
          >
            <span className="min-w-0">
              <span className="block truncate font-semibold">{transaction.merchant}</span>
              {transaction.notes && (
                <span className="block truncate text-sm text-muted">{transaction.notes}</span>
              )}
            </span>
            <span className="order-3 text-sm text-muted sm:order-none">{transaction.category.name}</span>
            <span className="order-4 text-right text-sm text-muted sm:order-none">{formatDay(transaction.date)}</span>
            <span className="text-right font-semibold tabular-nums">{formatMoney(transaction.amount)}</span>
          </button>
        </li>
      ))}
    </ul>
  )
}

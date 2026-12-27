import { Link } from 'react-router'
import type { Dashboard } from '../lib/api'
import { formatMoney } from '../lib/format'

/** Spending by category, largest first. Each row links to its transactions. */
export function CategoryBars({ month, categories }: Pick<Dashboard, 'month' | 'categories'>) {
  const largest = categories[0]?.total ?? 0
  return (
    <ul className="-mx-3">
      {categories.map(({ category, total, transactionCount }) => (
        <li key={category.id}>
          <Link
            to={`/transactions?month=${month}&categoryId=${category.id}`}
            title={`${transactionCount} ${transactionCount === 1 ? 'transaction' : 'transactions'}`}
            className="block rounded-lg px-3 py-2 hover:bg-water-wash"
          >
            <span className="flex justify-between gap-4">
              <span>{category.name}</span>
              <span className="font-semibold tabular-nums">{formatMoney(total)}</span>
            </span>
            <span
              className="mt-1.5 block h-2 min-w-1 rounded-r bg-water"
              style={{ width: `${(total / largest) * 100}%` }}
            />
          </Link>
        </li>
      ))}
    </ul>
  )
}

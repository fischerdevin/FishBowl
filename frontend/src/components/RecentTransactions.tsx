import { useQuery } from '@tanstack/react-query'
import { ArrowRight } from 'lucide-react'
import { Link } from 'react-router'
import { api, type Dashboard } from '../lib/api'
import { sliceFilters, type Slice } from '../lib/slices'
import { useTransactionDialog } from './Layout'
import { LoadError } from './LoadError'
import { TransactionList } from './TransactionList'

const MAX_ROWS = 4

/** The month's latest transactions, or those of the selected slice. */
export function RecentTransactions({
  data,
  slice,
  onClear,
}: {
  data: Dashboard
  slice: Slice | undefined
  onClear: () => void
}) {
  const { editTransaction } = useTransactionDialog()
  const filters = sliceFilters(data.month, slice)
  const filtered = useQuery({
    queryKey: ['transactions', filters.toString()],
    queryFn: () => api.transactions(filters),
    enabled: slice !== undefined,
    // Until the first answer arrives, keep showing the rows that are there.
    placeholderData: (previous) => previous ?? { items: data.recent, page: 0, totalPages: 1, totalItems: 0 },
  })
  const rows = slice ? filtered.data?.items.slice(0, MAX_ROWS) : data.recent
  const loading = slice !== undefined && filtered.isPlaceholderData

  return (
    <>
      <div className="mb-3 flex flex-wrap items-center justify-between gap-x-4 gap-y-1">
        <h2 className="text-section font-bold">{title(slice)}</h2>
        <div className="flex items-center gap-4 font-semibold text-primary-hover">
          {slice && (
            <button type="button" className="hover:underline" onClick={onClear}>
              Show All
            </button>
          )}
          <Link to={`/transactions?${filters}`} className="flex items-center gap-1.5 hover:underline">
            View All
            <ArrowRight aria-hidden className="size-4" />
          </Link>
        </div>
      </div>
      {/* Reserves the unfiltered list's height, so the card doesn't jump as the selection changes. */}
      <div
        aria-busy={loading}
        className={loading ? 'opacity-60' : ''}
        style={{ minHeight: `calc(${data.recent.length} * 4.125rem)` }}
      >
        {slice && filtered.isError ? (
          <LoadError what="these transactions" onRetry={() => filtered.refetch()} />
        ) : (
          rows && <TransactionList transactions={rows} onSelect={editTransaction} />
        )}
      </div>
    </>
  )
}

function title(slice: Slice | undefined) {
  if (!slice) return 'Recent Transactions'
  return slice.includes ? 'Recent in Other Categories' : `Recent ${slice.name} Transactions`
}

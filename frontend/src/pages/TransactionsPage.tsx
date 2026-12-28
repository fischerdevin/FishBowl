import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTransactionDialog } from '../components/Layout'
import { LoadError } from '../components/LoadError'
import { Dropdown } from '../components/Dropdown'
import { MonthSelect } from '../components/MonthSelect'
import { PageHeader } from '../components/PageHeader'
import { TransactionList } from '../components/TransactionList'
import { api } from '../lib/api'
import { cardValue, paymentFilterOptions, readPaidWith } from '../lib/cards'
import { formatDayRange, isMonth } from '../lib/dates'
import { isPaymentMethod } from '../lib/format'

const SEVERAL = 'several'

/** The filters live in the address bar, so a filtered view can be bookmarked and survives a reload. */
export function TransactionsPage() {
  const [params, setParams] = useSearchParams()
  const { addTransaction, editTransaction } = useTransactionDialog()
  const requestedMonth = params.get('month')
  const month = isMonth(requestedMonth) ? requestedMonth : null
  const cutoff = params.get('through')
  const through = month && cutoff?.startsWith(month + '-') && /^\d{4}-\d{2}-\d{2}$/.test(cutoff) ? cutoff : null
  // The dashboard links here with several categories for its combined slice.
  const categoryIds = params.getAll('categoryId').filter((id) => /^\d+$/.test(id))
  const requestedMethod = params.get('paymentMethod')
  const cards = useQuery({ queryKey: ['cards'], queryFn: api.cards })
  const requestedCard = Number(/^\d{1,15}$/.exec(params.get('cardId') ?? '')?.[0] ?? 0)
  // An address with a card that isn't the user's shows everything, like one with an unknown payment method.
  const cardId = requestedCard && cards.data?.every((card) => card.id !== requestedCard) ? 0 : requestedCard
  const paymentMethod = !cardId && isPaymentMethod(requestedMethod) ? requestedMethod : null
  const query = params.get('query') ?? ''
  const page = Math.max(Number.parseInt(params.get('page') ?? '0', 10) || 0, 0)

  const filters = new URLSearchParams()
  if (month) filters.set('month', month)
  if (through) filters.set('through', through)
  categoryIds.forEach((id) => filters.append('categoryId', id))
  if (cardId) filters.set('cardId', String(cardId))
  if (paymentMethod) filters.set('paymentMethod', paymentMethod)
  if (query) filters.set('query', query)
  const filtered = filters.size > 0
  const exportUrl = `/api/transactions/export?${filters}`
  filters.set('page', String(page))

  const categories = useQuery({ queryKey: ['categories'], queryFn: api.categories, staleTime: Infinity })
  const transactions = useQuery({
    queryKey: ['transactions', filters.toString()],
    queryFn: () => api.transactions(filters),
    enabled: !cardId || !cards.isPending,
    placeholderData: keepPreviousData,
  })
  const data = transactions.data

  function setFilters(changes: Record<string, string | null>) {
    const turningPage = 'page' in changes
    setParams(
      (current) => {
        const next = new URLSearchParams(current)
        if (!turningPage) next.delete('page')
        for (const [name, value] of Object.entries(changes)) {
          if (value) next.set(name, value)
          else next.delete(name)
        }
        return next
      },
      { replace: !turningPage },
    )
  }
  const setFilter = (name: string, value: string | null) => setFilters({ [name]: value })

  function filterByPayment(value: string) {
    const chosen = readPaidWith(value)
    setFilters({ paymentMethod: chosen.paymentMethod, cardId: chosen.cardId ? String(chosen.cardId) : null })
  }

  // Deleting the last row of the last page leaves that page empty, so step back to one that exists.
  const beyondEnd = data && !transactions.isPlaceholderData && data.totalPages > 0 && page >= data.totalPages
  useEffect(() => {
    if (beyondEnd) setFilter('page', String(data.totalPages - 1))
  })

  const paymentGroups = paymentFilterOptions(cards.data ?? [])
  const generalOptions = [{ value: '', label: 'All payment types' }]
  if (cardId > 0 && !cards.data) generalOptions.push({ value: cardValue(cardId), label: 'One card' })
  if (paymentGroups[0] && !paymentGroups[0].label) paymentGroups[0].options.unshift(...generalOptions)
  else paymentGroups.unshift({ options: generalOptions })

  return (
    <>
      <PageHeader title="Transactions" description="Everything you've recorded, newest first.">
        {!transactions.isPlaceholderData && data && data.totalItems > 0 && (
          <a className="btn border border-line bg-surface hover:bg-page" href={exportUrl} download>
            Export CSV
          </a>
        )}
      </PageHeader>
      <div className="mb-4 flex flex-wrap items-center gap-3">
        <MonthSelect allowAll month={month ?? ''} onChange={(next) => setFilters({ month: next, through: null })} />
        <Dropdown name="Category" width="w-full sm:w-48"
          value={categoryIds.length > 1 ? SEVERAL : (categoryIds[0] ?? '')}
          groups={[{ options: [
            { value: '', label: 'All categories' },
            ...(categoryIds.length > 1 ? [{ value: SEVERAL, label: `${categoryIds.length} categories` }] : []),
            ...(categories.data ?? []).map(category => ({ value: String(category.id), label: category.name })),
          ] }]}
          onChange={value => { if (value !== SEVERAL) setFilter('categoryId', value) }}
        />
        <Dropdown name="Payment type" width="w-full sm:w-52"
          value={cardId ? cardValue(cardId) : (paymentMethod ?? '')}
          groups={paymentGroups}
          onChange={filterByPayment}
        />
        {through && (
          <button type="button" className="btn btn-quiet" onClick={() => setFilter('through', null)}>
            {formatDayRange(month + '-01', through)} · Show full month
          </button>
        )}
        <SearchBox value={query} onChange={(value) => setFilter('query', value)} />
      </div>

      {transactions.isError && <LoadError what="your transactions" onRetry={() => transactions.refetch()} />}
      {data && !transactions.isError && (
        <section className={`card ${transactions.isPlaceholderData ? 'opacity-60' : ''}`}>
          {data.totalItems === 0 ? (
            <Empty filtered={filtered} onAdd={addTransaction} onClear={() => setParams({}, { replace: true })} />
          ) : (
            <>
              <TransactionList transactions={data.items} onSelect={editTransaction} />
              {data.totalPages > 1 && (
                <div className="mt-4 flex items-center justify-between border-t border-line pt-4">
                  <button
                    type="button"
                    className="btn btn-quiet"
                    disabled={page === 0}
                    onClick={() => setFilter('page', String(page - 1))}
                  >
                    Newer
                  </button>
                  <span className="text-sm text-muted">
                    Page {data.page + 1} of {data.totalPages}
                  </span>
                  <button
                    type="button"
                    className="btn btn-quiet"
                    disabled={page >= data.totalPages - 1}
                    onClick={() => setFilter('page', String(page + 1))}
                  >
                    Older
                  </button>
                </div>
              )}
            </>
          )}
        </section>
      )}
    </>
  )
}

/** Searches shortly after typing stops, instead of on every keystroke. */
function SearchBox({ value, onChange }: { value: string; onChange: (value: string) => void }) {
  const [text, setText] = useState(value)
  useEffect(() => setText(value), [value])
  useEffect(() => {
    if (text.trim() === value) return
    const timer = setTimeout(() => onChange(text.trim()), 300)
    return () => clearTimeout(timer)
  })
  return (
    <input
      type="search"
      aria-label="Search merchants"
      placeholder="Search merchants"
      className="field w-full sm:w-auto sm:min-w-60 sm:flex-1"
      value={text}
      onChange={(e) => setText(e.target.value)}
    />
  )
}

function Empty({ filtered, onAdd, onClear }: { filtered: boolean; onAdd: () => void; onClear: () => void }) {
  return (
    <>
      <p className="text-section font-bold">{filtered ? 'No matching transactions' : 'No transactions yet'}</p>
      <p className="mt-1 text-muted">
        {filtered ? 'Try another month, category, payment type or merchant.' : 'Add your first expense to get started.'}
      </p>
      <button type="button" className="btn btn-primary mt-4" onClick={filtered ? onClear : onAdd}>
        {filtered ? 'Clear filters' : 'Add an expense'}
      </button>
    </>
  )
}

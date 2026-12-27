import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTransactionDialog } from '../components/Layout'
import { LoadError } from '../components/LoadError'
import { MonthPicker } from '../components/MonthPicker'
import { TransactionList } from '../components/TransactionList'
import { api } from '../lib/api'
import { currentMonth, isMonth } from '../lib/dates'

/** The filters live in the address bar, so a filtered view can be bookmarked and survives a reload. */
export function TransactionsPage() {
  const [params, setParams] = useSearchParams()
  const { addTransaction, editTransaction } = useTransactionDialog()
  const requestedMonth = params.get('month')
  const month = isMonth(requestedMonth) ? requestedMonth : null
  const categoryId = params.get('categoryId') ?? ''
  const query = params.get('query') ?? ''
  const page = Math.max(Number.parseInt(params.get('page') ?? '0', 10) || 0, 0)

  const filters = new URLSearchParams()
  if (month) filters.set('month', month)
  if (/^\d+$/.test(categoryId)) filters.set('categoryId', categoryId)
  if (query) filters.set('query', query)
  const filtered = filters.size > 0
  filters.set('page', String(page))

  const categories = useQuery({ queryKey: ['categories'], queryFn: api.categories, staleTime: Infinity })
  const transactions = useQuery({
    queryKey: ['transactions', filters.toString()],
    queryFn: () => api.transactions(filters),
    placeholderData: keepPreviousData,
  })
  const data = transactions.data

  function setFilter(name: string, value: string | null) {
    setParams(
      (current) => {
        const next = new URLSearchParams(current)
        if (value) next.set(name, value)
        else next.delete(name)
        if (name !== 'page') next.delete('page')
        return next
      },
      { replace: name !== 'page' },
    )
  }

  // Deleting the last row of the last page leaves that page empty, so step back to one that exists.
  const beyondEnd = data && !transactions.isPlaceholderData && data.totalPages > 0 && page >= data.totalPages
  useEffect(() => {
    if (beyondEnd) setFilter('page', String(data.totalPages - 1))
  })

  return (
    <>
      <h1 className="mb-4 text-2xl font-bold">Transactions</h1>
      <div className="mb-4 flex flex-wrap items-center gap-3">
        {month ? (
          <>
            <MonthPicker month={month} onChange={(next) => setFilter('month', next)} />
            <button type="button" className="btn btn-quiet" onClick={() => setFilter('month', null)}>
              All months
            </button>
          </>
        ) : (
          <button type="button" className="btn btn-quiet" onClick={() => setFilter('month', currentMonth())}>
            Filter by month
          </button>
        )}
        <select
          aria-label="Category"
          className="field w-44"
          value={categoryId}
          onChange={(e) => setFilter('categoryId', e.target.value)}
        >
          <option value="">All categories</option>
          {categories.data?.map((category) => (
            <option key={category.id} value={category.id}>
              {category.name}
            </option>
          ))}
        </select>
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
      className="field w-full sm:ml-auto sm:w-60"
      value={text}
      onChange={(e) => setText(e.target.value)}
    />
  )
}

function Empty({ filtered, onAdd, onClear }: { filtered: boolean; onAdd: () => void; onClear: () => void }) {
  return (
    <>
      <p className="text-lg font-bold">{filtered ? 'No matching transactions' : 'No transactions yet'}</p>
      <p className="mt-1 text-muted">
        {filtered ? 'Try another month, category or merchant.' : 'Add your first purchase to get started.'}
      </p>
      <button type="button" className="btn btn-primary mt-4" onClick={filtered ? onClear : onAdd}>
        {filtered ? 'Clear filters' : 'Add a transaction'}
      </button>
    </>
  )
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { LoadError } from '../components/LoadError'
import { PageHeader } from '../components/PageHeader'
import { TransactionDialog } from '../components/TransactionDialog'
import { api, type RecurringTemplate } from '../lib/api'
import { formatDay, today } from '../lib/dates'
import { formatMoney } from '../lib/format'

export function RecurringPage() {
  const client = useQueryClient()
  const templates = useQuery({ queryKey: ['recurring'], queryFn: api.recurring })
  const [review, setReview] = useState<RecurringTemplate | null>(null)
  const [stopping, setStopping] = useState<number | null>(null)
  const stop = useMutation({
    mutationFn: api.stopRecurring,
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: ['recurring'] })
      setStopping(null)
    },
  })
  return (
    <>
      <PageHeader title="Recurring expenses" description="Review each occurrence before adding it to your spending." />
      {templates.isPending && <p role="status">Loading recurring expenses…</p>}
      {templates.isError && <LoadError what="your recurring expenses" onRetry={() => templates.refetch()} />}
      {templates.data && (
        <section className="card">
          {templates.data.length === 0 ? (
            <p>To start a template, add or edit an expense and choose “Repeat weekly” or “Repeat monthly.”</p>
          ) : (
            <ul className="divide-y divide-line">
              {templates.data.map(item => (
                <li key={item.id} className="flex flex-wrap items-center gap-3 py-3">
                  <div className="mr-auto">
                    <p className="font-bold">{item.merchant} · {formatMoney(item.amount)}</p>
                    <p className="text-sm text-muted">{item.frequency === 'WEEKLY' ? 'Weekly' : 'Monthly'} ·
                      {' '}{item.nextDate < today() ? 'Was due' : 'Due'} {formatDay(item.nextDate)}</p>
                  </div>
                  {stopping === item.id ? (
                    <>
                      <button type="button" className="btn btn-quiet" disabled={stop.isPending} onClick={() => setStopping(null)}>Cancel</button>
                      <button type="button" className="btn text-danger" disabled={stop.isPending} onClick={() => stop.mutate(item.id)}>Confirm stop</button>
                    </>
                  ) : (
                    <>
                      <button type="button" className="btn btn-quiet" onClick={() => setStopping(item.id)}>Stop repeating</button>
                      <button type="button" className="btn btn-primary" onClick={() => setReview(item)}>Review next</button>
                    </>
                  )}
                </li>
              ))}
            </ul>
          )}
          {stop.isError && <p role="alert" className="text-danger">Couldn’t stop this template. Try again.</p>}
        </section>
      )}
      {review && <TransactionDialog transaction={null} template={review} onClose={() => setReview(null)} />}
    </>
  )
}

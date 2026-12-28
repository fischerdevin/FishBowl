import { ArrowDown, ArrowUp } from 'lucide-react'
import { formatMoney } from '../lib/format'

const percent = new Intl.NumberFormat('en-US', { style: 'percent', maximumFractionDigits: 2 })

/** The change with an arrow, which screen readers hear as a word, and a percentage unless the earlier amount is $0 and there is nothing to divide by. */
export function SpendingChange({ change, previous }: { change: number; previous: number }) {
  if (change === 0) return <span className="text-muted">Unchanged{previous > 0 && ' (0%)'}</span>

  const up = change > 0
  const Arrow = up ? ArrowUp : ArrowDown
  let comparison = 'new spending'
  if (previous > 0) {
    const ratio = Math.abs(change) / previous
    comparison = ratio < 0.0001 ? '<0.01%' : (up ? '+' : '−') + percent.format(ratio)
  }

  return (
    <span className={up ? 'text-danger' : 'text-green-700'}>
      <span className="relative whitespace-nowrap">
        <Arrow aria-hidden className="mr-0.5 inline size-[1em] align-[-0.125em]" strokeWidth={2.5} />
        <span className="sr-only">{up ? 'Up' : 'Down'} </span>
        {formatMoney(Math.abs(change))}
      </span>
      {' '}<span className="whitespace-nowrap">({comparison})</span>
    </span>
  )
}

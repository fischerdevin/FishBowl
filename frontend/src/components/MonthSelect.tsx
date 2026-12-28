import { ChevronLeft, ChevronRight } from 'lucide-react'
import { currentMonth, monthName } from '../lib/dates'

import { Dropdown } from './Dropdown'

export function MonthSelect({ month, onChange, allowAll = false }: {
  month: string
  onChange: (month: string) => void
  allowAll?: boolean
}) {
  const latest = currentMonth()
  const selected = month || latest
  const year = Number(selected.slice(0, 4))
  const latestYear = Number(latest.slice(0, 4))
  const number = selected.slice(5)

  const options = Array.from({ length: 12 }, (_, i) => {
    const value = `${year}-${String(i + 1).padStart(2, '0')}`
    return { value, label: monthName(value), disabled: value > latest }
  })
  if (allowAll) options.unshift({ value: '', label: 'All months', disabled: false })
  function changeYear(step: number) {
    const next = `${year + step}-${number}`
    onChange(next > latest ? latest : next)
  }

  return (
    <div className="flex items-center gap-2">
      <div role="group" aria-label="Year" className="flex items-center rounded-xl border border-line bg-surface">
        <button type="button" aria-label="Previous year" className="btn btn-quiet px-2" disabled={year <= 1970}
          onClick={() => changeYear(-1)}><ChevronLeft aria-hidden className="size-4" /></button>
        <span aria-live="polite" className="font-semibold tabular-nums">{year}</span>
        <button type="button" aria-label="Next year" className="btn btn-quiet px-2" disabled={year >= latestYear}
          onClick={() => changeYear(1)}><ChevronRight aria-hidden className="size-4" /></button>
      </div>
      <Dropdown name="Month" value={month} onChange={onChange} groups={[{ options }]} width="w-36" />
    </div>
  )
}

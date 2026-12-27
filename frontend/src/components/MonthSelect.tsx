import { Calendar } from 'lucide-react'
import { addMonths, currentMonth, monthAndYear } from '../lib/dates'

/** The last two years of months. With allowAll, an empty value means every month. */
export function MonthSelect({
  month,
  onChange,
  allowAll = false,
  width = 'w-52',
}: {
  month: string
  onChange: (month: string) => void
  allowAll?: boolean
  width?: string
}) {
  const months = Array.from({ length: 24 }, (_, i) => addMonths(currentMonth(), -i))
  if (month && !months.includes(month)) months.push(month)
  return (
    <div className={`relative ${width}`}>
      <Calendar aria-hidden className="pointer-events-none absolute top-3 left-3 size-5 text-muted" />
      <select
        aria-label="Month"
        className="field w-full pl-10 font-medium"
        value={month}
        onChange={(e) => onChange(e.target.value)}
      >
        {allowAll && <option value="">All months</option>}
        {months.map((value) => (
          <option key={value} value={value}>
            {monthAndYear(value)}
          </option>
        ))}
      </select>
    </div>
  )
}

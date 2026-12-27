import { addMonths, currentMonth, monthAndYear } from '../lib/dates'

export function MonthPicker({ month, onChange }: { month: string; onChange: (month: string) => void }) {
  return (
    <div className="flex items-center">
      <button
        type="button"
        aria-label="Previous month"
        className="btn btn-quiet w-11 px-0 text-xl"
        onClick={() => onChange(addMonths(month, -1))}
      >
        ‹
      </button>
      <span aria-live="polite" className="min-w-36 text-center font-semibold">
        {monthAndYear(month)}
      </span>
      <button
        type="button"
        aria-label="Next month"
        className="btn btn-quiet w-11 px-0 text-xl"
        disabled={month >= currentMonth()}
        onClick={() => onChange(addMonths(month, 1))}
      >
        ›
      </button>
    </div>
  )
}

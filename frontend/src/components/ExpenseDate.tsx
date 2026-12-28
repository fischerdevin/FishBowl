import { CalendarDays, ChevronLeft, ChevronRight } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { currentMonth, monthAndYear, today } from '../lib/dates'
import type { ControlProps } from './Field'

const earliest = '1970-01-01'
const weekdays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

function shiftMonth(month: string, offset: number) {
  const [year, number] = month.split('-').map(Number)
  const shifted = new Date(year!, number! - 1 + offset, 1)
  return `${shifted.getFullYear()}-${String(shifted.getMonth() + 1).padStart(2, '0')}`
}

function daysFor(month: string) {
  const [year, number] = month.split('-').map(Number)
  const firstWeekday = new Date(year!, number! - 1, 1).getDay()
  const lastDay = new Date(year!, number!, 0).getDate()
  return Array.from({ length: Math.ceil((firstWeekday + lastDay) / 7) * 7 }, (_, index) => {
    const day = index - firstWeekday + 1
    return day > 0 && day <= lastDay ? day : null
  })
}

export function ExpenseDate({ control, value, onChange }: {
  control: ControlProps
  value: string
  onChange: (value: string) => void
}) {
  const [open, setOpen] = useState(false)
  const [view, setView] = useState(() => value.slice(0, 7) || currentMonth())
  const root = useRef<HTMLDivElement>(null)
  const popup = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const popupId = useId()
  const latest = today()
  const latestMonth = latest.slice(0, 7)

  useEffect(() => {
    if (!open) return
    const panel = popup.current
    const bounds = trigger.current?.getBoundingClientRect()
    if (!panel || !bounds) return
    const width = Math.min(320, window.innerWidth - 16)
    panel.style.width = `${width}px`
    panel.showPopover()
    const height = Math.min(panel.scrollHeight, window.innerHeight - 16)
    const below = window.innerHeight - bounds.bottom >= height + 8
    panel.style.left = `${Math.max(8, Math.min(bounds.right - width, window.innerWidth - width - 8))}px`
    panel.style.top = `${below ? bounds.bottom + 4 : Math.max(8, bounds.top - height - 4)}px`
    const dismiss = (event: PointerEvent) => {
      if (!root.current?.contains(event.target as Node)) setOpen(false)
    }
    const escape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        // Otherwise the browser also closes the expense dialog, and the draft with it.
        event.preventDefault()
        setOpen(false)
        trigger.current?.focus()
      }
    }
    document.addEventListener('pointerdown', dismiss)
    document.addEventListener('keydown', escape)
    return () => {
      document.removeEventListener('pointerdown', dismiss)
      document.removeEventListener('keydown', escape)
      if (panel.matches(':popover-open')) panel.hidePopover()
    }
  }, [open])

  const choose = (date: string) => {
    onChange(date)
    setOpen(false)
    trigger.current?.focus()
  }

  return (
    <div ref={root} className="relative" onBlur={event => {
      if (event.relatedTarget && !event.currentTarget.contains(event.relatedTarget)) setOpen(false)
    }}>
      <button {...control} ref={trigger} type="button" aria-haspopup="dialog" aria-controls={popupId}
        aria-expanded={open} aria-label={`Date: ${value || 'Choose a date'}`}
        className="field flex items-center justify-between gap-2 text-left"
        onClick={() => { setView(value.slice(0, 7) || currentMonth()); setOpen(!open) }}>
        <span>{value ? new Date(`${value}T12:00:00`).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : 'Choose a date'}</span>
        <CalendarDays aria-hidden className="size-5 shrink-0 text-primary-hover" />
      </button>
      {open && (
        <div ref={popup} id={popupId} popover="manual" role="dialog" aria-label="Choose expense date"
          className="fixed m-0 max-h-[calc(100vh-1rem)] overflow-y-auto rounded-xl border border-line bg-surface p-3 text-ink shadow-lg">
          <div className="flex items-center justify-between gap-1">
            <button type="button" aria-label="Previous year" className="btn btn-quiet h-8 px-1.5"
              disabled={shiftMonth(view, -12) < earliest.slice(0, 7)} onClick={() => setView(shiftMonth(view, -12))}>«</button>
            <button type="button" aria-label="Previous month" className="btn btn-quiet h-8 px-1.5"
              disabled={shiftMonth(view, -1) < earliest.slice(0, 7)} onClick={() => setView(shiftMonth(view, -1))}>
              <ChevronLeft aria-hidden className="size-4" />
            </button>
            <span className="text-sm font-semibold">{monthAndYear(view)}</span>
            <button type="button" aria-label="Next month" className="btn btn-quiet h-8 px-1.5"
              disabled={shiftMonth(view, 1) > latestMonth} onClick={() => setView(shiftMonth(view, 1))}>
              <ChevronRight aria-hidden className="size-4" />
            </button>
            <button type="button" aria-label="Next year" className="btn btn-quiet h-8 px-1.5"
              disabled={shiftMonth(view, 12) > latestMonth} onClick={() => setView(shiftMonth(view, 12))}>»</button>
          </div>
          <div className="mt-2 grid grid-cols-7 text-center text-xs font-medium text-muted">
            {weekdays.map(day => <span key={day} className="py-1">{day}</span>)}
          </div>
          <div className="grid grid-cols-7 gap-0.5 text-center text-sm">
            {daysFor(view).map((day, index) => {
              const date = day && `${view}-${String(day).padStart(2, '0')}`
              return day && date ? (
                <button key={date} type="button" aria-label={date} aria-current={date === latest ? 'date' : undefined}
                  aria-pressed={date === value} disabled={date > latest || date < earliest}
                  className={`grid aspect-square place-items-center rounded-lg hover:bg-card-aqua disabled:opacity-30 ${date === value ? 'bg-primary font-bold text-white hover:bg-primary-hover' : date === latest ? 'ring-1 ring-primary' : ''}`}
                  onClick={() => choose(date)}>{day}</button>
              ) : <span key={`blank-${index}`} />
            })}
          </div>
          <div className="mt-3 flex items-center gap-2 border-t border-line pt-3">
            <input type="date" aria-label="Enter expense date" className="field min-w-0 flex-1 text-sm"
              min={earliest} max={latest} value={value} onChange={event => {
                if (event.target.value >= earliest && event.target.value <= latest) choose(event.target.value)
              }} />
            <button type="button" className="btn btn-quiet px-3" onClick={() => choose(latest)}>Today</button>
          </div>
        </div>
      )}
    </div>
  )
}

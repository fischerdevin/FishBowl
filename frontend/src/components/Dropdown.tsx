import { Fragment, useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'
import { Check, ChevronDown } from 'lucide-react'
import type { ControlProps } from './Field'

interface Group {
  label?: string
  options: { label: string; value: string; disabled?: boolean }[]
}

export function Dropdown({ name, value, groups, onChange, control, placeholder = 'Choose one', width = '' }: {
  name: string
  value: string
  groups: Group[]
  onChange: (value: string) => void
  control?: ControlProps
  placeholder?: string
  width?: string
}) {
  const [open, setOpen] = useState(false)
  const popupId = useId()
  const root = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const list = useRef<HTMLDivElement>(null)
  const label = groups.flatMap(group => group.options).find(option => option.value === value)?.label ?? placeholder

  useEffect(() => {
    const popup = list.current
    if (!popup) return
    if (!open) {
      if (popup.matches(':popover-open')) popup.hidePopover()
      return
    }
    const bounds = trigger.current?.getBoundingClientRect()
    if (!bounds) return
    popup.style.width = `${bounds.width}px`
    popup.showPopover()
    const height = Math.min(popup.scrollHeight, 256)
    const below = window.innerHeight - bounds.bottom >= height + 8
    popup.style.left = `${Math.max(8, bounds.left)}px`
    popup.style.top = `${below ? bounds.bottom + 4 : Math.max(8, bounds.top - height - 4)}px`
    const selected = list.current?.querySelector<HTMLButtonElement>('[aria-selected="true"]:enabled')
      ?? list.current?.querySelector<HTMLButtonElement>('button:enabled')
    selected?.focus({ preventScroll: true })
    if (selected && list.current) {
      list.current.scrollTop = Math.max(0, selected.offsetTop + selected.offsetHeight - list.current.clientHeight)
    }
    function dismiss(event: PointerEvent) {
      if (!root.current?.contains(event.target as Node)) setOpen(false)
    }
    document.addEventListener('pointerdown', dismiss)
    return () => {
      document.removeEventListener('pointerdown', dismiss)
      if (popup.matches(':popover-open')) popup.hidePopover()
    }
  }, [open])

  function close() {
    setOpen(false)
    trigger.current?.focus()
  }

  function navigate(event: KeyboardEvent<HTMLDivElement>) {
    const items = Array.from(event.currentTarget.querySelectorAll<HTMLButtonElement>('button:enabled'))
    const index = items.indexOf(document.activeElement as HTMLButtonElement)
    let next: HTMLButtonElement | undefined
    switch (event.key) {
      case 'Escape': close(); break
      case 'Home': next = items[0]; break
      case 'End': next = items.at(-1); break
      case 'ArrowDown': next = items[(index + 1) % items.length]; break
      case 'ArrowUp': next = items[(index - 1 + items.length) % items.length]; break
      default:
        if (!/^[a-z]$/i.test(event.key)) return
        next = [...items.slice(index + 1), ...items.slice(0, index + 1)]
          .find(item => item.textContent?.toLowerCase().startsWith(event.key.toLowerCase()))
    }
    event.preventDefault()
    next?.focus()
  }

  return (
    <div ref={root} className={`relative min-w-0 ${width}`} onBlur={event => {
      if (event.relatedTarget && !event.currentTarget.contains(event.relatedTarget)) setOpen(false)
    }}>
      <button {...control} ref={trigger} type="button" aria-label={`${name}: ${label}`} aria-haspopup="listbox"
        aria-controls={popupId} aria-expanded={open} className="field flex w-full items-center justify-between gap-2"
        onClick={() => setOpen(!open)} onKeyDown={event => {
          if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
            event.preventDefault()
            setOpen(true)
          }
        }}>
        <span className="truncate">{label}</span><ChevronDown aria-hidden className="size-4 shrink-0" />
      </button>
      <div ref={list} id={popupId} popover="manual" role="listbox" aria-label={name} onKeyDown={navigate}
        className="fixed m-0 max-h-64 overflow-y-auto overscroll-contain rounded-xl border border-line bg-surface p-1 shadow-lg">
        {groups.map(group => {
          const items = group.options.map(option => (
            <button key={option.value} type="button" role="option" aria-selected={option.value === value}
              disabled={option.disabled} tabIndex={-1}
              className="flex w-full items-center justify-between gap-2 rounded-lg px-3 py-2 text-left hover:bg-page focus:bg-page focus:outline-offset-[-2px] aria-selected:bg-page aria-selected:font-semibold disabled:text-muted disabled:opacity-50"
              onClick={() => { onChange(option.value); close() }}>
              {option.label}{option.value === value && <Check aria-hidden className="size-4 shrink-0 text-primary" />}
            </button>
          ))
          return group.label ? (
            <div key={group.label} role="group" aria-label={group.label}>
              <div className="px-3 pt-2 text-xs font-semibold text-muted">{group.label}</div>
              {items}
            </div>
          ) : <Fragment key="options">{items}</Fragment>
        })}
      </div>
    </div>
  )
}

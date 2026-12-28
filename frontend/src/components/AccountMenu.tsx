import { useMutation } from '@tanstack/react-query'
import { ChevronDown, ChevronUp, LogOut, Settings } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { api, type User } from '../lib/api'
import { displayName } from '../lib/username'
import { Avatar } from './Avatar'

/** The user's picture, which opens Settings and Log out. The compact one opens downward and leaves out the name. */
export function AccountMenu({ user, compact = false }: { user: User; compact?: boolean }) {
  const name = displayName(user)
  const [open, setOpen] = useState(false)
  const root = useRef<HTMLDivElement>(null)
  const button = useRef<HTMLButtonElement>(null)
  // Loading the login page afresh forgets this user's data and the page they were on, so the next login starts on the dashboard.
  const logout = useMutation({ mutationFn: api.logout, onSuccess: () => window.location.replace('/login') })

  useEffect(() => {
    if (!open) return
    const onPointerDown = (event: PointerEvent) => {
      if (!root.current?.contains(event.target as Node)) setOpen(false)
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key !== 'Escape') return
      setOpen(false)
      button.current?.focus()
    }
    document.addEventListener('pointerdown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('pointerdown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [open])

  const Chevron = open ? ChevronDown : ChevronUp
  const item = 'flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-left font-semibold hover:bg-page'
  return (
    <div
      ref={root}
      className="relative"
      onBlur={(event) => {
        // Safari doesn't focus a clicked button, so a missing target says nothing about where focus went.
        if (event.relatedTarget && !event.currentTarget.contains(event.relatedTarget)) setOpen(false)
      }}
    >
      <button
        ref={button}
        type="button"
        aria-expanded={open}
        aria-label={`Account: ${user.email}`}
        className={
          compact ? 'block rounded-full' : 'flex w-full items-center gap-3 rounded-xl p-2 text-left hover:bg-white/10'
        }
        onClick={() => {
          logout.reset()
          setOpen(!open)
        }}
      >
        <Avatar name={name} avatar={user.avatar} className="size-10 ring-2 ring-white/40" />
        {!compact && (
          <>
            <span className="min-w-0 flex-1 truncate font-medium">{name}</span>
            <Chevron aria-hidden className="size-5" />
          </>
        )}
      </button>
      {open && (
        <div
          className={`absolute z-20 rounded-xl border border-line bg-surface p-1.5 text-ink shadow-lg ${
            compact ? 'top-full right-0 mt-2 w-56' : 'inset-x-0 bottom-full mb-2'
          }`}
        >
          {compact && <p className="truncate px-3 pt-1.5 font-semibold">{name}</p>}
          <p className="truncate px-3 pt-1.5 pb-2 text-sm text-muted">{user.email}</p>
          <Link to="/settings" className={item} onClick={() => setOpen(false)}>
            <Settings aria-hidden className="size-5" />
            Settings
          </Link>
          <button type="button" className={item} disabled={logout.isPending} onClick={() => logout.mutate()}>
            <LogOut aria-hidden className="size-5" />
            Log out
          </button>
          {logout.isError && (
            <p role="alert" className="px-3 py-2 text-sm text-danger">
              Couldn't log you out. Try again.
            </p>
          )}
        </div>
      )}
    </div>
  )
}

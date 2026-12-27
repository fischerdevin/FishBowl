import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { NavLink, Outlet, useOutletContext } from 'react-router'
import { api, type Transaction, type User } from '../lib/api'
import { endSession } from '../lib/session'
import { TransactionDialog } from './TransactionDialog'

interface LayoutContext {
  editTransaction: (transaction: Transaction) => void
  addTransaction: () => void
}

/** Lets any page open the add/edit dialog. */
export const useTransactionDialog = () => useOutletContext<LayoutContext>()

export function Layout({ user }: { user: User }) {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<Transaction | 'new' | null>(null)
  const logout = useMutation({
    mutationFn: api.logout,
    onSuccess: () => endSession(queryClient),
  })
  const context: LayoutContext = { editTransaction: setEditing, addTransaction: () => setEditing('new') }

  return (
    <div className="mx-auto max-w-5xl px-4 pb-16 sm:px-6">
      <header className="flex flex-wrap items-center gap-x-6 gap-y-3 py-5">
        <NavLink to="/" className="flex items-center gap-2.5 text-lg font-bold">
          <img src="/fishbowl.svg" alt="" className="size-8" />
          Fishbowl Spending
        </NavLink>
        <nav className="order-2 flex gap-1 sm:order-none">
          <Tab to="/">Dashboard</Tab>
          <Tab to="/transactions">Transactions</Tab>
        </nav>
        <div className="contents sm:ml-auto sm:flex sm:items-center sm:gap-1">
          <span className="hidden max-w-48 truncate text-sm text-muted lg:block">{user.email}</span>
          <button type="button" className="btn btn-quiet order-3 ml-auto sm:order-none sm:ml-0" disabled={logout.isPending} onClick={() => logout.mutate()}>
            Log out
          </button>
          <button type="button" className="btn btn-primary ml-auto sm:ml-0" onClick={context.addTransaction}>
            Add<span className="hidden sm:inline">&nbsp;transaction</span>
          </button>
        </div>
      </header>
      <main>
        <Outlet context={context} />
      </main>
      {editing && (
        <TransactionDialog transaction={editing === 'new' ? null : editing} onClose={() => setEditing(null)} />
      )}
    </div>
  )
}

function Tab({ to, children }: { to: string; children: string }) {
  return (
    <NavLink
      to={to}
      end
      className={({ isActive }) =>
        `rounded-lg px-3 py-2 font-medium ${isActive ? 'bg-water-wash text-ink' : 'text-muted hover:text-ink'}`
      }
    >
      {children}
    </NavLink>
  )
}

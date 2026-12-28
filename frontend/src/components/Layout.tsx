import { ChartPie, CreditCard, House, Repeat2, ReceiptText, Sparkles, type LucideIcon } from 'lucide-react'
import { useState } from 'react'
import { NavLink, Outlet, useOutletContext } from 'react-router'
import type { Transaction, User } from '../lib/api'
import { AccountMenu } from './AccountMenu'
import FishbowlLogo from './FishbowlLogo'
import { TransactionDialog } from './TransactionDialog'

interface LayoutContext {
  editTransaction: (transaction: Transaction) => void
  addTransaction: () => void
}

/** Lets any page open the add/edit dialog. */
export const useTransactionDialog = () => useOutletContext<LayoutContext>()

export function Layout({ user }: { user: User }) {
  const [editing, setEditing] = useState<Transaction | 'new' | null>(null)
  const context: LayoutContext = { editTransaction: setEditing, addTransaction: () => setEditing('new') }

  return (
    <div className="lg:flex">
      <header className="bg-linear-to-b from-navy to-navy-dark text-white lg:sticky lg:top-0 lg:flex lg:h-dvh lg:w-64 lg:shrink-0 lg:flex-col lg:overflow-y-auto">
        <div className="flex items-center justify-between px-4 pt-3 lg:px-6 lg:pt-8 lg:pb-6">
          <NavLink to="/" className="block">
            <FishbowlLogo className="block h-auto w-36 lg:w-48" />
          </NavLink>
          <div className="lg:hidden">
            <AccountMenu compact user={user} />
          </div>
        </div>
        <nav className="flex gap-1 overflow-x-auto p-3 lg:flex-col lg:gap-1.5 lg:px-4">
          <NavItem to="/" icon={House} label="Dashboard" />
          <NavItem to="/transactions" icon={CreditCard} label="Transactions" />
          <NavItem to="/recurring" icon={Repeat2} label="Recurring expenses" />
          <NavItem to="/receipts" icon={ReceiptText} label="Receipts" />
          <NavItem to="/budgets" icon={ChartPie} label="Budgets" />
          <NavItem to="/insights" icon={Sparkles} label="Insights" />
        </nav>
        <div className="mx-4 mt-auto mb-3 hidden border-t border-white/25 pt-3 lg:block">
          <AccountMenu user={user} />
        </div>
      </header>
      <main className="mx-auto w-full max-w-7xl min-w-0 px-4 py-6 lg:px-8">
        <Outlet context={context} />
      </main>
      {editing && (
        <TransactionDialog transaction={editing === 'new' ? null : editing} onClose={() => setEditing(null)} />
      )}
    </div>
  )
}

function NavItem({ to, icon: Icon, label }: { to: string; icon: LucideIcon; label: string }) {
  return (
    <NavLink
      to={to}
      end
      className={({ isActive }) =>
        `flex shrink-0 items-center gap-2.5 rounded-xl px-3 py-2.5 font-semibold whitespace-nowrap lg:gap-5 lg:px-4 lg:py-3 ${
          isActive ? 'bg-primary-hover text-white' : 'text-white/85 hover:bg-white/10 hover:text-white'
        }`
      }
    >
      <Icon aria-hidden className="size-5.5" />
      {label}
    </NavLink>
  )
}

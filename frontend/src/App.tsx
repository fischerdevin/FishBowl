import { useQuery } from '@tanstack/react-query'
import { ReceiptText, Sparkles } from 'lucide-react'
import { Navigate, Route, Routes } from 'react-router'
import { Layout } from './components/Layout'
import { LoadError } from './components/LoadError'
import { api } from './lib/api'
import { AuthPage } from './pages/AuthPage'
import { BudgetsPage } from './pages/BudgetsPage'
import { ComingSoonPage } from './pages/ComingSoonPage'
import { DashboardPage } from './pages/DashboardPage'
import { SettingsPage } from './pages/SettingsPage'
import { TransactionsPage } from './pages/TransactionsPage'

export function App() {
  const me = useQuery({ queryKey: ['me'], queryFn: api.me, staleTime: Infinity })

  if (me.isPending) return null
  if (me.isError) {
    return (
      <main className="mx-auto max-w-md p-6 pt-24">
        <LoadError what="Fishbowl Spending" onRetry={() => me.refetch()} />
      </main>
    )
  }
  if (!me.data) {
    return (
      <Routes>
        <Route path="/register" element={<AuthPage key="register" mode="register" />} />
        <Route path="/login" element={<AuthPage key="login" mode="login" />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    )
  }
  return (
    <Routes>
      <Route element={<Layout user={me.data} />}>
        <Route index element={<DashboardPage />} />
        <Route path="/transactions" element={<TransactionsPage />} />
        <Route
          path="/receipts"
          element={
            <ComingSoonPage
              title="Receipts"
              description="Upload a receipt and review what it says before saving."
              icon={ReceiptText}
            />
          }
        />
        <Route path="/budgets" element={<BudgetsPage />} />
        <Route
          path="/insights"
          element={
            <ComingSoonPage title="Insights" description="Spot changes and patterns in your spending." icon={Sparkles} />
          }
        />
        <Route path="/settings" element={<SettingsPage user={me.data} />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}

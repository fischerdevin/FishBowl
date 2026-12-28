import { useQuery } from '@tanstack/react-query'
import { ReceiptText } from 'lucide-react'
import { Navigate, Route, Routes, useLocation } from 'react-router'
import { Layout } from './components/Layout'
import { LoadError } from './components/LoadError'
import { api } from './lib/api'
import { pageToReopen, returnTo } from './lib/returnTo'
import { AuthPage } from './pages/AuthPage'
import { BudgetsPage } from './pages/BudgetsPage'
import { ComingSoonPage } from './pages/ComingSoonPage'
import { DashboardPage } from './pages/DashboardPage'
import { ForgotPasswordPage } from './pages/ForgotPasswordPage'
import { InsightsPage } from './pages/InsightsPage'
import { RecurringPage } from './pages/RecurringPage'
import { ResetPasswordPage } from './pages/ResetPasswordPage'
import { SettingsPage } from './pages/SettingsPage'
import { TransactionsPage } from './pages/TransactionsPage'
import { VerifyEmailPage } from './pages/VerifyEmailPage'

export function App() {
  const location = useLocation()
  const destination = returnTo(location)
  const me = useQuery({ queryKey: ['me'], queryFn: api.me, staleTime: Infinity })

  if (me.isPending) return null
  if (me.isError) {
    return (
      <main className="mx-auto max-w-md p-6 pt-24">
        <LoadError what="Fishbowl Spending" onRetry={() => me.refetch()} />
      </main>
    )
  }
  // These open from links in emails, whoever is signed in.
  const emailRoutes = (
    <>
      <Route path="/reset-password" element={<ResetPasswordPage />} />
      <Route path="/verify-email" element={<VerifyEmailPage user={me.data} />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
    </>
  )
  if (!me.data) {
    return (
      <Routes>
        {emailRoutes}
        <Route path="/register" element={<AuthPage key="register" mode="register" />} />
        <Route path="/login" element={<AuthPage key="login" mode="login" />} />
        <Route path="*" element={<Navigate to="/login" state={{ returnTo: pageToReopen(location) }} replace />} />
      </Routes>
    )
  }
  return (
    <Routes>
      {emailRoutes}
      <Route path="/login" element={<Navigate to={destination} replace />} />
      {/* After signing up. The page goes on to the destination by itself if there is nothing to confirm. */}
      <Route path="/register" element={<Navigate to="/verify-email" state={{ returnTo: destination }} replace />} />
      <Route element={<Layout user={me.data} />}>
        <Route index element={<DashboardPage />} />
        <Route path="/recurring" element={<RecurringPage />} />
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
        <Route path="/insights" element={<InsightsPage />} />
        <Route path="/settings" element={<SettingsPage user={me.data} />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}

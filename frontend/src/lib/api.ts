export interface User {
  id: number
  email: string
  /** The name to show and log in with, or null if the user hasn't chosen one. */
  username: string | null
  emailVerified: boolean
  /** A new address that replaces `email` once it's confirmed, or null. */
  pendingEmail: string | null
  /** False for someone who only signs in with Google. */
  hasPassword: boolean
  googleConnected: boolean
  /** The password of a shared account can't be changed. */
  passwordLocked: boolean
  /** The key of the profile picture, or null for initials. */
  avatar: string | null
}

export interface Category {
  id: number
  name: string
}

export type PaymentMethod = 'CREDIT_CARD' | 'DEBIT_CARD' | 'CASH' | 'BANK_TRANSFER' | 'OTHER'

/** A card known only by the name its owner gave it. */
export interface Card {
  id: number
  name: string
  type: 'CREDIT' | 'DEBIT'
  /** Hidden from new expenses, but still on the ones paid with it. */
  removed: boolean
  used: boolean
}

export type CardInput = Pick<Card, 'name' | 'type'>

export interface Transaction {
  id: number
  merchant: string
  amount: number
  /** yyyy-mm-dd */
  date: string
  category: Category
  paymentMethod: PaymentMethod
  card: Pick<Card, 'id' | 'name'> | null
  source: 'MANUAL' | 'RECEIPT'
  notes: string | null
}

export interface TransactionInput {
  merchant: string
  /** Sent as text so that the amount never passes through floating point. */
  amount: string
  date: string
  categoryId: number | null
  /** Without a card. A card's type decides the method. */
  paymentMethod: PaymentMethod | null
  cardId: number | null
  notes: string
}

export type Frequency = 'WEEKLY' | 'MONTHLY'

export interface RecurringTemplate {
  id: number
  purchaseId: number | null
  frequency: Frequency
  nextDate: string
  merchant: string
  amount: number
  categoryId: number
  paymentMethod: PaymentMethod
  cardId: number | null
  notes: string | null
}

export interface TransactionPage {
  items: Transaction[]
  page: number
  totalPages: number
  totalItems: number
}

export interface SpendingInsights {
  through: string
  previousThrough: string
  /** How many earlier months were asked for, and how many of them the averages cover. */
  months: number
  recordedMonths: number
  currentTotal: number
  previousTotal: number
  monthlyAverage: number
  monthlyTotals: { month: string; total: number }[]
  categories: { categoryId: number; categoryName: string; currentTotal: number; previousTotal: number; monthlyAverage: number }[]
}

export interface Dashboard {
  month: string
  total: number
  transactionCount: number
  previousTotal: number
  previousTotalToDate: number
  /** The overall budget, or null if there is none. */
  budget: number | null
  /** Below zero when over budget. */
  budgetRemaining: number | null
  weeks: WeekBudget[]
  categories: { category: Category; total: number; transactionCount: number }[]
  /** Six months, oldest first, ending with this one. */
  monthlyTotals: { month: string; total: number }[]
  recent: Transaction[]
}

export interface BudgetProgress {
  /** Null when there is no budget. */
  amount: number | null
  spent: number
  /** Below zero when over budget, and null when there is no budget. */
  remaining: number | null
}

/** One of the four budget weeks of a month. */
export interface WeekBudget {
  week: number
  firstDay: string
  lastDay: string
  progress: BudgetProgress
}

export interface Budgets {
  month: string
  overall: BudgetProgress
  weeks: WeekBudget[]
  categories: { category: Category; progress: BudgetProgress }[]
}

/** Amounts are sent as text, like a transaction's. Null means no budget. */
export interface BudgetsInput {
  overall?: string | null
  preserveOverall?: boolean
  weeks: { week: number; amount: string | null }[]
  categories: { categoryId: number; amount: string | null }[]
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    /** Messages by field name, for showing next to form fields. */
    readonly fields: Record<string, string> = {},
    /** A code for problems that need their own message or a next step. */
    readonly reason?: string,
  ) {
    super(`Request failed with status ${status}`)
  }
}

/** Explains a rate limit, or anything else with the given text. */
export const problemMessage = (error: unknown, otherwise: string) =>
  error instanceof ApiError && error.status === 429 ? 'Too many attempts. Wait a while, then try again.' : otherwise

function csrfToken() {
  return document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] ?? ''
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (method !== 'GET') headers['X-XSRF-TOKEN'] = decodeURIComponent(csrfToken())
  let payload: BodyInit | undefined
  if (body instanceof URLSearchParams) {
    payload = body
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  const response = await fetch(`/api${path}`, { method, headers, body: payload })
  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new ApiError(response.status, problem?.errors, problem?.reason)
  }
  return (response.status === 204 ? undefined : await response.json()) as T
}

const frequencyQuery = (frequency?: Frequency) => frequency ? `?frequency=${frequency}` : ''

export const api = {
  /** The signed-in user, or null. */
  me: () =>
    request<User>('GET', '/auth/me').catch((error: unknown) => {
      if (error instanceof ApiError && error.status === 401) return null
      throw error
    }),
  register: (username: string, email: string, password: string, avatar: string | null) =>
    request<User>('POST', '/auth/register', { username, email, password, avatar }),
  /** Takes a username or an email. */
  login: (login: string, password: string) =>
    request<void>('POST', '/auth/login', new URLSearchParams({ login, password })),
  /** Google is only offered when the server says so, and a password always works. */
  signInOptions: () =>
    request<{ google: boolean }>('GET', '/auth/options').catch(() => ({ google: false })),
  requestPasswordReset: (email: string) => request<void>('POST', '/auth/password-reset', { email }),
  resetPassword: (token: string, newPassword: string) =>
    request<void>('POST', '/auth/password-reset/confirm', { token, newPassword }),
  confirmEmail: (token: string) => request<void>('POST', '/auth/email/confirm', { token }),
  resendVerification: () => request<User>('POST', '/auth/email/resend'),
  changeEmail: (email: string) => request<User>('PUT', '/auth/email', { email }),
  confirmPassword: (password: string) => request<void>('POST', '/auth/confirm-password', { password }),
  /** These two say what the next visit to Google is for. */
  prepareGoogleConnect: () => request<void>('POST', '/auth/google/connect'),
  prepareGoogleConfirm: () => request<void>('POST', '/auth/google/confirm'),
  disconnectGoogle: () => request<User>('DELETE', '/auth/google'),
  changePassword: (currentPassword: string, newPassword: string) =>
    request<void>('PUT', '/auth/password', { currentPassword, newPassword }),
  changeUsername: (username: string) => request<User>('PUT', '/auth/username', { username }),
  changeAvatar: (avatar: string | null) => request<User>('PUT', '/auth/avatar', { avatar }),
  logout: () => request<void>('POST', '/auth/logout'),
  categories: () => request<Category[]>('GET', '/categories'),
  cards: () => request<Card[]>('GET', '/cards'),
  addCard: (input: CardInput) => request<Card>('POST', '/cards', input),
  updateCard: (id: number, input: CardInput) => request<Card>('PUT', `/cards/${id}`, input),
  removeCard: (id: number) => request<void>('DELETE', `/cards/${id}`),
  insights: (month: string, today: string, months: number) =>
    request<SpendingInsights>('GET', `/insights?${new URLSearchParams({ month, today, months: String(months) })}`),
  dashboard: (month: string, today: string) =>
    request<Dashboard>('GET', `/dashboard?${new URLSearchParams({ month, today })}`),
  budgets: (month: string) => request<Budgets>('GET', `/budgets?${new URLSearchParams({ month })}`),
  updateBudgets: (month: string, input: BudgetsInput) =>
    request<Budgets>('PUT', `/budgets?${new URLSearchParams({ month })}`, input),
  transactions: (filters: URLSearchParams) => request<TransactionPage>('GET', `/transactions?${filters}`),
  recurring: () => request<RecurringTemplate[]>('GET', '/recurring'),
  confirmRecurring: (template: RecurringTemplate, input: TransactionInput) =>
    request<Transaction>('POST', `/recurring/${template.id}/confirm?scheduled=${template.nextDate}`, input),
  stopRecurring: (id: number) => request<void>('DELETE', `/recurring/${id}`),
  createTransaction: (input: TransactionInput, frequency?: Frequency) =>
    request<Transaction>('POST', '/transactions' + frequencyQuery(frequency), input),
  updateTransaction: (id: number, input: TransactionInput, frequency?: Frequency) =>
    request<Transaction>('PUT', `/transactions/${id}` + frequencyQuery(frequency), input),
  deleteTransaction: (id: number) => request<void>('DELETE', `/transactions/${id}`),
}

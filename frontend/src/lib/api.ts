export interface User {
  id: number
  email: string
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

export interface TransactionPage {
  items: Transaction[]
  page: number
  totalPages: number
  totalItems: number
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
  overall: string | null
  weeks: { week: number; amount: string | null }[]
  categories: { categoryId: number; amount: string | null }[]
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    /** Messages by field name, for showing next to form fields. */
    readonly fields: Record<string, string> = {},
  ) {
    super(`Request failed with status ${status}`)
  }
}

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
    throw new ApiError(response.status, problem?.errors)
  }
  return (response.status === 204 ? undefined : await response.json()) as T
}

export const api = {
  /** The signed-in user, or null. */
  me: () =>
    request<User>('GET', '/auth/me').catch((error: unknown) => {
      if (error instanceof ApiError && error.status === 401) return null
      throw error
    }),
  register: (email: string, password: string, avatar: string | null) =>
    request<User>('POST', '/auth/register', { email, password, avatar }),
  login: (email: string, password: string) =>
    request<void>('POST', '/auth/login', new URLSearchParams({ email, password })),
  changePassword: (currentPassword: string, newPassword: string) =>
    request<void>('PUT', '/auth/password', { currentPassword, newPassword }),
  changeAvatar: (avatar: string | null) => request<User>('PUT', '/auth/avatar', { avatar }),
  logout: () => request<void>('POST', '/auth/logout'),
  categories: () => request<Category[]>('GET', '/categories'),
  cards: () => request<Card[]>('GET', '/cards'),
  addCard: (input: CardInput) => request<Card>('POST', '/cards', input),
  updateCard: (id: number, input: CardInput) => request<Card>('PUT', `/cards/${id}`, input),
  removeCard: (id: number) => request<void>('DELETE', `/cards/${id}`),
  dashboard: (month: string, today: string) =>
    request<Dashboard>('GET', `/dashboard?${new URLSearchParams({ month, today })}`),
  budgets: (month: string) => request<Budgets>('GET', `/budgets?${new URLSearchParams({ month })}`),
  updateBudgets: (month: string, input: BudgetsInput) =>
    request<Budgets>('PUT', `/budgets?${new URLSearchParams({ month })}`, input),
  transactions: (filters: URLSearchParams) => request<TransactionPage>('GET', `/transactions?${filters}`),
  createTransaction: (input: TransactionInput) => request<Transaction>('POST', '/transactions', input),
  updateTransaction: (id: number, input: TransactionInput) =>
    request<Transaction>('PUT', `/transactions/${id}`, input),
  deleteTransaction: (id: number) => request<void>('DELETE', `/transactions/${id}`),
}
